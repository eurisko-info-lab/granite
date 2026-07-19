package granite.studio.backend

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.IO
import cats.effect.unsafe.implicits.global
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*

import granite.studio.protocol.{WorkspaceEntry, ReportDefinitionShapeDto, ReportInstanceDto}

class SdsReportsApiSpec extends AnyFunSpec with Matchers:

  private val app = SdsReportsApi.routes.orNotFound

  private def get[A: io.circe.Decoder](path: String): (Status, Option[A]) =
    val resp = app.run(Request[IO](Method.GET, Uri.unsafeFromString(path))).unsafeRunSync()
    val body = if resp.status == Status.Ok then Some(resp.as[A].unsafeRunSync()) else None
    (resp.status, body)

  describe("GET /api/sds/reports") {
    it("lists both report definitions as ReportDefinition-kind workspace entries") {
      val (status, entries) = get[List[WorkspaceEntry]]("/api/sds/reports")
      status shouldBe Status.Ok
      entries.get.map(_.id) shouldBe List("sds-eu-clp", "doe-hazmat-attachment-b")
      entries.get.foreach(_.kind shouldBe "ReportDefinition")
    }
  }

  describe("GET /api/sds/reports/:id") {
    it("returns the SDS/EU-CLP shape with all 16 sections, entirely tree-derived") {
      val (status, dto) = get[ReportDefinitionShapeDto]("/api/sds/reports/sds-eu-clp")
      status shouldBe Status.Ok
      dto.get.sections.map(_.number) shouldBe (1 to 16).toList
      dto.get.sections.flatMap(_.fields).forall(_.sourceKind == "tree") shouldBe true
    }

    it("returns the hazmat data sheet shape mixing tree and own fields") {
      val (status, dto) = get[ReportDefinitionShapeDto]("/api/sds/reports/doe-hazmat-attachment-b")
      status shouldBe Status.Ok
      val fields = dto.get.sections.flatMap(_.fields)
      fields.exists(f => f.sourceKind == "tree" && f.sourcePath.isDefined) shouldBe true
      fields.exists(f => f.sourceKind == "own" && f.reportOwnValue.isDefined) shouldBe true
    }

    it("404s for an unknown report id") {
      get[ReportDefinitionShapeDto]("/api/sds/reports/no-such-report")._1 shouldBe Status.NotFound
    }
  }

  describe("GET /api/sds/reports/:reportId/:itemId") {
    it("fills every section for an item that only defines a few of its own, falling back to Acetone (main) for the rest") {
      val (status, dto) = get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/secret-blend-degreaser")
      status shouldBe Status.Ok
      dto.get.itemId shouldBe "secret-blend-degreaser"
      dto.get.baseItemId shouldBe "main"
      dto.get.sections.map(_.number) shouldBe (1 to 16).toList
      // every one of the 16 sections is fully populated, not just the 3 the item itself defines
      // -- except "revisionNote", which is genuinely absent on both this item and the base
      // (see ReportsSpec's documented exemption: only a revised product like AcetoneIndustrial sets it)
      val fieldsExceptRevisionNote = dto.get.sections.flatMap(_.fields).filterNot(_.name == "revisionNote")
      fieldsExceptRevisionNote.forall(_.value.isDefined) shouldBe true
    }

    it("flags productName as replaced (both item and base have a value, but a different one)") {
      val (_, dto) = get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/secret-blend-degreaser")
      val productName = dto.get.sections.find(_.number == 1).get.fields.find(_.name == "productName").get
      productName.value.get should include("Acetone Cleaning Solvent PRO")
      productName.changeKind shouldBe "replaced"
    }

    it("flags a field within a section the item DOES carry (just not this one field) as inherited") {
      val (_, dto) = get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/secret-blend-degreaser")
      // section 1 exists on this item (with just "productName") -- "synonyms" falls back, but the
      // section itself is real and present, so this is a softer gap than a whole missing section.
      val synonyms = dto.get.sections.find(_.number == 1).get.fields.find(_.name == "synonyms").get
      synonyms.value shouldBe defined
      synonyms.changeKind shouldBe "inherited"
    }

    it("flags a field whose entire containing section is absent from the item's own tree as deleted, not inherited") {
      val (_, dto) = get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/secret-blend-degreaser")
      // this composed mixture only ever populates sections 1-3 by construction -- section 9
      // (Physical and chemical properties) doesn't exist on it at all, unlike section 1's partial gap.
      val boilingPoint = dto.get.sections.find(_.number == 9).get.fields.find(_.name == "boilingPoint").get
      boilingPoint.value shouldBe defined
      boilingPoint.changeKind shouldBe "deleted"
    }

    it("flags an unchanged, fully-inherited field (e.g. a shadow product that never overrides it) as unchanged") {
      val (_, dto) = get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/acetone-hplc")
      val boilingPoint = dto.get.sections.find(_.number == 9).get.fields.find(_.name == "boilingPoint").get
      boilingPoint.changeKind shouldBe "unchanged"
    }

    it("flags a field the base doesn't have at all as added, given a base that genuinely lacks it") {
      val (_, dto) = get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/acetone-pure?base=ethanol")
      val synonyms = dto.get.sections.find(_.number == 1).get.fields.find(_.name == "synonyms").get
      synonyms.value shouldBe defined
      synonyms.changeKind shouldBe "added"
    }

    it("flags revisionNote as added through the *default* base (main/Acetone.pure) -- no ?base= override needed") {
      val (_, dto) = get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/acetone-industrial")
      val revisionNote = dto.get.sections.find(_.number == 16).get.fields.find(_.name == "revisionNote").get
      revisionNote.value.get should include("industrial grade product")
      revisionNote.changeKind shouldBe "added"
    }

    it("all five change kinds (added, replaced, inherited, deleted, unchanged) are reachable via the default base") {
      val industrial = get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/acetone-industrial")._2.get
      val degreaser = get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/secret-blend-degreaser")._2.get
      val kinds = (industrial.sections ++ degreaser.sections).flatMap(_.fields).map(_.changeKind).toSet
      kinds shouldBe Set("added", "replaced", "inherited", "deleted", "unchanged")
    }

    it("404s for an unknown item id") {
      get[ReportInstanceDto]("/api/sds/reports/sds-eu-clp/no-such-item")._1 shouldBe Status.NotFound
    }

    it("404s for an unknown report id") {
      get[ReportInstanceDto]("/api/sds/reports/no-such-report/secret-blend-degreaser")._1 shouldBe Status.NotFound
    }
  }

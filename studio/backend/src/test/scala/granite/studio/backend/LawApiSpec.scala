package granite.studio.backend

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.IO
import cats.effect.unsafe.implicits.global
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*

import granite.studio.protocol.{WorkspaceEntry, ObjectViewDto, LawAsOfDto}

class LawApiSpec extends AnyFunSpec with Matchers:

  private val app = LawApi.routes.orNotFound

  private def get[A: io.circe.Decoder](path: String): (Status, Option[A]) =
    val resp = app.run(Request[IO](Method.GET, Uri.unsafeFromString(path))).unsafeRunSync()
    val body = if resp.status == Status.Ok then Some(resp.as[A].unsafeRunSync()) else None
    (resp.status, body)

  describe("GET /api/law/workspace") {
    it("categorizes every entry into Acts/Regulations/Codes -- real legal groupings, not one flat list") {
      val (status, entries) = get[List[WorkspaceEntry]]("/api/law/workspace")
      status shouldBe Status.Ok
      entries.get.find(_.id == "model-chemical-safety-act").get.category shouldBe Some("Acts")
      entries.get.find(_.id == "belgium-euthanasia").get.category shouldBe Some("Acts")
      entries.get.find(_.id == "gouvernance-publique-2014-948").get.category shouldBe Some("Regulations")
      entries.get.find(_.id == "taux-interet-legal-2014-947").get.category shouldBe Some("Regulations")
      entries.get.find(_.id == "canada-maid").get.category shouldBe Some("Codes")
    }

    it("lists every seeded statute as a Statute-kind workspace entry") {
      val (status, entries) = get[List[WorkspaceEntry]]("/api/law/workspace")
      status shouldBe Status.Ok
      entries.get.map(_.id).toSet shouldBe Set(
        "model-chemical-safety-act", "gouvernance-publique-2014-948",
        "taux-interet-legal-2014-947", "belgium-euthanasia", "canada-maid"
      )
      entries.get.foreach(_.kind shouldBe "Statute")
    }
  }

  describe("GET /api/law/inspect/:itemId (generic LanguagePackApi route)") {
    it("shows the current (fully-amended) state's sections as children") {
      val (status, dto) = get[ObjectViewDto]("/api/law/inspect/model-chemical-safety-act")
      status shouldBe Status.Ok
      dto.get.children should contain("/section/5")
      dto.get.children should not contain "/section/3" // repealed in the current/2020 state
    }
  }

  describe("GET /api/law/asof/:itemId") {
    it("reconstructs the Model Chemical Safety Act as of 2012, before any amendment") {
      val (status, dto) = get[LawAsOfDto]("/api/law/asof/model-chemical-safety-act?date=2012-01-01T00:00:00Z")
      status shouldBe Status.Ok
      dto.get.sections.map(_.number) should contain("3")
      dto.get.sections.find(_.number == "7").get.text should include("$5,000")
      dto.get.findings shouldBe empty
    }

    it("reconstructs it as of 2021, after the repeal, and surfaces the dangling citation") {
      val (status, dto) = get[LawAsOfDto]("/api/law/asof/model-chemical-safety-act?date=2021-01-01T00:00:00Z")
      status shouldBe Status.Ok
      dto.get.sections.map(_.number) should not contain "3"
      dto.get.findings should not be empty
      dto.get.findings.map(_.path) should contain("/section/7")
    }

    it("reconstructs the French legal interest rate ordonnance before and after its 2015 reform") {
      val (_, before) = get[LawAsOfDto]("/api/law/asof/taux-interet-legal-2014-947?date=2014-06-01T00:00:00Z")
      before.get.sections.find(_.number == "2").get.text should include("bons du Trésor")

      val (_, after) = get[LawAsOfDto]("/api/law/asof/taux-interet-legal-2014-947?date=2016-01-01T00:00:00Z")
      after.get.sections.find(_.number == "2").get.text should include("deux taux distincts")
    }

    it("reconstructs Belgium's euthanasia law before and after the 2014 minors amendment") {
      val (_, before) = get[LawAsOfDto]("/api/law/asof/belgium-euthanasia?date=2010-01-01T00:00:00Z")
      before.get.sections.find(_.number == "3").get.text should not include "capacity of discernment"

      val (_, after) = get[LawAsOfDto]("/api/law/asof/belgium-euthanasia?date=2015-01-01T00:00:00Z")
      after.get.sections.find(_.number == "3").get.text should include("capacity of discernment")
    }

    it("reconstructs Canada's MAID framework before and after Bill C-7") {
      val (_, before) = get[LawAsOfDto]("/api/law/asof/canada-maid?date=2018-01-01T00:00:00Z")
      before.get.sections.find(_.number == "241.2").get.text should include("reasonably foreseeable")

      val (_, after) = get[LawAsOfDto]("/api/law/asof/canada-maid?date=2022-01-01T00:00:00Z")
      after.get.sections.find(_.number == "241.2").get.text should include("no longer required")
    }

    it("404s for an unknown item id") {
      get[LawAsOfDto]("/api/law/asof/no-such-statute?date=2020-01-01T00:00:00Z")._1 shouldBe Status.NotFound
    }

    it("400s for a malformed date") {
      get[LawAsOfDto]("/api/law/asof/model-chemical-safety-act?date=not-a-date")._1 shouldBe Status.BadRequest
    }
  }

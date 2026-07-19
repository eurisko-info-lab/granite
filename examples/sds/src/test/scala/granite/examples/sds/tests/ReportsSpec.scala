package granite.examples.sds.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.examples.sds.chemicals.Acetone
import granite.examples.sds.languages.SdsProjection
import granite.examples.sds.reports.SdsReports
import granite.kernel.reports.ReportFieldSource

/** `SdsReports.eucClp` is hand-authored, not reflected off `Acetone.pure` --
  * these specs are the guard against the two silently drifting apart: every
  * `FromTree` path the report definition names must actually resolve via
  * `SdsProjection` against the real base substance, with one documented
  * exemption: `"revisionNote"` (SS16, "indication of changes from the
  * previous version") is expected to be genuinely absent on the pristine,
  * never-revised base -- there is no prior revision for it to note changes
  * from. Only a revised/adapted product (e.g. `AcetoneIndustrial`'s shadow
  * overlay) sets it. This is deliberate, real-world SDS behavior, not a
  * report/base drift the guard should catch -- and it's the one field that
  * lets `SdsReportsApi`'s report-instance view demonstrate an `"added"`
  * field (a value the item has that the base genuinely doesn't) through
  * the default `main`/Acetone.pure base, rather than only via `?base=`.
  */
class ReportsSpec extends AnyFunSpec with Matchers:

  private val acetone = Acetone.pure
  private val exemptFromBase = Set("revisionNote")

  private def resolves(path: String): Boolean =
    val sectionPath = path.split("/").take(3).mkString("/") // "/section/N"
    SdsProjection.view(acetone, sectionPath).exists(_.fields.exists(_.path == path))

  describe("SdsReports.eucClp") {
    it("covers all 16 mandatory SDS sections") {
      SdsReports.eucClp.sections.map(_.number) shouldBe (1 to 16).toList
    }

    it("has every FromTree field path actually resolve against Acetone.pure, except the documented exemption") {
      for
        section <- SdsReports.eucClp.sections
        field <- section.fields
        if !exemptFromBase.contains(field.name)
      do
        field.source match
          case ReportFieldSource.FromTree(path) =>
            withClue(s"${section.number}/${field.name} -> $path: ") {
              resolves(path) shouldBe true
            }
          case ReportFieldSource.ReportOwn(_) =>
            fail(s"eucClp field ${field.name} should be FromTree, not ReportOwn")
    }

    it("leaves revisionNote genuinely absent on Acetone.pure (the exemption is real, not stale)") {
      resolves("/section/16/revisionNote") shouldBe false
    }
  }

  describe("SdsReports.hazmatDataSheet") {
    it("mixes tree-derived and report-own fields") {
      val allFields = SdsReports.hazmatDataSheet.sections.flatMap(_.fields)
      allFields.exists(_.source.isInstanceOf[ReportFieldSource.FromTree]) shouldBe true
      allFields.exists(_.source.isInstanceOf[ReportFieldSource.ReportOwn]) shouldBe true
    }

    it("has every FromTree field path actually resolve against Acetone.pure") {
      for
        section <- SdsReports.hazmatDataSheet.sections
        field <- section.fields
      do
        field.source match
          case ReportFieldSource.FromTree(path) =>
            withClue(s"${section.number}/${field.name} -> $path: ") {
              resolves(path) shouldBe true
            }
          case ReportFieldSource.ReportOwn(_) => ()
    }
  }

  describe("SdsReports.all") {
    it("lists both report definitions") {
      SdsReports.all.map(_.id) shouldBe List("sds-eu-clp", "doe-hazmat-attachment-b")
    }
  }

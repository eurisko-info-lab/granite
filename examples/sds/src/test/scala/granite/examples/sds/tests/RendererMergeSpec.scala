package granite.examples.sds.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.examples.sds.chemicals.Acetone
import granite.examples.sds.languages.{Audience, Locale}
import granite.examples.sds.products.SecretBlendDegreaser
import granite.examples.sds.render.SdsRenderer

/** `SdsRenderer`'s opt-in merge-with-base rendering (the same `ChangeKind`
  * classification `SdsReportsApi`'s report-instance view uses, reused here
  * rather than duplicated) -- and the guarantee that leaving `base` unset
  * renders exactly what it always did: only the item's own real data.
  */
class RendererMergeSpec extends AnyFunSpec with Matchers:

  private val degreaser = SecretBlendDegreaser.substance // only populates sections 1-3
  private val acetone = Acetone.pure // populates all 16
  private val merged = SdsRenderer.renderHtml(degreaser, Locale.En, Audience.Public, base = Some(acetone))

  describe("SdsRenderer.renderHtml without a base (default)") {
    it("renders only the item's own sections -- nothing invented from elsewhere") {
      val html = SdsRenderer.renderHtml(degreaser, Locale.En, Audience.Public)
      html should include("SECTION 1:")
      html should include("SECTION 2:")
      html should include("SECTION 3:")
      html should not include "SECTION 9:"
      html should not include "SECTION 16:"
    }

    it("has no change-coloring markup at all") {
      val html = SdsRenderer.renderHtml(degreaser, Locale.En, Audience.Public)
      html should not include "field-added"
      html should not include "field-replaced"
      html should not include "field-inherited"
      html should not include "field-deleted"
      html should not include "change-legend"
    }
  }

  describe("SdsRenderer.renderHtml with a base (opt-in merge)") {
    it("includes sections the item itself lacks, pulled in from the base") {
      merged should include("SECTION 9:")
      merged should include("SECTION 16:")
    }

    it("colors the item's own override as replaced") {
      merged should include("""class="field-replaced"""")
      merged should include("Acetone Cleaning Solvent PRO")
    }

    it("colors a field within a section the item does carry as inherited") {
      // section 1 exists on the item (just productName); "Synonyms" falls back to Acetone's.
      merged should include("""class="field-inherited"""")
    }

    it("colors a field whose whole containing section is absent from the item as deleted") {
      // section 9 doesn't exist on this composed mixture at all.
      merged should include("""class="field-deleted"""")
    }

    it("shows the change legend explaining the color coding") {
      merged should include("change-legend")
    }

    it("does not change the underlying document hash -- merging is render-only") {
      SdsRenderer.render(degreaser, Locale.En, Audience.Public, base = Some(acetone)).documentHash shouldBe
        SdsRenderer.render(degreaser, Locale.En, Audience.Public).documentHash
    }
  }

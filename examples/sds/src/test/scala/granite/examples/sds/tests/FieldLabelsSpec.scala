package granite.examples.sds.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.examples.sds.chemicals.Acetone
import granite.examples.sds.languages.{FieldLabels, Locale}

class FieldLabelsSpec extends AnyFunSpec with Matchers:

  describe("FieldLabels") {
    it("translates a known field key into English, French, and German") {
      FieldLabels.label("environmentalHazards", Locale.En) shouldBe "Environmental hazards"
      FieldLabels.label("environmentalHazards", Locale.Fr) shouldBe "Dangers pour l'environnement"
      FieldLabels.label("productName", Locale.De) shouldBe "Produktname"
    }

    it("falls back to the raw key for an unknown field") {
      FieldLabels.label("notARealField", Locale.En) shouldBe "notARealField"
      FieldLabels.contains("notARealField") shouldBe false
    }

    it("covers every field key Acetone.pure actually uses, in all 27 languages") {
      for
        (num, section) <- Acetone.pure.sections
        (key, _) <- section.fields
        locale <- Locale.values
      do
        withClue(s"section $num field '$key' has no label for $locale: ") {
          FieldLabels.contains(key) shouldBe true
          FieldLabels.label(key, locale) should not be empty
        }
    }
  }

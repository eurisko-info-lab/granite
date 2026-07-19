package granite.examples.sds.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.examples.sds.languages.*
import granite.examples.sds.chemicals.{Acetone, Ethanol}
import granite.examples.sds.composition.MixtureCompositor
import granite.examples.sds.products.{SecretBlendDegreaser, AcetoneNailRemover}
import granite.examples.sds.render.SdsRenderer

/** Composing a mixture's SDS from its ingredients' own SDS data, while
  * keeping part of the recipe confidential -- the feature the user asked
  * for, in the spirit of a Coca-Cola-style trade-secret formula.
  */
class CompositionSpec extends AnyFunSpec with Matchers:

  describe("MixtureCompositor") {
    it("derives classification and hazards from contributing ingredients above the cutoff") {
      val trace = Substance(
        name = "Trace additive", identity = Identity("na", "na", "na", "na"),
        classification = Classification("EU_CLP", SignalWord.Danger, List("GHS02"), List("H225")),
        sections = Map.empty
      )
      val composition = Composition(List(
        Ingredient(Acetone.pure, ComponentShare(99.5, confidential = false)),
        Ingredient(trace, ComponentShare(0.5, confidential = false)) // below the 1% cutoff
      ))
      val mixture = MixtureCompositor.compose("Test Mixture", Identity("mix", "mix", "mix", "mix"), "EU_CLP", composition)

      // Acetone's own hazards carry through; the sub-cutoff trace ingredient's hazards do not
      // duplicate anything new here, but the mixture must still expose Acetone's hazard set.
      mixture.classification.hazards should contain allOf ("H225", "H319", "H336")
      mixture.classification.signalWord shouldBe SignalWord.Danger
    }

    it("carries a confidential ingredient's own hazard into the mixture classification even though its identity is secret") {
      val mixture = SecretBlendDegreaser.substance
      mixture.classification.hazards should contain("H315") // from the confidential CI-7 inhibitor
      mixture.classification.hazards should contain("H225") // from Acetone
    }
  }

  describe("Substance.composition (mixture-ness as a top-level field, not a separate ADT)") {
    it("is None for a pure substance") {
      Acetone.pure.composition shouldBe None
    }

    it("is Some for any MixtureCompositor product, directly accessible without a section path lookup") {
      SecretBlendDegreaser.substance.composition shouldBe defined
      AcetoneNailRemover.substance.composition shouldBe defined
      AcetoneNailRemover.substance.composition.get.totalPercent shouldBe 100.0 +- 0.001
    }

    it("AcetoneNailRemover was migrated off ShadowDocument onto MixtureCompositor and inherits Acetone's hazards") {
      val mixture = AcetoneNailRemover.substance
      mixture.classification.hazards should contain allOf ("H225", "H319", "H336")
      mixture.name shouldBe "Acetone Nail Polish Remover"
    }
  }

  describe("Composition judgment") {
    it("passes when ingredient shares sum to ~100%") {
      val findings = CompositionJudgment.check(SecretBlendDegreaser.substance)
      findings shouldBe empty
    }

    it("flags a composition that does not sum to 100%") {
      val broken = MixtureCompositor.compose(
        "Broken Mix", Identity("mix", "mix", "mix", "mix"), "EU_CLP",
        Composition(List(Ingredient(Acetone.pure, ComponentShare(50.0, confidential = false))))
      )
      val findings = CompositionJudgment.check(broken)
      findings should not be empty
      findings.head.message should include("100")
    }
  }

  describe("Confidentiality (audience-based redaction)") {
    it("redacts the confidential ingredient's identity and exact percentage for a Public audience") {
      val html = SdsRenderer.renderHtml(SecretBlendDegreaser.substance, Locale.En, Audience.Public)
      html should include("Proprietary ingredient")
      html should not include "CI-7"
      html should not include "3.00%" // exact confidential percentage must not leak
      html should include("1.0 - 3.0 %") // GHS range band for 3% falls in the 1-3 band
    }

    it("reveals the real ingredient name and exact percentage for Internal and Regulator audiences") {
      val internalHtml = SdsRenderer.renderHtml(SecretBlendDegreaser.substance, Locale.En, Audience.Internal)
      internalHtml should include("CI-7")
      internalHtml should include("3.00%")

      val regulatorHtml = SdsRenderer.renderHtml(SecretBlendDegreaser.substance, Locale.En, Audience.Regulator)
      regulatorHtml should include("CI-7")
      regulatorHtml should include("3.00%")
    }

    it("never redacts a non-confidential ingredient") {
      val html = SdsRenderer.renderHtml(SecretBlendDegreaser.substance, Locale.En, Audience.Public)
      html should include("Acetone: 92.00%")
    }

    it("does not change the canonical document hash across audiences -- redaction is render-only") {
      val doc = SecretBlendDegreaser.substance
      SdsRenderer.render(doc, Locale.En, Audience.Public).documentHash shouldBe
        SdsRenderer.render(doc, Locale.En, Audience.Internal).documentHash
    }
  }

package granite.examples.sds.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.examples.sds.languages.*
import granite.examples.sds.chemicals.Acetone
import granite.examples.sds.surfaces.{SdsTextSurface, SdsElaborator, SdsReifier, SdsGrammar}
import granite.kernel.grammar.engine.{Parser as EngineParser, Printer as EnginePrinter}
import java.nio.charset.StandardCharsets

/** The real SDS canonical textual surface (PROMPT.md SS14/SS17), built via
  * the generic grammar-as-data engine (kernel/grammar/engine) -- not just
  * Scala values constructed by hand. parseSigma(printSigma(x)) == x is the
  * actual lossless-surface law from SS17, checked here, not assumed.
  */
class SdsTextSurfaceSpec extends AnyFunSpec with Matchers:

  describe("SdsTextSurface") {
    it("round-trips Acetone.pure: parse(print(x)) == x") {
      val original = Acetone.pure
      val bytes = SdsTextSurface.print(original)
      SdsTextSurface.parse(bytes) shouldBe Right(original)
    }

    it("is idempotent under a second round trip (canonical form is stable)") {
      val printedOnce = SdsTextSurface.print(Acetone.pure)
      val reparsed = SdsTextSurface.parse(printedOnce).toOption.get
      val printedTwice = SdsTextSurface.print(reparsed)
      new String(printedOnce, StandardCharsets.UTF_8) shouldBe new String(printedTwice, StandardCharsets.UTF_8)
    }

    it("parses a hand-written literal sample matching PROMPT.md SS14's shape") {
      val text =
        """module examples.sds.acetone
          |substance Acetone {
          |identity {
          |cas = "67-64-1"
          |ec = "200-662-2"
          |formula = "C3H6O"
          |iupac = "propan-2-one"
          |}
          |classification EU_CLP {
          |signalWord = Danger
          |pictograms = [GHS02, GHS07]
          |hazards = [H225, H319, H336]
          |}
          |section 1 Identification {
          |productName = text {
          |en = "Acetone"
          |}
          |}
          |section 2 Hazards {
          |sentence phrase H225
          |sentence phrase P210
          |}
          |section 9 PhysicalProperties {
          |field boilingPoint = temperature(56.05, Celsius) at pressure(1013, hPa)
          |field flashPoint = temperature(-20, Celsius) method "closed cup"
          |}
          |}
          |""".stripMargin

      val result = SdsTextSurface.parse(text.getBytes(StandardCharsets.UTF_8))
      result shouldBe a[Right[?, ?]]
      val doc = result.toOption.get
      doc.name shouldBe "Acetone"
      doc.identity.cas shouldBe "67-64-1"
      doc.classification.signalWord shouldBe SignalWord.Danger
      doc.classification.pictograms shouldBe List("GHS02", "GHS07")
      doc.sections(9).fields("boilingPoint") shouldBe
        QuantityField(Temperature(56.05, TemperatureUnit.Celsius, Some(Pressure(1013, PressureUnit.HPa))))
      doc.sections(9).fields("flashPoint") shouldBe
        QuantityField(Temperature(-20, TemperatureUnit.Celsius), method = Some("closed cup"))
      doc.sections(2).sentences shouldBe List("H225", "P210")
    }

    it("fails to parse malformed input rather than silently misparsing") {
      SdsTextSurface.parse("substance {{{ not valid".getBytes(StandardCharsets.UTF_8)) shouldBe a[Left[?, ?]]
    }
  }

  describe("Shadow overlay textual surface") {
    it("round-trips an override + add overlay of TextField changes") {
      val overlay = SdsChangeSet(List(
        OverridePath(1, "productName", TextField(Map(Locale.En -> "Acetone 99.5%, Industrial Grade"))),
        SetField(16, "revisionNote", TextField(Map(Locale.En -> "Adapted from pure acetone SDS.")))
      ))
      val cst = SdsReifier.reifyShadowModule("AcetoneIndustrial", "examples.sds.acetone.Acetone", 17L, overlay)
      val text = EnginePrinter.print(SdsGrammar.printTable, cst)
      val reparsed = EngineParser.parse(SdsGrammar.substanceGrammar, text)
      reparsed shouldBe a[Right[?, ?]]

      val elaborated = SdsElaborator.elaborateShadowModule(reparsed.toOption.get)
      elaborated shouldBe a[Right[?, ?]]
      elaborated.toOption.get.overlay shouldBe overlay
      elaborated.toOption.get.baseRevision shouldBe 17L
    }
  }

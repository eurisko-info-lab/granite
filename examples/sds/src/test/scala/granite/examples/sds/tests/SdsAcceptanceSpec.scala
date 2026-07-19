package granite.examples.sds.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.kernel.meta.*
import granite.kernel.changes.ChangeLaws
import granite.kernel.evidence.{Provenance, TrustLevel, TrustPolicy}
import granite.kernel.judgments.Severity
import granite.kernel.canonical.Hasher

import granite.repo.patches.{Patch, PatchId}
import granite.repo.merge.{Merge, MergeResult}
import granite.repo.rebase.Rebase
import granite.repo.localstore.LocalRepo
import granite.repo.branches.BranchName

import granite.sharing.ledger.Ledger
import granite.sharing.publication.Publication
import granite.sharing.signatures.Signatures

import granite.examples.sds.languages.*
import granite.examples.sds.languages.given
import granite.examples.sds.chemicals.Acetone
import granite.examples.sds.products.AcetoneIndustrial
import granite.examples.sds.render.SdsRenderer
import granite.examples.sds.tutorial.SdsTutorial

import java.time.Instant

/** Implements the acceptance scenarios from PROMPT.md SS20 against the real
  * kernel/repo/sharing/SDS code, not mocks.
  */
class SdsAcceptanceSpec extends AnyFunSpec with Matchers:

  describe("Bootstrap") {
    it("a language pack's LanguageDef describes itself and names at least one surface classification") {
      val sdsDef = LanguageDef("SDS", "1.0", List(
        SortDef("Substance", List(ConstructorDef("Substance", List(
          FieldDef("name", "String"), FieldDef("identity", "Identity"), FieldDef("sections", "Map[Int,Section]")
        )))),
        SortDef("SdsChange", List(
          ConstructorDef("SetField", List(FieldDef("section", "Int"), FieldDef("field", "String"), FieldDef("value", "SdsField")))
        ))
      ))
      sdsDef.describesItself shouldBe true
      sdsDef.sort("SdsChange") shouldBe defined
    }
  }

  describe("Free changes") {
    it("derives DSDS terms from editor operations and applyL applies them") {
      val doc = Acetone.pure
      val change = SdsChangeSet.one(SetField(9, "flashPoint", QuantityField(Temperature(-18, TemperatureUnit.Celsius))))
      val updated = sdsChangeAlgebra.apply(doc, change)
      updated.isRight shouldBe true
      updated.toOption.get.sections(9).fields("flashPoint") shouldBe QuantityField(Temperature(-18, TemperatureUnit.Celsius))
    }

    it("satisfies the ChangeAlgebra laws: identity and associative apply") {
      val doc = Acetone.pure
      val a = SdsChangeSet.one(SetField(9, "flashPoint", QuantityField(Temperature(-18, TemperatureUnit.Celsius))))
      val b = SdsChangeSet.one(SetField(1, "productName", TextField(Map(Locale.En -> "Acetone Renamed"))))
      ChangeLaws.identity(sdsChangeAlgebra, doc) shouldBe true
      ChangeLaws.associativeApply(sdsChangeAlgebra, doc, a, b) shouldBe true
      ChangeLaws.commuteIfIndependent(sdsChangeAlgebra, doc, a, b) shouldBe true
    }
  }

  describe("SDS shadow") {
    it("inherits non-overridden fields and localizes overridden ones") {
      val base17 = Acetone.pure.copy(revision = 17)
      val shadow = AcetoneIndustrial.shadow
      val effective = shadow.effective(base17).toOption.get

      // overridden: productName changed
      effective.sections(1).fields("productName") should not be base17.sections(1).fields("productName")
      // inherited: boilingPoint untouched by the overlay
      effective.sections(9).fields("boilingPoint") shouldBe base17.sections(9).fields("boilingPoint")
    }
  }

  describe("Rebase") {
    it("AcetoneIndustrial inherits a base change to a non-overridden field") {
      val base17 = Acetone.pure.copy(revision = 17)
      val shadow = AcetoneIndustrial.shadow
      val base18 = SdsInterpreter.applyOne(base17,
        SetField(9, "boilingPoint", QuantityField(Temperature(56.2, TemperatureUnit.Celsius)))).toOption.get

      val outcome = Rebase.rebase(sdsChangeAlgebra)(base17, base18, shadow.overlay)
      outcome.conflictedPaths shouldBe empty

      val effective = SdsInterpreter.apply(base18, outcome.rebased).toOption.get
      effective.sections(9).fields("boilingPoint") shouldBe QuantityField(Temperature(56.2, TemperatureUnit.Celsius))
    }
  }

  describe("Conflict") {
    it("flags a semantic conflict when the base changes a field the shadow overrides") {
      val base17 = Acetone.pure.copy(revision = 17)
      // a shadow that specifically overrides boilingPoint (SS20's own example)
      val overlay = SdsChangeSet.one(SetField(9, "boilingPoint", QuantityField(Temperature(55.0, TemperatureUnit.Celsius))))
      val base18 = SdsInterpreter.applyOne(base17,
        SetField(9, "boilingPoint", QuantityField(Temperature(57.0, TemperatureUnit.Celsius)))).toOption.get

      val outcome = Rebase.rebase(sdsChangeAlgebra)(base17, base18, overlay)
      outcome.conflictedPaths should contain("/section/9/boilingPoint")

      // the local (shadow) value remains authoritative until reviewed
      val effective = SdsInterpreter.apply(base18, outcome.rebased).toOption.get
      effective.sections(9).fields("boilingPoint") shouldBe QuantityField(Temperature(55.0, TemperatureUnit.Celsius))
    }
  }

  describe("Units") {
    it("rejects LD50 expressed as a temperature") {
      val doc = Acetone.pure.copy(sections = Acetone.pure.sections.updated(
        11, Section(11, "Toxicology", Map("LD50" -> QuantityField(Temperature(56, TemperatureUnit.Celsius))))
      ))
      val findings = UnitJudgment.check(doc)
      findings.map(_.path) should contain("/section/11/LD50")
      findings.head.severity shouldBe Severity.Error
    }
  }

  describe("Multilingual staleness") {
    it("marks a French translation stale once the English source hash changes") {
      val enHash1 = Hasher.sha256("Acetone".getBytes("UTF-8"))
      val translations = Map(
        Locale.En -> TranslatedText("Acetone", enHash1, TranslationState.HumanReviewed),
        Locale.Fr -> TranslatedText("Acetone", enHash1, TranslationState.HumanReviewed)
      )
      val enHash2 = Hasher.sha256("Acetone (new name)".getBytes("UTF-8"))
      val restaled = Multilingual.restale(translations, enHash2)
      restaled(Locale.Fr).state shouldBe TranslationState.StaleBecauseSourceChanged
      restaled(Locale.En).state shouldBe TranslationState.HumanReviewed
    }

    it("never stales an official corpus phrase") {
      val hash = Hasher.sha256("H225".getBytes("UTF-8"))
      val translations = Map(Locale.Fr -> TranslatedText("officiel", hash, TranslationState.OfficialCorpus))
      val restaled = Multilingual.restale(translations, "some-other-hash")
      restaled(Locale.Fr).state shouldBe TranslationState.OfficialCorpus
    }
  }

  describe("Repository merge") {
    it("commutes two independent SDS changes with no conflict") {
      val a = mkPatch(SdsChangeSet.one(SetField(9, "flashPoint", QuantityField(Temperature(-18, TemperatureUnit.Celsius)))))
      val b = mkPatch(SdsChangeSet.one(SetField(1, "productName", TextField(Map(Locale.Fr -> "Acetone (FR)")))))
      Merge(Nil, List(a), List(b)) match
        case MergeResult.Merged(_) => succeed
        case MergeResult.Conflicted(_, cs) => fail(s"expected a clean merge, got conflicts: $cs")
    }
  }

  describe("Repository conflict") {
    it("produces a typed semantic conflict when two branches edit the same path") {
      val a = mkPatch(SdsChangeSet.one(SetField(9, "boilingPoint", QuantityField(Temperature(55.0, TemperatureUnit.Celsius)))))
      val b = mkPatch(SdsChangeSet.one(SetField(9, "boilingPoint", QuantityField(Temperature(57.0, TemperatureUnit.Celsius)))))
      Merge(Nil, List(a), List(b)) match
        case MergeResult.Conflicted(_, conflicts) => conflicts.map(_.path) should contain("/section/9/boilingPoint")
        case MergeResult.Merged(_) => fail("expected a conflict")
    }
  }

  describe("Chain sharing") {
    it("records artifact hashes, change hash, branch head, signature, and policy certificate") {
      val ledger = new Ledger
      val keyPair = Signatures.generateKeyPair()
      val ref = Publication.publish(
        ledger,
        artifactHash = Hasher.hashOf(Acetone.pure),
        languagePackHash = Hasher.sha256("sds-v1".getBytes("UTF-8")),
        changeHash = Hasher.sha256("acetone-industrial-overlay".getBytes("UTF-8")),
        branchHead = "acetone-industrial",
        privateKey = keyPair.getPrivate,
        policyCertificate = "eu-clp-reviewed"
      )
      ledger.isValid shouldBe true
      val block = ledger.chain.find(_.index == ref.blockIndex).get
      block.event.artifactHash shouldBe Hasher.hashOf(Acetone.pure)
      block.event.branchHead shouldBe "acetone-industrial"
      block.event.signature should not be empty
      block.event.policyCertificate shouldBe "eu-clp-reviewed"
    }
  }

  describe("Branch from chain") {
    it("lets a new local repository branch from a published reference and apply local patches") {
      val ledger = new Ledger
      val keyPair = Signatures.generateKeyPair()
      val base = Acetone.pure
      val ref = Publication.publish(
        ledger, Hasher.hashOf(base), Hasher.sha256("sds-v1".getBytes("UTF-8")),
        Hasher.sha256("initial".getBytes("UTF-8")), "main", keyPair.getPrivate, "eu-clp-reviewed"
      )
      Publication.branchFrom(ledger, ref) shouldBe defined

      val repo = new LocalRepo[Substance, SdsChangeSet]
      val id = repo.store(base)
      repo.branches.create(BranchName("local-from-chain"))
      repo.record(mkPatch(SdsChangeSet.one(SetField(9, "flashPoint", QuantityField(Temperature(-18, TemperatureUnit.Celsius))))))
      repo.snapshot(id) shouldBe Some(base)
    }
  }

  describe("SDS rendering") {
    it("records document hash, phrase corpus hash, template hash, and renderer hash") {
      val base17 = Acetone.pure.copy(revision = 17)
      val shadow = AcetoneIndustrial.shadow
      val effectiveIndustrial = shadow.effective(base17).toOption.get
      val record = SdsRenderer.render(effectiveIndustrial, Locale.Fr)

      record.documentHash shouldBe Hasher.hashOf(effectiveIndustrial)
      record.phraseCorpusHash should not be empty
      record.templateHash shouldBe SdsRenderer.templateHash
      record.rendererHash shouldBe SdsRenderer.rendererHash
      record.html should include("document hash:")
    }
  }

  describe("AI proposal") {
    it("stores an AI-suggested edit as a candidate requiring human review before commit") {
      val policy = TrustPolicy()
      val candidate = mkPatch(
        SdsChangeSet.one(SetField(1, "productName", TextField(Map(Locale.Fr -> "Acetone (proposition IA)")))),
        Provenance(TrustLevel.AiSuggested, author = "ai-translator")
      )
      policy.canAutoCommit(candidate.provenance.trust) shouldBe false
    }
  }

  describe("Acetone tutorial") {
    it("runs the full 15-step flow end-to-end") {
      val report = SdsTutorial.run()
      report.industrialProductName should include("Industrial Grade")
      report.conflictedPaths should contain("/section/1/productName")
      report.ledgerValid shouldBe true
      report.branchedBlockFound shouldBe true
    }
  }

  private def mkPatch(change: SdsChangeSet, provenance: Provenance = Provenance(TrustLevel.HumanReviewed, "tester")): Patch[SdsChangeSet] =
    Patch(PatchId(Hasher.sha256(change.toString.getBytes("UTF-8"))), change, Set.empty, provenance, Instant.now(), "test patch")

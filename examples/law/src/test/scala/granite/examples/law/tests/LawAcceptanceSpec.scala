package granite.examples.law.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.kernel.changes.ChangeLaws
import granite.kernel.canonical.Hasher
import granite.kernel.evidence.{Provenance, TrustLevel}

import granite.repo.patches.{Patch, PatchId}
import granite.repo.merge.{Merge, MergeResult}
import granite.repo.localstore.LocalRepo
import granite.repo.branches.BranchName

import granite.sharing.ledger.Ledger
import granite.sharing.publication.Publication
import granite.sharing.signatures.Signatures

import granite.examples.law.languages.*
import granite.examples.law.languages.given
import granite.examples.law.statutes.{ModelChemicalSafetyAct, GouvernancePubliqueOrdonnance, TauxInteretLegalOrdonnance, EuthanasiaLaws}
import granite.examples.law.tutorial.LawTutorial

import java.time.Instant

/** Acceptance scenarios for the Law/Core language pack, mirroring the
  * PKI/SDS acceptance suites' structure (PROMPT.md SS20) but over
  * Statute/DLaw -- a third, independent proof that kernel/repo/sharing are
  * language-agnostic, and the pack whose entire reason to exist is
  * `repo.reconstructAsOf`: real point-in-time statutory reconstruction.
  */
class LawAcceptanceSpec extends AnyFunSpec with Matchers:

  describe("Enact/amend/repeal") {
    it("enacts a new section") {
      val statute = LawInterpreter.applyOne(Statute("Test Act"), EnactSection(StatuteSection("1", "Title", "text"))).toOption.get
      statute.sections should contain key "1"
    }

    it("rejects enacting a section number that already exists") {
      val statute = LawInterpreter.applyOne(Statute("Test Act"), EnactSection(StatuteSection("1", "Title", "text"))).toOption.get
      LawInterpreter.applyOne(statute, EnactSection(StatuteSection("1", "Other", "other text"))) shouldBe a[Left[?, ?]]
    }

    it("amends an existing section's text") {
      val statute = LawInterpreter.applyOne(Statute("Test Act"), EnactSection(StatuteSection("1", "Title", "old text"))).toOption.get
      val amended = LawInterpreter.applyOne(statute, AmendSection("1", "new text")).toOption.get
      amended.sections("1").text shouldBe "new text"
    }

    it("rejects amending a section that doesn't exist") {
      LawInterpreter.applyOne(Statute("Test Act"), AmendSection("99", "text")) shouldBe a[Left[?, ?]]
    }

    it("repeals an existing section, removing it entirely") {
      val statute = LawInterpreter.applyOne(Statute("Test Act"), EnactSection(StatuteSection("1", "Title", "text"))).toOption.get
      val repealed = LawInterpreter.applyOne(statute, RepealSection("1")).toOption.get
      repealed.sections should not contain key("1")
    }

    it("rejects repealing a section that doesn't exist") {
      LawInterpreter.applyOne(Statute("Test Act"), RepealSection("99")) shouldBe a[Left[?, ?]]
    }
  }

  describe("CitationJudgment") {
    it("finds no dangling citations right after enactment") {
      val statute = LawInterpreter.apply(ModelChemicalSafetyAct.base, ModelChemicalSafetyAct.enactment).toOption.get
      CitationJudgment.check(statute) shouldBe empty
    }

    it("still finds no dangling citations after the 2015 amendment (no repeal yet)") {
      val statute = LawInterpreter.apply(
        ModelChemicalSafetyAct.base,
        LawChangeSet(ModelChemicalSafetyAct.enactment.changes ++ ModelChemicalSafetyAct.amendment2015.changes)
      ).toOption.get
      CitationJudgment.check(statute) shouldBe empty
    }

    it("flags Section 7's now-dangling citation to Section 3 after the 2020 repeal") {
      val statute = LawInterpreter.apply(
        ModelChemicalSafetyAct.base,
        LawChangeSet(ModelChemicalSafetyAct.enactment.changes ++ ModelChemicalSafetyAct.amendment2015.changes ++ ModelChemicalSafetyAct.amendment2020.changes)
      ).toOption.get
      val findings = CitationJudgment.check(statute)
      findings.map(_.path) should contain("/section/7")
      findings.map(_.message) should contain("Section 7 cites Section 3, which does not exist in this version of the statute")
    }
  }

  describe("Free changes and laws") {
    it("satisfies identity, associativity, and commute-if-independent") {
      val statute = Statute("Test Act")
      val a = LawChangeSet.one(EnactSection(StatuteSection("1", "Title", "text")))
      val b = LawChangeSet.one(EnactSection(StatuteSection("2", "Other", "other text")))

      ChangeLaws.identity(lawChangeAlgebra, statute) shouldBe true
      ChangeLaws.associativeApply(lawChangeAlgebra, statute, a, b) shouldBe true
      ChangeLaws.commuteIfIndependent(lawChangeAlgebra, statute, a, b) shouldBe true
    }
  }

  describe("Repository merge") {
    it("commutes two independent section enactments") {
      val a = mkPatch(LawChangeSet.one(EnactSection(StatuteSection("1", "Title", "text"))))
      val b = mkPatch(LawChangeSet.one(EnactSection(StatuteSection("2", "Other", "other text"))))
      Merge(Nil, List(a), List(b)) match
        case MergeResult.Merged(_) => succeed
        case MergeResult.Conflicted(_, cs) => fail(s"expected a clean merge, got conflicts: $cs")
    }

    it("flags a conflict when two branches amend the same section differently") {
      val a = mkPatch(LawChangeSet.one(AmendSection("5", "ours")))
      val b = mkPatch(LawChangeSet.one(AmendSection("5", "theirs")))
      Merge(Nil, List(a), List(b)) match
        case MergeResult.Conflicted(_, conflicts) => conflicts.map(_.path) should contain("/section/5")
        case MergeResult.Merged(_) => fail("expected a conflict")
    }
  }

  describe("Point-in-time reconstruction (repo.reconstructAsOf)") {
    def seededRepo(): LocalRepo[Statute, LawChangeSet] =
      val repo = new LocalRepo[Statute, LawChangeSet]()
      repo.branches.create(BranchName("main"))
      val enactPatch = mkPatchAt(ModelChemicalSafetyAct.enactment, ModelChemicalSafetyAct.enactedAt)
      val amend2015Patch = mkPatchAt(ModelChemicalSafetyAct.amendment2015, ModelChemicalSafetyAct.amendment2015At)
      val amend2020Patch = mkPatchAt(ModelChemicalSafetyAct.amendment2020, ModelChemicalSafetyAct.amendment2020At)
      List(enactPatch, amend2015Patch, amend2020Patch).foreach(repo.record)
      repo.branches.update(repo.branches.get(BranchName("main")).get.copy(head = List(enactPatch.id, amend2015Patch.id, amend2020Patch.id)))
      repo

    it("reconstructs the statute exactly as originally enacted, before any amendment") {
      val repo = seededRepo()
      val asEnacted = repo.reconstructAsOf(BranchName("main"), ModelChemicalSafetyAct.base, ModelChemicalSafetyAct.enactedAt).toOption.get
      asEnacted.sections("7").text should include("$5,000")
      asEnacted.sections should contain key "3"
    }

    it("reconstructs the statute as it stood between the two amendments") {
      val repo = seededRepo()
      val between = Instant.parse("2018-01-01T00:00:00Z")
      val asOf2018 = repo.reconstructAsOf(BranchName("main"), ModelChemicalSafetyAct.base, between).toOption.get
      asOf2018.sections("7").text should include("$25,000") // 2015 amendment applied
      asOf2018.sections should contain key "3" // not yet repealed
    }

    it("reconstructs the statute as it stood after the 2020 repeal, with Section 3 gone") {
      val repo = seededRepo()
      val after2020 = Instant.parse("2021-01-01T00:00:00Z")
      val asOf2021 = repo.reconstructAsOf(BranchName("main"), ModelChemicalSafetyAct.base, after2020).toOption.get
      asOf2021.sections should not contain key("3")
      asOf2021.sections("5").text should include("any substance designated as such by regulation")
    }

    it("a cutoff before enactment reconstructs the empty base, not a partial statute") {
      val repo = seededRepo()
      val before = Instant.parse("2000-01-01T00:00:00Z")
      repo.reconstructAsOf(BranchName("main"), ModelChemicalSafetyAct.base, before) shouldBe Right(ModelChemicalSafetyAct.base)
    }

    it("the reconstructed 2020 state is exactly when CitationJudgment first flags the dangling reference") {
      val repo = seededRepo()
      val asOf2018 = repo.reconstructAsOf(BranchName("main"), ModelChemicalSafetyAct.base, Instant.parse("2018-01-01T00:00:00Z")).toOption.get
      val asOf2021 = repo.reconstructAsOf(BranchName("main"), ModelChemicalSafetyAct.base, Instant.parse("2021-01-01T00:00:00Z")).toOption.get
      CitationJudgment.check(asOf2018) shouldBe empty
      CitationJudgment.check(asOf2021) should not be empty
    }
  }

  // Real-world example (see GouvernancePubliqueOrdonnance's doc comment for
  // the accuracy caveat: real instrument identifiers/dates/headline change,
  // illustrative section text) -- proof the pack isn't only demonstrable
  // against a fully-fictional statute.
  describe("Point-in-time reconstruction: ordonnance n° 2014-948 as amended by loi PACTE") {
    def seededRepo(): LocalRepo[Statute, LawChangeSet] =
      val repo = new LocalRepo[Statute, LawChangeSet]()
      repo.branches.create(BranchName("main"))
      val enactPatch = mkPatchAt(GouvernancePubliqueOrdonnance.enactment, GouvernancePubliqueOrdonnance.enactedAt)
      val pactePatch = mkPatchAt(GouvernancePubliqueOrdonnance.pacteAmendment, GouvernancePubliqueOrdonnance.pacteAmendmentAt)
      List(enactPatch, pactePatch).foreach(repo.record)
      repo.branches.update(repo.branches.get(BranchName("main")).get.copy(head = List(enactPatch.id, pactePatch.id)))
      repo

    it("as of 2016, Article 22's statutory-authorization threshold was 1,000 employees / EUR150m turnover") {
      val repo = seededRepo()
      val asOf2016 = repo.reconstructAsOf(BranchName("main"), GouvernancePubliqueOrdonnance.base, Instant.parse("2016-01-01T00:00:00Z")).toOption.get
      asOf2016.sections("22").text should include("1 000 salariés")
      asOf2016.sections("22").text should include("150 millions d'euros")
    }

    it("as of 2020, after loi PACTE, that threshold was lowered to 500 employees / EUR75m turnover") {
      val repo = seededRepo()
      val asOf2020 = repo.reconstructAsOf(BranchName("main"), GouvernancePubliqueOrdonnance.base, Instant.parse("2020-01-01T00:00:00Z")).toOption.get
      asOf2020.sections("22").text should include("500 salariés")
      asOf2020.sections("22").text should include("75 millions d'euros")
    }
  }

  describe("Point-in-time reconstruction: ordonnance n° 2014-947 (legal interest rate)") {
    def seededRepo(): LocalRepo[Statute, LawChangeSet] =
      val repo = new LocalRepo[Statute, LawChangeSet]()
      repo.branches.create(BranchName("main"))
      val priorPatch = mkPatchAt(TauxInteretLegalOrdonnance.priorRegime, TauxInteretLegalOrdonnance.priorRegimeAt)
      val reformPatch = mkPatchAt(TauxInteretLegalOrdonnance.reform, TauxInteretLegalOrdonnance.reformInForceAt)
      List(priorPatch, reformPatch).foreach(repo.record)
      repo.branches.update(repo.branches.get(BranchName("main")).get.copy(head = List(priorPatch.id, reformPatch.id)))
      repo

    it("before 2015, a single legal rate was set once a year from Treasury bond yields") {
      val repo = seededRepo()
      val before2015 = repo.reconstructAsOf(BranchName("main"), TauxInteretLegalOrdonnance.base, Instant.parse("2014-06-01T00:00:00Z")).toOption.get
      before2015.sections("2").text should include("bons du Trésor")
    }

    it("from 1 January 2015, ordonnance n° 2014-947 replaced it with dual, semi-annual, ECB-linked rates") {
      val repo = seededRepo()
      val asOf2016 = repo.reconstructAsOf(BranchName("main"), TauxInteretLegalOrdonnance.base, Instant.parse("2016-01-01T00:00:00Z")).toOption.get
      asOf2016.sections("2").text should include("deux taux distincts")
      asOf2016.sections("2").text should include("Banque centrale européenne")
    }
  }

  describe("Global usefulness: the same mechanism over real, unrelated jurisdictions' assisted-dying laws") {
    def belgiumRepo(): LocalRepo[Statute, LawChangeSet] =
      val repo = new LocalRepo[Statute, LawChangeSet]()
      repo.branches.create(BranchName("belgium"))
      val enactPatch = mkPatchAt(EuthanasiaLaws.Belgium.enactment, EuthanasiaLaws.Belgium.enactedAt)
      val amendPatch = mkPatchAt(EuthanasiaLaws.Belgium.minorsAmendment, EuthanasiaLaws.Belgium.minorsAmendmentAt)
      List(enactPatch, amendPatch).foreach(repo.record)
      repo.branches.update(repo.branches.get(BranchName("belgium")).get.copy(head = List(enactPatch.id, amendPatch.id)))
      repo

    def canadaRepo(): LocalRepo[Statute, LawChangeSet] =
      val repo = new LocalRepo[Statute, LawChangeSet]()
      repo.branches.create(BranchName("canada"))
      val c14Patch = mkPatchAt(EuthanasiaLaws.Canada.enactment, EuthanasiaLaws.Canada.c14RoyalAssentAt)
      val c7Patch = mkPatchAt(EuthanasiaLaws.Canada.c7Amendment, EuthanasiaLaws.Canada.c7RoyalAssentAt)
      List(c14Patch, c7Patch).foreach(repo.record)
      repo.branches.update(repo.branches.get(BranchName("canada")).get.copy(head = List(c14Patch.id, c7Patch.id)))
      repo

    it("Belgium: as of 2010, euthanasia for minors was not yet permitted at any age") {
      val repo = belgiumRepo()
      val asOf2010 = repo.reconstructAsOf(BranchName("belgium"), EuthanasiaLaws.Belgium.base, Instant.parse("2010-01-01T00:00:00Z")).toOption.get
      asOf2010.sections("3").text should include("adult or emancipated minor")
      asOf2010.sections("3").text should not include "capacity of discernment"
    }

    it("Belgium: as of 2015, after the 2014 amendment, the age restriction for minors was gone") {
      val repo = belgiumRepo()
      val asOf2015 = repo.reconstructAsOf(BranchName("belgium"), EuthanasiaLaws.Belgium.base, Instant.parse("2015-01-01T00:00:00Z")).toOption.get
      asOf2015.sections("3").text should include("capacity of discernment")
    }

    it("Canada: as of 2018, MAID eligibility still required a reasonably foreseeable natural death") {
      val repo = canadaRepo()
      val asOf2018 = repo.reconstructAsOf(BranchName("canada"), EuthanasiaLaws.Canada.base, Instant.parse("2018-01-01T00:00:00Z")).toOption.get
      asOf2018.sections("241.2").text should include("reasonably foreseeable")
      asOf2018.sections("241.2").text should not include "no longer required"
    }

    it("Canada: as of 2022, after Bill C-7, that requirement had been removed") {
      val repo = canadaRepo()
      val asOf2022 = repo.reconstructAsOf(BranchName("canada"), EuthanasiaLaws.Canada.base, Instant.parse("2022-01-01T00:00:00Z")).toOption.get
      asOf2022.sections("241.2").text should include("no longer required")
    }

    it("proves the SAME repo/reconstructAsOf mechanism handles two unrelated jurisdictions as independent branches") {
      val belgium = belgiumRepo()
      val canada = canadaRepo()
      // different countries, different legal systems, same generic mechanism, no special-casing anywhere
      belgium.reconstructAsOf(BranchName("belgium"), EuthanasiaLaws.Belgium.base, EuthanasiaLaws.Belgium.enactedAt) shouldBe a[Right[?, ?]]
      canada.reconstructAsOf(BranchName("canada"), EuthanasiaLaws.Canada.base, EuthanasiaLaws.Canada.c14RoyalAssentAt) shouldBe a[Right[?, ?]]
    }
  }

  describe("Chain sharing") {
    it("publishes a signed proof of a reconstructed historical statute to the sharing ledger") {
      val statute = LawInterpreter.apply(ModelChemicalSafetyAct.base, ModelChemicalSafetyAct.enactment).toOption.get
      val ledger = new Ledger
      val privateKey = Signatures.generateKeyPair().getPrivate
      val ref = Publication.publish(
        ledger,
        artifactHash = Hasher.hashOf(statute),
        languagePackHash = Hasher.sha256("law-v1".getBytes("UTF-8")),
        changeHash = Hasher.sha256("enactment".getBytes("UTF-8")),
        branchHead = "main",
        privateKey = privateKey,
        policyCertificate = "legislature-of-record-signature"
      )
      ledger.isValid shouldBe true
      Publication.branchFrom(ledger, ref) shouldBe defined
    }
  }

  describe("Law tutorial") {
    it("runs end-to-end: enact, amend twice, reconstruct at three points in time, and publish") {
      val report = LawTutorial.run()
      report.asEnactedSection5 should include("must be stored in a sealed, labeled container")
      report.asAmended2015Section7 should include("$25,000")
      report.asAmended2020Section5 should include("any substance designated as such by regulation")
      report.citationFindingsBeforeRepeal shouldBe empty
      report.citationFindingsAfterRepeal should not be empty
      report.ledgerValid shouldBe true
    }

    it("signs the ledger publication with a real PKI certificate, not an anonymous keypair (PKI/Core -> Law/Core)") {
      val report = LawTutorial.run()
      report.publisherCertificateSerial shouldBe "leaf-legislature-01"
      report.publisherChainValid shouldBe true
    }
  }

  private def mkPatch(change: LawChangeSet): Patch[LawChangeSet] =
    mkPatchAt(change, Instant.now())

  private def mkPatchAt(change: LawChangeSet, at: Instant): Patch[LawChangeSet] =
    Patch(PatchId(Hasher.sha256(s"$change|$at".getBytes("UTF-8"))), change, Set.empty,
      Provenance(TrustLevel.HumanReviewed, "tester"), at, "test patch")

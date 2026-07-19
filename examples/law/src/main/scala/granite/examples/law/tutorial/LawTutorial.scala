package granite.examples.law.tutorial

import granite.examples.law.languages.*
import granite.examples.law.languages.given
import granite.examples.law.statutes.ModelChemicalSafetyAct
import granite.examples.pki.languages.*
import granite.examples.pki.authorities.DemoPki
import granite.kernel.canonical.Hasher
import granite.kernel.evidence.{Provenance, TrustLevel}
import granite.repo.localstore.LocalRepo
import granite.repo.branches.BranchName
import granite.repo.patches.{Patch, PatchId}
import granite.sharing.ledger.Ledger
import granite.sharing.publication.Publication
import granite.sharing.chainrefs.ChainRef
import java.time.Instant

final case class LawTutorialReport(
  asEnactedSection5: String,
  asAmended2015Section7: String,
  asAmended2020Section5: String,
  citationFindingsBeforeRepeal: List[String],
  citationFindingsAfterRepeal: List[String],
  reconstructedHashAsOf2020: String,
  publisherCertificateSerial: String,
  publisherChainValid: Boolean,
  chainRef: ChainRef,
  ledgerValid: Boolean
)

/** Drives the point-in-time story end-to-end (PROMPT.md SS6's append-only
  * patch log, actually queried by time): enact a statute, amend it twice
  * over real dates, reconstruct it as it stood at three different points in
  * its history via `repo.reconstructAsOf`, run `CitationJudgment` at each
  * reconstruction to show a real drafting defect (a dangling cross-
  * reference) that only appears *after* the 2020 repeal -- and publish a
  * signed proof of the reconstructed 2020 text to the sharing ledger.
  *
  * The publication is signed by a real PKI/Core certificate (a small
  * root -> "official gazette publisher" leaf hierarchy, via `DemoPki`),
  * whose own chain of trust `ChainValidationJudgment` verifies -- not an
  * anonymous throwaway keypair. This is Law/Core's dependency on PKI/Core
  * made concrete: a reconstructed historical statute's signature is backed
  * by an identity PKI/Core can itself independently validate, exactly the
  * way SDS's confidential-composition sealing relies on PKI/Core
  * certificates for its recipients.
  */
object LawTutorial:
  def run(): LawTutorialReport =
    val repo = new LocalRepo[Statute, LawChangeSet]()
    repo.branches.create(BranchName("main"))

    def mkPatch(change: LawChangeSet, at: Instant, author: String, message: String): Patch[LawChangeSet] =
      Patch(PatchId(Hasher.sha256(s"$change|$at".getBytes("UTF-8"))), change, Set.empty,
        Provenance(TrustLevel.HumanReviewed, author), at, message)

    val enactPatch = mkPatch(ModelChemicalSafetyAct.enactment, ModelChemicalSafetyAct.enactedAt,
      "2010 Legislature", "Model Chemical Safety Act, as enacted")
    val amend2015Patch = mkPatch(ModelChemicalSafetyAct.amendment2015, ModelChemicalSafetyAct.amendment2015At,
      "2015 Legislature", "Model Chemical Safety Act Amendment Act 2015")
    val amend2020Patch = mkPatch(ModelChemicalSafetyAct.amendment2020, ModelChemicalSafetyAct.amendment2020At,
      "2020 Legislature", "Model Chemical Safety Act Amendment Act 2020")

    List(enactPatch, amend2015Patch, amend2020Patch).foreach(repo.record)
    repo.branches.update(repo.branches.get(BranchName("main")).get.copy(
      head = List(enactPatch.id, amend2015Patch.id, amend2020Patch.id)
    ))

    val asEnacted = repo.reconstructAsOf(BranchName("main"), ModelChemicalSafetyAct.base, ModelChemicalSafetyAct.enactedAt).toOption.get
    val asOf2018 = repo.reconstructAsOf(BranchName("main"), ModelChemicalSafetyAct.base,
      Instant.parse("2018-01-01T00:00:00Z")).toOption.get
    val asOf2021 = repo.reconstructAsOf(BranchName("main"), ModelChemicalSafetyAct.base,
      Instant.parse("2021-01-01T00:00:00Z")).toOption.get

    val citationFindingsBeforeRepeal = CitationJudgment.check(asOf2018).map(_.message)
    val citationFindingsAfterRepeal = CitationJudgment.check(asOf2021).map(_.message)

    // A real PKI identity for the publishing authority (root -> one leaf),
    // not an anonymous throwaway keypair -- see the class doc comment.
    val now = Instant.now()
    val root = DemoPki.issueRoot(now)
    val publisher = DemoPki.issueLeaf(now, "leaf-legislature-01", "official-gazette-publisher", root)
    val publisherRegistry = List(root, publisher).map(_.certificate)
      .foldLeft(Registry())((reg, cert) => PkiInterpreter.applyOne(reg, IssueCertificate(cert)).toOption.get)
    val publisherChainValid = ChainValidationJudgment.validateChain(publisherRegistry, publisher.certificate.serialNumber, now).isEmpty

    val ledger = new Ledger
    val reconstructedHash = Hasher.hashOf(asOf2021)
    val chainRef = Publication.publish(
      ledger,
      artifactHash = reconstructedHash,
      languagePackHash = Hasher.sha256("law-language-pack-v1".getBytes("UTF-8")),
      changeHash = Hasher.sha256(amend2020Patch.id.hash.getBytes("UTF-8")),
      branchHead = "main",
      privateKey = publisher.privateKey,
      policyCertificate = publisher.certificate.serialNumber
    )

    LawTutorialReport(
      asEnactedSection5 = asEnacted.sections("5").text,
      asAmended2015Section7 = asOf2018.sections("7").text,
      asAmended2020Section5 = asOf2021.sections("5").text,
      citationFindingsBeforeRepeal = citationFindingsBeforeRepeal,
      citationFindingsAfterRepeal = citationFindingsAfterRepeal,
      reconstructedHashAsOf2020 = reconstructedHash,
      publisherCertificateSerial = publisher.certificate.serialNumber,
      publisherChainValid = publisherChainValid,
      chainRef = chainRef,
      ledgerValid = ledger.isValid
    )

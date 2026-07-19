package granite.examples.pki.tutorial

import granite.examples.pki.languages.*
import granite.examples.pki.languages.given
import granite.examples.pki.authorities.DemoPki
import granite.kernel.canonical.Hasher
import granite.sharing.ledger.Ledger
import granite.sharing.publication.Publication
import granite.sharing.chainrefs.ChainRef
import granite.sharing.signatures.Signatures
import java.time.Instant

final case class PkiTutorialReport(
  registryHash: String,
  issuedSerials: List[String],
  validationBeforeRevoke: List[String],
  validationAfterRevoke: List[String],
  validationAfterTamper: List[String],
  trustAnchorChainRef: ChainRef,
  ledgerValid: Boolean
)

/** Drives a PKI story end-to-end against the real chain-validation judgment
  * and the real sharing ledger: issue a root/intermediate/leaf hierarchy,
  * validate the chain, revoke a leaf and see validation catch it, tamper
  * with a signature and see validation catch that too, then publish the
  * root's public key as a trust anchor announcement on the sharing ledger --
  * exactly the way SDS publishes a certified Acetone revision.
  */
object PkiTutorial:
  def run(): PkiTutorialReport =
    val now = Instant.now()
    val h = DemoPki.demoHierarchy(now)
    val root = h.root
    val intermediate = h.intermediate
    val server = h.server

    val registry = List(h.root, h.intermediate, h.server, h.regulatorPortal, h.regulatorEncryption)
      .map(_.certificate)
      .foldLeft(Registry())((reg, cert) => PkiInterpreter.applyOne(reg, IssueCertificate(cert)).toOption.get)

    val validationBeforeRevoke = ChainValidationJudgment.check(registry, now).map(_.message)

    val revokedRegistry = PkiInterpreter.applyOne(
      registry, RevokeCertificate(server.certificate.serialNumber, "key compromise", now)
    ).toOption.get
    val validationAfterRevoke = ChainValidationJudgment.validateChain(revokedRegistry, server.certificate.serialNumber, now).map(_.message)

    // Tamper with the intermediate's signature and confirm the leaf it issued no longer validates.
    val tamperedIntermediate = intermediate.certificate.copy(signature = Signatures.sign(root.privateKey, "not the real payload".getBytes("UTF-8")).base64)
    val tamperedRegistry = registry.copy(certificates = registry.certificates + (tamperedIntermediate.serialNumber -> tamperedIntermediate))
    val validationAfterTamper = ChainValidationJudgment.validateChain(tamperedRegistry, server.certificate.serialNumber, now).map(_.message)

    val ledger = new Ledger
    val chainRef = Publication.publish(
      ledger,
      artifactHash = Hasher.sha256(root.certificate.publicKeyBase64.getBytes("UTF-8")),
      languagePackHash = Hasher.sha256("pki-language-pack-v1".getBytes("UTF-8")),
      changeHash = Hasher.sha256(root.certificate.serialNumber.getBytes("UTF-8")),
      branchHead = "trust-anchor:root-01",
      privateKey = root.privateKey,
      policyCertificate = "self-signed-root-announcement"
    )

    PkiTutorialReport(
      registryHash = Hasher.hashOf(registry),
      issuedSerials = registry.certificates.keys.toList.sorted,
      validationBeforeRevoke = validationBeforeRevoke,
      validationAfterRevoke = validationAfterRevoke,
      validationAfterTamper = validationAfterTamper,
      trustAnchorChainRef = chainRef,
      ledgerValid = ledger.isValid
    )

package granite.examples.pki.authorities

import granite.examples.pki.languages.*
import granite.sharing.signatures.Signatures
import granite.sharing.encryption.Encryption
import java.security.PrivateKey
import java.time.Instant
import java.time.temporal.ChronoUnit

/** A demo three-tier CA hierarchy (root -> intermediate -> leaves), signed
  * with real Ed25519 keys via sharing/signatures -- the same signing code
  * the sharing ledger uses for publication signatures. One leaf is an
  * encryption-purpose certificate (X25519, KeyEncipherment) issued via
  * sharing/encryption, for SDS's confidential-composition sealing.
  */
object DemoPki:
  private def sign(privateKey: PrivateKey, unsigned: Certificate): Certificate =
    val sig = Signatures.sign(privateKey, Certificate.tbsBytes(unsigned))
    unsigned.copy(signature = sig.base64)

  final case class Issued(certificate: Certificate, privateKey: PrivateKey)

  def issueRoot(now: Instant): Issued =
    val keyPair = Signatures.generateKeyPair()
    val unsigned = Certificate(
      serialNumber = "root-01",
      subject = Subject("GRANITE Demo Root CA", "GRANITE"),
      publicKeyBase64 = Certificate.encodePublicKey(keyPair.getPublic),
      keyAlgorithm = "Ed25519",
      issuerSerial = None,
      notBefore = now.minus(1, ChronoUnit.DAYS),
      notAfter = now.plus(3650, ChronoUnit.DAYS),
      keyUsage = Set(KeyUsage.CertSign, KeyUsage.CrlSign),
      signature = ""
    )
    Issued(sign(keyPair.getPrivate, unsigned), keyPair.getPrivate)

  def issueIntermediate(now: Instant, root: Issued): Issued =
    val keyPair = Signatures.generateKeyPair()
    val unsigned = Certificate(
      serialNumber = "intermediate-01",
      subject = Subject("GRANITE Demo Intermediate CA", "GRANITE"),
      publicKeyBase64 = Certificate.encodePublicKey(keyPair.getPublic),
      keyAlgorithm = "Ed25519",
      issuerSerial = Some(root.certificate.serialNumber),
      notBefore = now.minus(1, ChronoUnit.DAYS),
      notAfter = now.plus(1825, ChronoUnit.DAYS),
      keyUsage = Set(KeyUsage.CertSign),
      signature = ""
    )
    Issued(sign(root.privateKey, unsigned), keyPair.getPrivate)

  def issueLeaf(now: Instant, serial: String, commonName: String, issuer: Issued): Issued =
    val keyPair = Signatures.generateKeyPair()
    val unsigned = Certificate(
      serialNumber = serial,
      subject = Subject(commonName, "GRANITE"),
      publicKeyBase64 = Certificate.encodePublicKey(keyPair.getPublic),
      keyAlgorithm = "Ed25519",
      issuerSerial = Some(issuer.certificate.serialNumber),
      notBefore = now.minus(1, ChronoUnit.DAYS),
      notAfter = now.plus(365, ChronoUnit.DAYS),
      keyUsage = Set(KeyUsage.DigitalSignature, KeyUsage.KeyEncipherment),
      signature = ""
    )
    Issued(sign(issuer.privateKey, unsigned), keyPair.getPrivate)

  /** An encryption-purpose leaf: the subject's own key is X25519 (not
    * Ed25519), generated via sharing/encryption, since it will be used for
    * ECDH key agreement, not signing. The issuer still signs it with their
    * own Ed25519 signing key -- issuer and subject key algorithms are
    * independent.
    */
  def issueEncryptionCert(now: Instant, serial: String, commonName: String, issuer: Issued): Issued =
    val keyPair = Encryption.generateKeyPair()
    val unsigned = Certificate(
      serialNumber = serial,
      subject = Subject(commonName, "GRANITE"),
      publicKeyBase64 = Encryption.encodePublicKey(keyPair.getPublic),
      keyAlgorithm = "X25519",
      issuerSerial = Some(issuer.certificate.serialNumber),
      notBefore = now.minus(1, ChronoUnit.DAYS),
      notAfter = now.plus(365, ChronoUnit.DAYS),
      keyUsage = Set(KeyUsage.KeyEncipherment),
      signature = ""
    )
    Issued(sign(issuer.privateKey, unsigned), keyPair.getPrivate)

  final case class Hierarchy(
    root: Issued,
    intermediate: Issued,
    server: Issued,
    regulatorPortal: Issued,
    regulatorEncryption: Issued
  )

  /** Root -> Intermediate -> three leaves: a server signing cert, a
    * regulator portal signing cert, and the regulator's encryption cert
    * (X25519) used to receive sealed confidential SDS composition data.
    */
  def demoHierarchy(now: Instant = Instant.now()): Hierarchy =
    val root = issueRoot(now)
    val intermediate = issueIntermediate(now, root)
    val server = issueLeaf(now, "leaf-server-01", "sds-studio-server", intermediate)
    val regulatorPortal = issueLeaf(now, "leaf-regulator-01", "regulator-portal", intermediate)
    val regulatorEncryption = issueEncryptionCert(now, "leaf-regulator-enc-01", "regulator-portal-encryption", intermediate)
    Hierarchy(root, intermediate, server, regulatorPortal, regulatorEncryption)

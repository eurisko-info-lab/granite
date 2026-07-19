package granite.examples.pki.languages

import java.security.{KeyFactory, PublicKey}
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64
import java.nio.charset.StandardCharsets

/** PKI/Core object language: a second flagship GRANITE language pack,
  * sibling to SDS, built on the exact same kernel/repo/sharing layers.
  */

enum KeyUsage:
  case DigitalSignature, KeyEncipherment, CertSign, CrlSign

final case class Subject(commonName: String, organization: String)

/** A certificate: subject + public key (tagged with the algorithm it was
  * generated for -- "Ed25519" for signing keys, "X25519" for encryption
  * keys, since they are different algorithms even though both are
  * Curve25519-based), issuer reference (None = a self-signed trust
  * anchor), validity window, allowed key usages, and the issuer's
  * signature over every other field (`Certificate.tbsBytes`).
  */
final case class Certificate(
  serialNumber: String,
  subject: Subject,
  publicKeyBase64: String,
  keyAlgorithm: String = "Ed25519",
  issuerSerial: Option[String],
  notBefore: Instant,
  notAfter: Instant,
  keyUsage: Set[KeyUsage],
  signature: String
)

object Certificate:
  /** The "to be signed" bytes: every field except the signature itself. */
  def tbsBytes(c: Certificate): Array[Byte] =
    s"${c.serialNumber}|${c.subject}|${c.publicKeyBase64}|${c.keyAlgorithm}|${c.issuerSerial}|${c.notBefore}|${c.notAfter}|${c.keyUsage.toList.map(_.toString).sorted}"
      .getBytes(StandardCharsets.UTF_8)

  /** Decodes this certificate's own subject public key, using its own
    * declared algorithm -- correct for both signing certs (Ed25519) and
    * encryption certs (X25519).
    */
  def decodePublicKey(c: Certificate): PublicKey = decodePublicKey(c.publicKeyBase64, c.keyAlgorithm)

  def decodePublicKey(base64: String, algorithm: String): PublicKey =
    KeyFactory.getInstance(algorithm).generatePublic(new X509EncodedKeySpec(Base64.getDecoder.decode(base64)))

  def encodePublicKey(pub: PublicKey): String =
    Base64.getEncoder.encodeToString(pub.getEncoded)

final case class RevocationEntry(serialNumber: String, revokedAt: Instant, reason: String)

/** The PKI's aggregate artifact: every certificate ever issued, and every
  * revocation ever recorded, keyed by serial number.
  */
final case class Registry(
  certificates: Map[String, Certificate] = Map.empty,
  revocations: Map[String, RevocationEntry] = Map.empty
)

enum PkiError:
  case DuplicateSerial(serial: String)
  case NoSuchCertificate(serial: String)

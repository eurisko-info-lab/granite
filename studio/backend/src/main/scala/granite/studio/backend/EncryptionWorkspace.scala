package granite.studio.backend

import granite.examples.sds.languages.Composition
import granite.examples.sds.composition.{CompositionSealing, DisclosureEntry, RecoveredIngredient, SealedComposition}
import granite.examples.pki.languages.Certificate
import granite.sharing.encryption.Encryption

/** Demonstrates the real encryption wiring end-to-end, entirely server-side:
  * the confidential ingredient in "secret-blend-degreaser" is sealed once,
  * at startup, for the PKI regulator's real X25519 encryption certificate
  * (PkiWorkspace.hierarchy.regulatorEncryption). No private key material is
  * ever part of an HTTP request or response -- `attemptDecrypt` is only ever
  * called with a caller's *authenticated* role (see auth/AuthApi), which
  * picks whether the server tries its own real regulator key or an
  * unrelated one, and observes whether decryption succeeds.
  */
object EncryptionWorkspace:
  private val regulatorEncryption = PkiWorkspace.hierarchy.regulatorEncryption
  private val regulatorPublicKey = Certificate.decodePublicKey(regulatorEncryption.certificate)
  private val regulatorKeyId = regulatorEncryption.certificate.serialNumber

  // An unrelated keypair that was never a sealing recipient, simulating an
  // eavesdropper (or any non-regulator caller) who holds no authorized key.
  private val unauthorizedPrivateKey = Encryption.generateKeyPair().getPrivate

  private val composition: Composition =
    SdsWorkspace.items("secret-blend-degreaser").composition
      .getOrElse(sys.error("secret-blend-degreaser has no composition"))

  val sealedComposition: SealedComposition =
    CompositionSealing.seal(composition, List(regulatorKeyId -> regulatorPublicKey))

  /** `role` is the caller's *authenticated* role ("regulator" is the real,
    * authorized recipient; anything else -- "guest", "anonymous" -- is
    * treated as unauthorized) -- never a client-chosen value, never a key.
    */
  def attemptDecrypt(role: String): List[Either[(Double, Double), RecoveredIngredient]] =
    sealedComposition.entries.map {
      case DisclosureEntry.Open(name, pct) => Right(RecoveredIngredient(name, pct))
      case DisclosureEntry.Sealed(sealedIngredient) =>
        val privateKey = if role == "regulator" then regulatorEncryption.privateKey else unauthorizedPrivateKey
        CompositionSealing.unseal(sealedIngredient, regulatorKeyId, privateKey) match
          case Some(recovered) => Right(recovered)
          case None            => Left(sealedIngredient.rangeBand)
    }

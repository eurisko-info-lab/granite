package granite.examples.sds.composition

import granite.examples.sds.languages.*
import granite.sharing.encryption.Encryption
import java.security.{PrivateKey, PublicKey}

/** Real, cryptographic confidentiality for SDS composition disclosure --
  * this is the "encryption wiring" that replaces the unauthenticated
  * `Audience` flag (kernel/languages.Audience) with actual public-key
  * envelope encryption (sharing/encryption): a confidential ingredient's
  * true name and exact percentage are only recoverable by someone holding
  * the matching private key, typically issued as a PKI encryption
  * certificate (examples/pki, KeyUsage.KeyEncipherment). The coarse GHS
  * range band stays in the clear for every audience, since regulators
  * require even trade-secret ingredients to disclose *some* concentration
  * range (PROMPT.md's "keeping the composition secret" scenario).
  */

final case class SealedIngredient(rangeBand: (Double, Double), envelope: Encryption.SealedEnvelope)

enum DisclosureEntry:
  case Open(name: String, exactPercent: Double)
  case Sealed(sealedIngredient: SealedIngredient)

final case class SealedComposition(entries: List[DisclosureEntry])

final case class RecoveredIngredient(name: String, exactPercent: Double)

object CompositionSealing:
  /** Seals every confidential ingredient's true name+percentage for the
    * given recipients; non-confidential ingredients need no protection and
    * stay in the clear.
    */
  def seal(composition: Composition, recipients: List[(String, PublicKey)]): SealedComposition =
    SealedComposition(composition.ingredients.map { ing =>
      if !ing.share.confidential then
        DisclosureEntry.Open(ing.substance.name, ing.share.exactPercent)
      else
        val payload = s"${ing.substance.name}|${ing.share.exactPercent}".getBytes("UTF-8")
        val envelope = Encryption.seal(payload, recipients)
        DisclosureEntry.Sealed(SealedIngredient(ComponentShare.bandFor(ing.share.exactPercent), envelope))
    })

  /** Attempts to recover a sealed ingredient's true name and percentage as
    * `recipientKeyId` using `recipientPrivateKey`. None if this recipient
    * was never sealed for, or the supplied key does not match -- fails
    * closed exactly like Encryption.open, with no way to distinguish the
    * two cases from the outside.
    */
  def unseal(sealedIngredient: SealedIngredient, recipientKeyId: String, recipientPrivateKey: PrivateKey): Option[RecoveredIngredient] =
    Encryption.open(sealedIngredient.envelope, recipientKeyId, recipientPrivateKey).flatMap { bytes =>
      new String(bytes, "UTF-8").split('|') match
        case Array(name, pctStr) => pctStr.toDoubleOption.map(pct => RecoveredIngredient(name, pct))
        case _ => None
    }

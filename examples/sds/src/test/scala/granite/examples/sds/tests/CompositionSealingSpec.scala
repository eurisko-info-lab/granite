package granite.examples.sds.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.examples.sds.languages.*
import granite.examples.sds.products.SecretBlendDegreaser
import granite.examples.sds.composition.{CompositionSealing, DisclosureEntry}
import granite.examples.pki.authorities.DemoPki
import granite.examples.pki.languages.Certificate
import granite.sharing.encryption.Encryption

import java.time.Instant

/** The encryption wiring: SDS's confidential composition sealed for a real
  * PKI-issued encryption certificate, so "confidential" is enforced by
  * actual cryptography instead of an unauthenticated Audience flag.
  */
class CompositionSealingSpec extends AnyFunSpec with Matchers:

  private val now = Instant.now()
  private val hierarchy = DemoPki.demoHierarchy(now)
  private val regulatorCert = hierarchy.regulatorEncryption.certificate
  private val regulatorPrivateKey = hierarchy.regulatorEncryption.privateKey
  private val regulatorPublicKey = Certificate.decodePublicKey(regulatorCert) // X25519, decoded via the cert's own keyAlgorithm

  describe("CompositionSealing") {
    it("keeps non-confidential ingredients in the clear") {
      val sealedComposition = CompositionSealing.seal(SecretBlendDegreaser.composition, List(regulatorCert.serialNumber -> regulatorPublicKey))
      sealedComposition.entries.collect { case DisclosureEntry.Open(name, pct) => name -> pct } should contain allOf (
        ("Acetone" -> 92.0), ("Ethanol" -> 5.0)
      )
    }

    it("seals the confidential ingredient so its plaintext is not present in the sealed structure") {
      val sealedComposition = CompositionSealing.seal(SecretBlendDegreaser.composition, List(regulatorCert.serialNumber -> regulatorPublicKey))
      val sealedEntries = sealedComposition.entries.collect { case DisclosureEntry.Sealed(s) => s }
      sealedEntries should have size 1
      sealedEntries.head.rangeBand shouldBe (1.0, 3.0)
      // the ciphertext bytes must not contain the plaintext name or percentage
      sealedEntries.head.envelope.ciphertextBase64 should not include "CI-7"
    }

    it("recovers the confidential ingredient's true name and percentage for the authorized regulator") {
      val sealedComposition = CompositionSealing.seal(SecretBlendDegreaser.composition, List(regulatorCert.serialNumber -> regulatorPublicKey))
      val sealedIngredient = sealedComposition.entries.collect { case DisclosureEntry.Sealed(s) => s }.head

      val recovered = CompositionSealing.unseal(sealedIngredient, regulatorCert.serialNumber, regulatorPrivateKey)
      recovered shouldBe defined
      recovered.get.name shouldBe "CI-7 Corrosion Inhibitor (confidential)"
      recovered.get.exactPercent shouldBe 3.0
    }

    it("fails closed for a certificate that was never a sealing recipient") {
      val sealedComposition = CompositionSealing.seal(SecretBlendDegreaser.composition, List(regulatorCert.serialNumber -> regulatorPublicKey))
      val sealedIngredient = sealedComposition.entries.collect { case DisclosureEntry.Sealed(s) => s }.head

      val outsider = Encryption.generateKeyPair()
      CompositionSealing.unseal(sealedIngredient, "some-other-recipient", outsider.getPrivate) shouldBe None
    }

    it("fails closed when a different real PKI certificate's private key is used") {
      val sealedComposition = CompositionSealing.seal(SecretBlendDegreaser.composition, List(regulatorCert.serialNumber -> regulatorPublicKey))
      val sealedIngredient = sealedComposition.entries.collect { case DisclosureEntry.Sealed(s) => s }.head

      // a second, unrelated encryption certificate/key -- e.g. a different department's -- must not be able to decrypt
      val otherHierarchy = DemoPki.demoHierarchy(now)
      val otherKey = otherHierarchy.regulatorEncryption.privateKey
      CompositionSealing.unseal(sealedIngredient, regulatorCert.serialNumber, otherKey) shouldBe None
    }

    it("supports multiple recipients, each independently able to decrypt") {
      // a distinct recipient id: DemoPki always mints the same fixed serial
      // for a fresh hierarchy's regulatorEncryption cert, so reusing it here
      // would collide with `regulatorCert`'s own id -- two real, unrelated
      // deployments would of course mint distinct serials for distinct keys.
      val second = DemoPki.demoHierarchy(now).regulatorEncryption
      val secondPublicKey = Certificate.decodePublicKey(second.certificate)
      val sealedComposition = CompositionSealing.seal(
        SecretBlendDegreaser.composition,
        List(regulatorCert.serialNumber -> regulatorPublicKey, "second-recipient" -> secondPublicKey)
      )
      val sealedIngredient = sealedComposition.entries.collect { case DisclosureEntry.Sealed(s) => s }.head

      CompositionSealing.unseal(sealedIngredient, regulatorCert.serialNumber, regulatorPrivateKey).map(_.exactPercent) shouldBe Some(3.0)
      CompositionSealing.unseal(sealedIngredient, "second-recipient", second.privateKey).map(_.exactPercent) shouldBe Some(3.0)
    }
  }

package granite.sharing.encryption

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import java.util.Base64

class EncryptionSpec extends AnyFunSpec with Matchers:

  describe("Encryption (X25519 + HKDF + AES-GCM envelope)") {
    it("round-trips plaintext for an intended recipient") {
      val recipient = Encryption.generateKeyPair()
      val plaintext = "CI-7 Corrosion Inhibitor: 3.00%".getBytes("UTF-8")
      val envelope = Encryption.seal(plaintext, List("regulator" -> recipient.getPublic))

      val recovered = Encryption.open(envelope, "regulator", recipient.getPrivate)
      recovered shouldBe defined
      new String(recovered.get, "UTF-8") shouldBe "CI-7 Corrosion Inhibitor: 3.00%"
    }

    it("seals for multiple recipients independently") {
      val alice = Encryption.generateKeyPair()
      val bob = Encryption.generateKeyPair()
      val plaintext = "secret formula".getBytes("UTF-8")
      val envelope = Encryption.seal(plaintext, List("alice" -> alice.getPublic, "bob" -> bob.getPublic))

      Encryption.open(envelope, "alice", alice.getPrivate).map(new String(_, "UTF-8")) shouldBe Some("secret formula")
      Encryption.open(envelope, "bob", bob.getPrivate).map(new String(_, "UTF-8")) shouldBe Some("secret formula")
    }

    it("fails closed for a recipient id that was never sealed for") {
      val recipient = Encryption.generateKeyPair()
      val outsider = Encryption.generateKeyPair()
      val envelope = Encryption.seal("secret".getBytes("UTF-8"), List("regulator" -> recipient.getPublic))

      Encryption.open(envelope, "outsider", outsider.getPrivate) shouldBe None
    }

    it("fails closed when the wrong private key is used for a known recipient id") {
      val recipient = Encryption.generateKeyPair()
      val attacker = Encryption.generateKeyPair()
      val envelope = Encryption.seal("secret".getBytes("UTF-8"), List("regulator" -> recipient.getPublic))

      // an attacker who knows the recipient id but not the private key cannot decrypt
      Encryption.open(envelope, "regulator", attacker.getPrivate) shouldBe None
    }

    it("fails closed when the ciphertext has been tampered with") {
      val recipient = Encryption.generateKeyPair()
      val envelope = Encryption.seal("secret".getBytes("UTF-8"), List("regulator" -> recipient.getPublic))
      val tamperedBytes = Base64.getDecoder.decode(envelope.ciphertextBase64)
      tamperedBytes(0) = (tamperedBytes(0) ^ 0xFF).toByte
      val tampered = envelope.copy(ciphertextBase64 = Base64.getEncoder.encodeToString(tamperedBytes))

      Encryption.open(tampered, "regulator", recipient.getPrivate) shouldBe None
    }

    it("round-trips the public/private key encode/decode helpers") {
      val kp = Encryption.generateKeyPair()
      Encryption.decodePublicKey(Encryption.encodePublicKey(kp.getPublic)) shouldBe kp.getPublic
      Encryption.decodePrivateKey(Encryption.encodePrivateKey(kp.getPrivate)) shouldBe kp.getPrivate
    }
  }

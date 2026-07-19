package granite.sharing.signatures

import java.security.{KeyPair, KeyPairGenerator, PrivateKey, PublicKey, Signature as JSignature}
import java.util.Base64

/** Real Ed25519 signing via the JDK's built-in provider (Java 15+) -- not a
  * stub. Backs the "signed release references" / "approval signatures" in
  * PROMPT.md SS7-SS8.
  */
final case class SignatureBytes(base64: String)

object Signatures:
  def generateKeyPair(): KeyPair =
    KeyPairGenerator.getInstance("Ed25519").generateKeyPair()

  def sign(privateKey: PrivateKey, payload: Array[Byte]): SignatureBytes =
    val s = JSignature.getInstance("Ed25519")
    s.initSign(privateKey)
    s.update(payload)
    SignatureBytes(Base64.getEncoder.encodeToString(s.sign()))

  def verify(publicKey: PublicKey, payload: Array[Byte], sig: SignatureBytes): Boolean =
    val s = JSignature.getInstance("Ed25519")
    s.initVerify(publicKey)
    s.update(payload)
    s.verify(Base64.getDecoder.decode(sig.base64))

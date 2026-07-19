package granite.sharing.encryption

import java.security.{KeyFactory, KeyPair, KeyPairGenerator, PrivateKey, PublicKey, SecureRandom}
import java.security.spec.{X509EncodedKeySpec, PKCS8EncodedKeySpec}
import javax.crypto.{Cipher, KeyAgreement, Mac}
import javax.crypto.spec.{GCMParameterSpec, SecretKeySpec}
import java.util.Base64

/** Real public-key envelope (hybrid) encryption: X25519 ECDH for key
  * agreement, HKDF-SHA256 to derive a per-recipient wrapping key, and
  * AES-256-GCM for both the wrapped content key and the payload itself.
  * This is the same shape as age/PGP's multi-recipient sealing, and is what
  * turns SDS's "confidential ingredient" from an unauthenticated audience
  * flag into something only a holder of the matching private key can
  * actually recover (see examples/sds/composition.CompositionSealing).
  *
  * X25519 (key exchange) is a different algorithm from Ed25519 (signing,
  * used by sharing/signatures) even though both are Curve25519-based --
  * a certificate's subject key must be generated for the purpose it will
  * be used for (see PKI's KeyUsage.KeyEncipherment vs CertSign/DigitalSignature).
  */
object Encryption:
  private val AesKeyBytes = 32 // AES-256
  private val GcmNonceBytes = 12
  private val GcmTagBits = 128
  private val random = new SecureRandom()

  def generateKeyPair(): KeyPair = KeyPairGenerator.getInstance("X25519").generateKeyPair()

  def encodePublicKey(pub: PublicKey): String = Base64.getEncoder.encodeToString(pub.getEncoded)
  def decodePublicKey(base64: String): PublicKey =
    KeyFactory.getInstance("X25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder.decode(base64)))

  def encodePrivateKey(priv: PrivateKey): String = Base64.getEncoder.encodeToString(priv.getEncoded)
  def decodePrivateKey(base64: String): PrivateKey =
    KeyFactory.getInstance("X25519").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder.decode(base64)))

  final case class WrappedKey(recipientKeyId: String, wrapNonceBase64: String, wrappedKeyBase64: String)

  final case class SealedEnvelope(
    ephemeralPublicKeyBase64: String,
    nonceBase64: String,
    ciphertextBase64: String,
    wrappedKeys: List[WrappedKey]
  ):
    def recipientIds: Set[String] = wrappedKeys.map(_.recipientKeyId).toSet

  /** Seals `plaintext` so that only holders of the private key matching one
    * of `recipients` can recover it. One random content key encrypts the
    * payload once; that content key is then wrapped separately per
    * recipient via ECDH(ephemeral, recipientPublicKey) -> HKDF -> AES-GCM.
    */
  def seal(plaintext: Array[Byte], recipients: List[(String, PublicKey)]): SealedEnvelope =
    val contentKey = randomBytes(AesKeyBytes)
    val nonce = randomBytes(GcmNonceBytes)
    val ciphertext = aesGcmEncrypt(contentKey, nonce, plaintext)

    val ephemeralKeyPair = generateKeyPair()

    val wrappedKeys = recipients.map { (recipientKeyId, recipientPublicKey) =>
      val sharedSecret = ecdh(ephemeralKeyPair.getPrivate, recipientPublicKey)
      val wrapKey = hkdf(sharedSecret, info = s"granite-envelope:$recipientKeyId")
      val wrapNonce = randomBytes(GcmNonceBytes)
      val wrappedKeyBytes = aesGcmEncrypt(wrapKey, wrapNonce, contentKey)
      WrappedKey(recipientKeyId, Base64.getEncoder.encodeToString(wrapNonce), Base64.getEncoder.encodeToString(wrappedKeyBytes))
    }

    SealedEnvelope(
      encodePublicKey(ephemeralKeyPair.getPublic),
      Base64.getEncoder.encodeToString(nonce),
      Base64.getEncoder.encodeToString(ciphertext),
      wrappedKeys
    )

  /** Attempts to recover the plaintext as `recipientKeyId` using
    * `recipientPrivateKey`. Returns None if this recipient wasn't sealed
    * for, or if the supplied private key does not match -- there is no
    * other way to distinguish "wrong audience" from "wrong key": both fail
    * closed, exactly the property an unauthenticated audience flag lacked.
    */
  def open(envelope: SealedEnvelope, recipientKeyId: String, recipientPrivateKey: PrivateKey): Option[Array[Byte]] =
    envelope.wrappedKeys.find(_.recipientKeyId == recipientKeyId).flatMap { wk =>
      try
        val ephemeralPublicKey = decodePublicKey(envelope.ephemeralPublicKeyBase64)
        val sharedSecret = ecdh(recipientPrivateKey, ephemeralPublicKey)
        val wrapKey = hkdf(sharedSecret, info = s"granite-envelope:$recipientKeyId")
        val wrapNonce = Base64.getDecoder.decode(wk.wrapNonceBase64)
        val wrappedKeyBytes = Base64.getDecoder.decode(wk.wrappedKeyBase64)
        val contentKey = aesGcmDecrypt(wrapKey, wrapNonce, wrappedKeyBytes)
        val nonce = Base64.getDecoder.decode(envelope.nonceBase64)
        val ciphertext = Base64.getDecoder.decode(envelope.ciphertextBase64)
        Some(aesGcmDecrypt(contentKey, nonce, ciphertext))
      catch case _: Exception => None
    }

  private def ecdh(privateKey: PrivateKey, publicKey: PublicKey): Array[Byte] =
    val ka = KeyAgreement.getInstance("X25519")
    ka.init(privateKey)
    ka.doPhase(publicKey, true)
    ka.generateSecret()

  /** HKDF-SHA256 (RFC 5869), extract-then-expand, with an empty salt. */
  private def hkdf(ikm: Array[Byte], info: String, length: Int = AesKeyBytes): Array[Byte] =
    val prk = hmacSha256(new Array[Byte](32), ikm)
    val infoBytes = info.getBytes("UTF-8")
    var t = Array.emptyByteArray
    var okm = Array.emptyByteArray
    var counter = 1
    while okm.length < length do
      t = hmacSha256(prk, t ++ infoBytes ++ Array(counter.toByte))
      okm = okm ++ t
      counter += 1
    okm.take(length)

  private def hmacSha256(key: Array[Byte], data: Array[Byte]): Array[Byte] =
    val mac = Mac.getInstance("HmacSHA256")
    mac.init(new SecretKeySpec(key, "HmacSHA256"))
    mac.doFinal(data)

  private def aesGcmEncrypt(key: Array[Byte], nonce: Array[Byte], plaintext: Array[Byte]): Array[Byte] =
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(GcmTagBits, nonce))
    cipher.doFinal(plaintext)

  private def aesGcmDecrypt(key: Array[Byte], nonce: Array[Byte], ciphertext: Array[Byte]): Array[Byte] =
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(GcmTagBits, nonce))
    cipher.doFinal(ciphertext)

  private def randomBytes(n: Int): Array[Byte] =
    val bytes = new Array[Byte](n)
    random.nextBytes(bytes)
    bytes

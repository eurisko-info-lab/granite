package granite.studio.backend.auth

import java.security.{MessageDigest, SecureRandom}
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import java.util.Base64

/** Real password hashing -- PBKDF2-HMAC-SHA256 via the JDK's own
  * javax.crypto, salted per-password, verified in constant time. No
  * plaintext password is ever stored or logged.
  */
object Passwords:
  // OWASP's 2023 floor for PBKDF2-HMAC-SHA256.
  private val iterations = 210000
  private val keyLengthBits = 256
  private val saltBytes = 16
  private val random = new SecureRandom()

  final case class Hashed(saltBase64: String, hashBase64: String)

  def hash(password: String): Hashed =
    val salt = new Array[Byte](saltBytes)
    random.nextBytes(salt)
    Hashed(Base64.getEncoder.encodeToString(salt), pbkdf2(password, salt))

  def verify(password: String, hashed: Hashed): Boolean =
    val salt = Base64.getDecoder.decode(hashed.saltBase64)
    constantTimeEquals(pbkdf2(password, salt), hashed.hashBase64)

  private def pbkdf2(password: String, salt: Array[Byte]): String =
    val spec = new PBEKeySpec(password.toCharArray, salt, iterations, keyLengthBits)
    val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    Base64.getEncoder.encodeToString(factory.generateSecret(spec).getEncoded)

  private def constantTimeEquals(a: String, b: String): Boolean =
    MessageDigest.isEqual(a.getBytes("UTF-8"), b.getBytes("UTF-8"))

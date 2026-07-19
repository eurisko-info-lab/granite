package granite.studio.backend.auth

import java.nio.ByteBuffer
import java.security.SecureRandom
import java.time.Instant
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import scala.collection.mutable.ArrayBuffer

/** TOTP (RFC 6238) over HMAC-SHA1 (RFC 4226), hand-rolled from JDK
  * primitives -- same convention as `Passwords.scala`'s PBKDF2 and
  * `sharing/signatures/Signatures.scala`'s Ed25519, rather than pulling in
  * a dedicated TOTP library. No QR-image library either: the frontend just
  * displays the raw secret and the `otpauth://` URI text for manual entry
  * into an authenticator app.
  */
object Totp:
  private val random = new SecureRandom()
  private val secretBytes = 20 // 160 bits, RFC 4226's recommended key length

  private object Base32:
    private val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    def encode(data: Array[Byte]): String =
      val sb = new StringBuilder
      var buffer = 0
      var bitsLeft = 0
      for b <- data do
        buffer = (buffer << 8) | (b & 0xff)
        bitsLeft += 8
        while bitsLeft >= 5 do
          val index = (buffer >> (bitsLeft - 5)) & 0x1f
          sb.append(alphabet(index))
          bitsLeft -= 5
      if bitsLeft > 0 then
        val index = (buffer << (5 - bitsLeft)) & 0x1f
        sb.append(alphabet(index))
      sb.toString

    def decode(s: String): Array[Byte] =
      val clean = s.toUpperCase.replace("=", "")
      val out = new ArrayBuffer[Byte]
      var buffer = 0
      var bitsLeft = 0
      for c <- clean do
        val index = alphabet.indexOf(c)
        require(index >= 0, s"invalid base32 character: $c")
        buffer = (buffer << 5) | index
        bitsLeft += 5
        if bitsLeft >= 8 then
          out += ((buffer >> (bitsLeft - 8)) & 0xff).toByte
          bitsLeft -= 8
      out.toArray

  def generateSecret(): String =
    val bytes = new Array[Byte](secretBytes)
    random.nextBytes(bytes)
    Base32.encode(bytes)

  def code(secretBase32: String, time: Instant = Instant.now(), step: Long = 30, digits: Int = 6): String =
    val counter = time.getEpochSecond / step
    val counterBytes = ByteBuffer.allocate(8).putLong(counter).array()
    val mac = Mac.getInstance("HmacSHA1")
    mac.init(new SecretKeySpec(Base32.decode(secretBase32), "HmacSHA1"))
    val hmac = mac.doFinal(counterBytes)
    val offset = hmac(hmac.length - 1) & 0x0f
    val binary =
      ((hmac(offset) & 0x7f) << 24) |
      ((hmac(offset + 1) & 0xff) << 16) |
      ((hmac(offset + 2) & 0xff) << 8) |
      (hmac(offset + 3) & 0xff)
    val otp = binary % math.pow(10, digits).toInt
    otp.toString.reverse.padTo(digits, '0').reverse

  /** Tolerates clock drift of up to `window` steps in either direction. */
  def verify(secretBase32: String, candidate: String, time: Instant = Instant.now(), step: Long = 30, digits: Int = 6, window: Int = 1): Boolean =
    (-window to window).exists(i => code(secretBase32, time.plusSeconds(i * step), step, digits) == candidate)

  def otpauthUri(secretBase32: String, accountName: String, issuer: String = "GRANITE Studio", digits: Int = 6): String =
    val encodedIssuer = java.net.URLEncoder.encode(issuer, "UTF-8")
    val encodedAccount = java.net.URLEncoder.encode(accountName, "UTF-8")
    s"otpauth://totp/$encodedIssuer:$encodedAccount?secret=$secretBase32&issuer=$encodedIssuer&algorithm=SHA1&digits=$digits&period=30"

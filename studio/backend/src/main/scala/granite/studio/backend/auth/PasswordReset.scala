package granite.studio.backend.auth

import java.security.SecureRandom
import java.util.Base64

/** Password-reset token generation. The token is returned directly in the
  * `/api/auth/password/reset/request` API response rather than emailed --
  * this repo has no email infra and no admin console, and `EncryptionPanel`
  * already discloses demo credentials directly in the UI, so dev-friendly
  * transparency (clearly documented as such, here and in the route) is the
  * established convention rather than production secrecy theater. A real
  * deployment would deliver this token out-of-band (email/SMS) instead of
  * echoing it back to the requester.
  */
object PasswordReset:
  private val random = new SecureRandom()
  val ttlSeconds = 900L

  def generateToken(): String =
    val bytes = new Array[Byte](32)
    random.nextBytes(bytes)
    Base64.getUrlEncoder.withoutPadding.encodeToString(bytes)

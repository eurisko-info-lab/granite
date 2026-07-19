package granite.studio.backend.auth

import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import scala.collection.concurrent.TrieMap

final case class PendingMfa(token: String, username: String, expiresAt: Instant)

/** Short-lived holding pen between "password verified" and "MFA code
  * verified" -- structurally the same random-token/TrieMap/expiry shape as
  * `Sessions`, but deliberately a separate store: a pending entry carries no
  * role and authorizes nothing on its own, unlike a real `Session`.
  */
object PendingMfaSessions:
  private val random = new SecureRandom()
  private val store = TrieMap.empty[String, PendingMfa]
  private val ttlSeconds = 300L

  def create(username: String): PendingMfa =
    val bytes = new Array[Byte](32)
    random.nextBytes(bytes)
    val token = Base64.getUrlEncoder.withoutPadding.encodeToString(bytes)
    val pending = PendingMfa(token, username, Instant.now().plusSeconds(ttlSeconds))
    store.update(token, pending)
    pending

  def validate(token: String): Option[PendingMfa] =
    store.get(token).filter(_.expiresAt.isAfter(Instant.now()))

  def invalidate(token: String): Unit =
    val _ = store.remove(token)

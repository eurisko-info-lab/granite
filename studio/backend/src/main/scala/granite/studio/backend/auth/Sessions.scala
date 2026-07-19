package granite.studio.backend.auth

import java.security.SecureRandom
import java.time.Instant
import java.util.Base64
import scala.collection.concurrent.TrieMap

final case class Session(token: String, username: String, role: String, expiresAt: Instant)

/** Server-side session store: random, unguessable tokens (256 bits of
  * SecureRandom) mapped to the authenticated user's role, with expiry and
  * explicit invalidation (logout). The token is opaque to the client -- it
  * carries no role or identity that the client could tamper with, unlike a
  * client-supplied `?as=` parameter.
  */
object Sessions:
  private val random = new SecureRandom()
  private val store = TrieMap.empty[String, Session]
  private val ttlSeconds = 1800L

  def create(user: User): Session = create(user, ttlSeconds)

  /** Testing hook: create a session with an explicit TTL (including a
    * negative one, to exercise expiry) instead of the default 30 minutes.
    */
  def create(user: User, ttlSeconds: Long): Session =
    val bytes = new Array[Byte](32)
    random.nextBytes(bytes)
    val token = Base64.getUrlEncoder.withoutPadding.encodeToString(bytes)
    val session = Session(token, user.username, user.role, Instant.now().plusSeconds(ttlSeconds))
    store.update(token, session)
    session

  def validate(token: String): Option[Session] =
    store.get(token).filter(_.expiresAt.isAfter(Instant.now()))

  def invalidate(token: String): Unit =
    val _ = store.remove(token)

  /** Defense-in-depth for password reset: a stolen session shouldn't
    * survive the account owner resetting their password.
    */
  def invalidateAllFor(username: String): Unit =
    store.filterInPlace((_, s) => s.username != username)

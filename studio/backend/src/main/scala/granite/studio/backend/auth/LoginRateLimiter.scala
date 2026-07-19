package granite.studio.backend.auth

import java.time.{Duration, Instant}
import scala.collection.concurrent.TrieMap

/** Login rate limiting / lockout, tracked along two independent dimensions:
  * per-username (narrows credential stuffing against one account) and
  * per-source-IP (narrows spraying many usernames from one IP, or a single
  * username hammered through rotating IPs). A single compound `(ip,
  * username)` key would defeat the purpose -- neither attack shape repeats
  * the same pair often enough to trip it. The IP dimension uses a higher
  * threshold than the username one, since a shared NAT/office proxy
  * legitimately produces more distinct login attempts than a single user.
  *
  * `ip` is optional throughout (`None` when it can't be determined) and
  * appended last with a default, so existing username-only call sites keep
  * compiling unchanged.
  */
object LoginRateLimiter:
  val maxAttempts = 5
  val lockoutSeconds = 60L

  private val ipMaxAttempts = 20
  private val ipLockoutSeconds = 300L

  private final class Limiter(maxAttempts: Int, lockoutSeconds: Long):
    private final case class State(failures: Int, lockedUntil: Option[Instant])
    private val state = TrieMap.empty[String, State]

    def isLocked(key: String, now: Instant): Boolean =
      state.get(key).flatMap(_.lockedUntil).exists(now.isBefore)

    def recordFailure(key: String, now: Instant): Unit =
      val current = state.getOrElse(key, State(0, None))
      val failures = current.failures + 1
      val lockedUntil = if failures >= maxAttempts then Some(now.plusSeconds(lockoutSeconds)) else current.lockedUntil
      state.update(key, State(failures, lockedUntil))

    def recordSuccess(key: String): Unit =
      val _ = state.remove(key)

    def remainingLockoutSeconds(key: String, now: Instant): Long =
      state.get(key).flatMap(_.lockedUntil) match
        case Some(until) if now.isBefore(until) => Duration.between(now, until).getSeconds
        case _ => 0L

  private val byUsername = new Limiter(maxAttempts, lockoutSeconds)
  private val byIp = new Limiter(ipMaxAttempts, ipLockoutSeconds)

  def isLocked(username: String, now: Instant = Instant.now(), ip: Option[String] = None): Boolean =
    byUsername.isLocked(username, now) || ip.exists(byIp.isLocked(_, now))

  def recordFailure(username: String, now: Instant = Instant.now(), ip: Option[String] = None): Unit =
    byUsername.recordFailure(username, now)
    ip.foreach(byIp.recordFailure(_, now))

  def recordSuccess(username: String, ip: Option[String] = None): Unit =
    byUsername.recordSuccess(username)
    ip.foreach(byIp.recordSuccess)

  def remainingLockoutSeconds(username: String, now: Instant = Instant.now(), ip: Option[String] = None): Long =
    math.max(byUsername.remainingLockoutSeconds(username, now), ip.map(byIp.remainingLockoutSeconds(_, now)).getOrElse(0L))

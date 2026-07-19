package granite.studio.backend.auth

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import java.time.Instant

class LoginRateLimiterSpec extends AnyFunSpec with Matchers:

  describe("LoginRateLimiter") {
    it("does not lock out before maxAttempts failures") {
      val key = "user-a"
      val now = Instant.now()
      for _ <- 1 until LoginRateLimiter.maxAttempts do LoginRateLimiter.recordFailure(key, now)
      LoginRateLimiter.isLocked(key, now) shouldBe false
    }

    it("locks out at maxAttempts failures and stays locked within the window") {
      val key = "user-b"
      val now = Instant.now()
      for _ <- 1 to LoginRateLimiter.maxAttempts do LoginRateLimiter.recordFailure(key, now)
      LoginRateLimiter.isLocked(key, now) shouldBe true
      LoginRateLimiter.isLocked(key, now.plusSeconds(LoginRateLimiter.lockoutSeconds - 1)) shouldBe true
    }

    it("unlocks once the lockout window elapses") {
      val key = "user-c"
      val now = Instant.now()
      for _ <- 1 to LoginRateLimiter.maxAttempts do LoginRateLimiter.recordFailure(key, now)
      LoginRateLimiter.isLocked(key, now.plusSeconds(LoginRateLimiter.lockoutSeconds + 1)) shouldBe false
    }

    it("clears the failure count on a recorded success") {
      val key = "user-d"
      val now = Instant.now()
      for _ <- 1 until LoginRateLimiter.maxAttempts do LoginRateLimiter.recordFailure(key, now)
      LoginRateLimiter.recordSuccess(key)
      // back below the threshold: further failures shouldn't immediately lock
      LoginRateLimiter.recordFailure(key, now)
      LoginRateLimiter.isLocked(key, now) shouldBe false
    }

    it("tracks distinct keys independently") {
      val now = Instant.now()
      for _ <- 1 to LoginRateLimiter.maxAttempts do LoginRateLimiter.recordFailure("user-e", now)
      LoginRateLimiter.isLocked("user-e", now) shouldBe true
      LoginRateLimiter.isLocked("user-f", now) shouldBe false
    }
  }

  describe("LoginRateLimiter IP dimension") {
    it("locks out an IP after 20 failures spread across many distinct usernames, none of which alone hit the per-username threshold") {
      val now = Instant.now()
      val ip = Some("203.0.113.1")
      for i <- 1 to 20 do LoginRateLimiter.recordFailure(s"spray-user-$i", now, ip)
      LoginRateLimiter.isLocked("spray-user-999", now, ip) shouldBe true
      // none of the individual usernames reached maxAttempts on their own
      LoginRateLimiter.isLocked("spray-user-1", now, None) shouldBe false
    }

    it("does not lock out a different IP") {
      val now = Instant.now()
      val ip = Some("203.0.113.2")
      for i <- 1 to 20 do LoginRateLimiter.recordFailure(s"spray2-user-$i", now, ip)
      LoginRateLimiter.isLocked("any-user", now, Some("203.0.113.3")) shouldBe false
    }

    it("still locks out by username alone, independent of IP") {
      val now = Instant.now()
      val ip = Some("203.0.113.4")
      for _ <- 1 to LoginRateLimiter.maxAttempts do LoginRateLimiter.recordFailure("user-g", now, ip)
      LoginRateLimiter.isLocked("user-g", now, None) shouldBe true
    }
  }

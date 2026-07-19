package granite.studio.backend.auth

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class SessionsSpec extends AnyFunSpec with Matchers:

  private val regulator = User("regulator", Passwords.hash("pw"), role = "regulator")

  describe("Sessions") {
    it("validates a freshly created session and returns its role") {
      val session = Sessions.create(regulator)
      Sessions.validate(session.token).map(_.role) shouldBe Some("regulator")
    }

    it("issues a unique token per session") {
      val a = Sessions.create(regulator)
      val b = Sessions.create(regulator)
      a.token should not be b.token
    }

    it("rejects an unknown token") {
      Sessions.validate("this-token-was-never-issued") shouldBe None
    }

    it("rejects an expired session") {
      val expired = Sessions.create(regulator, ttlSeconds = -10)
      Sessions.validate(expired.token) shouldBe None
    }

    it("rejects a session after logout (invalidate)") {
      val session = Sessions.create(regulator)
      Sessions.validate(session.token) shouldBe defined
      Sessions.invalidate(session.token)
      Sessions.validate(session.token) shouldBe None
    }
  }

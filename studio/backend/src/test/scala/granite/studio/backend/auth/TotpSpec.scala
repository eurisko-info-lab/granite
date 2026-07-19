package granite.studio.backend.auth

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import java.time.Instant

class TotpSpec extends AnyFunSpec with Matchers:

  describe("Totp") {
    it("a freshly generated code verifies immediately") {
      val secret = Totp.generateSecret()
      val now = Instant.now()
      Totp.verify(secret, Totp.code(secret, now), now) shouldBe true
    }

    it("rejects a code from well outside the drift window") {
      val secret = Totp.generateSecret()
      val now = Instant.now()
      val staleCode = Totp.code(secret, now.minusSeconds(600))
      Totp.verify(secret, staleCode, now, window = 1) shouldBe false
    }

    it("accepts a code one step in either direction (clock drift tolerance)") {
      val secret = Totp.generateSecret()
      val now = Instant.now()
      val prevStepCode = Totp.code(secret, now.minusSeconds(30))
      val nextStepCode = Totp.code(secret, now.plusSeconds(30))
      Totp.verify(secret, prevStepCode, now, window = 1) shouldBe true
      Totp.verify(secret, nextStepCode, now, window = 1) shouldBe true
    }

    it("rejects a code for a different secret") {
      val secretA = Totp.generateSecret()
      val secretB = Totp.generateSecret()
      val now = Instant.now()
      Totp.verify(secretB, Totp.code(secretA, now), now) shouldBe false
    }

    it("produces RFC 6238's known test-vector code for the well-known ASCII secret at a fixed time") {
      // RFC 6238 Appendix B's "12345678901234567890" secret, Base32-encoded,
      // at T=59s (counter=1): the reference 8-digit code is 94287082, so the
      // low-order 6 digits (this implementation's default) are 287082.
      val secretBase32 = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
      val time = Instant.ofEpochSecond(59)
      Totp.code(secretBase32, time, step = 30, digits = 6) shouldBe "287082"
    }
  }

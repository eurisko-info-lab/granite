package granite.studio.backend.auth

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class PasswordsSpec extends AnyFunSpec with Matchers:

  describe("Passwords (PBKDF2-HMAC-SHA256)") {
    it("verifies the correct password") {
      val hashed = Passwords.hash("correct-horse-battery-staple")
      Passwords.verify("correct-horse-battery-staple", hashed) shouldBe true
    }

    it("rejects an incorrect password") {
      val hashed = Passwords.hash("correct-horse-battery-staple")
      Passwords.verify("wrong-password", hashed) shouldBe false
    }

    it("salts each hash independently, so equal passwords hash differently") {
      val a = Passwords.hash("same-password")
      val b = Passwords.hash("same-password")
      a.saltBase64 should not be b.saltBase64
      a.hashBase64 should not be b.hashBase64
      // both still verify against their own hash
      Passwords.verify("same-password", a) shouldBe true
      Passwords.verify("same-password", b) shouldBe true
    }
  }

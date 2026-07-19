package granite.studio.backend.auth

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import java.nio.file.Files
import java.time.Instant

/** Write with one instance, construct a fresh instance pointed at the same
  * directory, read back -- same "restart" idiom as
  * `repo/localstore/LocalRepoPersistenceSpec`.
  */
class UserStoreSpec extends AnyFunSpec with Matchers:

  describe("UserStore persistence") {
    it("seeds the two demo users on first construction and persists them to disk") {
      val dir = Files.createTempDirectory("granite-userstore-test")
      val store1 = new UserStore(dir)
      store1.get("regulator") shouldBe defined
      store1.get("guest") shouldBe defined

      val store2 = new UserStore(dir)
      store2.get("regulator").map(_.role) shouldBe Some("regulator")
    }

    it("keeps a newly upserted user visible from a fresh instance pointed at the same directory") {
      val dir = Files.createTempDirectory("granite-userstore-test")
      val store1 = new UserStore(dir)
      store1.upsert(StoredUser("alice", Passwords.hash("s3cret"), role = "guest"))

      val store2 = new UserStore(dir)
      store2.get("alice").map(_.role) shouldBe Some("guest")
      Passwords.verify("s3cret", store2.get("alice").get.passwordHash) shouldBe true
    }

    it("round-trips MFA enrollment/confirmation and reset-token state across a restart") {
      val dir = Files.createTempDirectory("granite-userstore-test-mfa")
      val store1 = new UserStore(dir)
      store1.upsert(StoredUser("bob", Passwords.hash("pw"), role = "guest"))
      store1.enrollMfa("bob", "JBSWY3DPEHPK3PXP")
      store1.mfaEnabled("bob") shouldBe false
      store1.confirmMfa("bob")

      val store2 = new UserStore(dir)
      store2.mfaEnabled("bob") shouldBe true
      store2.mfaSecret("bob") shouldBe Some("JBSWY3DPEHPK3PXP")

      store2.setResetToken("bob", "reset-tok", Instant.now().plusSeconds(900))
      val store3 = new UserStore(dir)
      store3.consumeResetToken("bob", "reset-tok", Passwords.hash("newpw")) shouldBe true
      Passwords.verify("newpw", store3.get("bob").get.passwordHash) shouldBe true
      // one-time use: replaying the same token now fails
      store3.consumeResetToken("bob", "reset-tok", Passwords.hash("again")) shouldBe false
    }
  }

package granite.studio.backend.auth

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.IO
import cats.effect.unsafe.implicits.global
import cats.syntax.semigroupk.*
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*

import granite.studio.backend.EncryptionApi
import granite.studio.protocol.{LoginRequestDto, SealedCompositionDto}

/** Route-level proof that the authentication gap is actually closed: the
  * confidential ingredient can only be decrypted by a request carrying a
  * session cookie for the real `regulator` user -- not by an unauthenticated
  * request, not by a `guest` session, and not by a forged/unknown cookie.
  * This is the fix for the previous `?as=regulator` design, where any
  * caller could just say who they were.
  */
class AuthEnforcementSpec extends AnyFunSpec with Matchers:

  private val app = (AuthApi.routes <+> EncryptionApi.routes).orNotFound

  private def login(username: String, password: String): Option[ResponseCookie] =
    val req = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/login"))
      .withEntity(LoginRequestDto(username, password))
    val resp = app.run(req).unsafeRunSync()
    resp.status shouldBe Status.Ok
    resp.cookies.find(_.name == AuthApi.cookieName)

  private def decryptAs(cookie: Option[ResponseCookie]): SealedCompositionDto =
    val base = Request[IO](Method.POST, Uri.unsafeFromString("/api/encryption/decrypt"))
    val req = cookie.map(c => base.addCookie(RequestCookie(c.name, c.content))).getOrElse(base)
    app.run(req).unsafeRunSync().as[SealedCompositionDto].unsafeRunSync()

  private def stillSealed(dto: SealedCompositionDto): Boolean =
    dto.entries.exists(e => e.sealedForRecipients && e.recoveredName.isEmpty)

  private def recovered(dto: SealedCompositionDto): Boolean =
    dto.entries.exists(e => !e.sealedForRecipients && e.recoveredName.contains("CI-7 Corrosion Inhibitor (confidential)"))

  describe("Login") {
    it("succeeds for the real regulator credentials and sets a session cookie") {
      login("regulator", "correct-horse-battery-staple") shouldBe defined
    }

    it("fails for a wrong password") {
      val req = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/login"))
        .withEntity(LoginRequestDto("regulator", "not-the-password"))
      app.run(req).unsafeRunSync().status shouldBe Status.Forbidden
    }
  }

  describe("Login rate limiting") {
    // A dedicated, otherwise-unused username, so this test's repeated
    // failures can never interfere with the "regulator"/"guest" logins the
    // rest of this suite relies on succeeding.
    it("locks out after repeated failed attempts, even once given a correct-shaped request") {
      val username = "lockout-test-user"
      def attempt(): Status =
        val req = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/login"))
          .withEntity(LoginRequestDto(username, "whatever"))
        app.run(req).unsafeRunSync().status

      for _ <- 1 to LoginRateLimiter.maxAttempts do attempt() shouldBe Status.Forbidden
      attempt() shouldBe Status.TooManyRequests
    }
  }

  describe("Encryption decrypt route, enforced by session role") {
    it("stays sealed with no session at all") {
      recovered(decryptAs(None)) shouldBe false
      stillSealed(decryptAs(None)) shouldBe true
    }

    it("stays sealed for a logged-in guest (wrong role)") {
      val cookie = login("guest", "guest")
      recovered(decryptAs(cookie)) shouldBe false
      stillSealed(decryptAs(cookie)) shouldBe true
    }

    it("stays sealed for a forged/unknown cookie value") {
      val forged = Some(ResponseCookie(AuthApi.cookieName, "not-a-real-session-token"))
      recovered(decryptAs(forged)) shouldBe false
    }

    it("recovers the real ingredient only for the authenticated regulator session") {
      val cookie = login("regulator", "correct-horse-battery-staple")
      recovered(decryptAs(cookie)) shouldBe true
    }

    it("stays sealed again after the regulator logs out") {
      val cookie = login("regulator", "correct-horse-battery-staple")
      recovered(decryptAs(cookie)) shouldBe true

      val logoutReq = cookie
        .foldLeft(Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/logout")))((r, c) => r.addCookie(RequestCookie(c.name, c.content)))
      app.run(logoutReq).unsafeRunSync().status shouldBe Status.Ok

      recovered(decryptAs(cookie)) shouldBe false
    }
  }

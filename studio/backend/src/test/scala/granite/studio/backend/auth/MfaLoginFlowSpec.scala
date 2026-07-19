package granite.studio.backend.auth

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.IO
import cats.effect.unsafe.implicits.global
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*

import granite.studio.protocol.{LoginRequestDto, LoginResponseDto, MfaConfirmRequestDto, MfaVerifyRequestDto}

/** End-to-end proof that MFA actually gates the session cookie: enroll,
  * confirm, then a subsequent login stops handing out a cookie up front and
  * requires a correct TOTP code via /mfa/verify before one is issued.
  * Pattern follows AuthEnforcementSpec's route-level login/cookie style.
  */
class MfaLoginFlowSpec extends AnyFunSpec with Matchers:

  private val app = AuthApi.routes.orNotFound

  private def login(username: String, password: String): LoginResponseDto =
    val req = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/login"))
      .withEntity(LoginRequestDto(username, password))
    val resp = app.run(req).unsafeRunSync()
    resp.status shouldBe Status.Ok
    resp.as[LoginResponseDto].unsafeRunSync()

  private def loginWithCookie(username: String, password: String): Option[ResponseCookie] =
    val req = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/login"))
      .withEntity(LoginRequestDto(username, password))
    val resp = app.run(req).unsafeRunSync()
    resp.cookies.find(_.name == AuthApi.cookieName)

  describe("MFA enroll -> confirm -> gated login") {
    it("enrolls, confirms, and then requires the TOTP code to complete a subsequent login") {
      val username = "mfa-test-user"
      Users.upsertForTest(username, "pw123456")

      val cookie = loginWithCookie(username, "pw123456")
      cookie shouldBe defined
      val authedReq = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/mfa/enroll"))
        .addCookie(RequestCookie(AuthApi.cookieName, cookie.get.content))
      val enrollResp = app.run(authedReq).unsafeRunSync()
      enrollResp.status shouldBe Status.Ok
      val secret = enrollResp.as[granite.studio.protocol.MfaEnrollResponseDto].unsafeRunSync().secretBase32

      val confirmReq = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/mfa/confirm"))
        .addCookie(RequestCookie(AuthApi.cookieName, cookie.get.content))
        .withEntity(MfaConfirmRequestDto(Totp.code(secret)))
      app.run(confirmReq).unsafeRunSync().status shouldBe Status.Ok

      // Next login stops handing out a cookie up front.
      val second = login(username, "pw123456")
      second.status shouldBe "mfa_required"
      second.pendingToken shouldBe defined

      val loginCheckReq = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/login"))
        .withEntity(LoginRequestDto(username, "pw123456"))
      app.run(loginCheckReq).unsafeRunSync().cookies.find(_.name == AuthApi.cookieName) shouldBe None

      // A wrong code stays Forbidden and issues no cookie.
      val wrongReq = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/mfa/verify"))
        .withEntity(MfaVerifyRequestDto(second.pendingToken.get, "000000"))
      val wrongResp = app.run(wrongReq).unsafeRunSync()
      wrongResp.status shouldBe Status.Forbidden
      wrongResp.cookies.find(_.name == AuthApi.cookieName) shouldBe None

      // The right code completes login and sets the real session cookie.
      val verifyReq = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/mfa/verify"))
        .withEntity(MfaVerifyRequestDto(second.pendingToken.get, Totp.code(secret)))
      val verifyResp = app.run(verifyReq).unsafeRunSync()
      verifyResp.status shouldBe Status.Ok
      verifyResp.cookies.find(_.name == AuthApi.cookieName) shouldBe defined
    }
  }

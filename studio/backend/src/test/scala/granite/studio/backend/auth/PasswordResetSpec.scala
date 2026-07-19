package granite.studio.backend.auth

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.IO
import cats.effect.unsafe.implicits.global
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*

import granite.studio.protocol.{PasswordResetRequestDto, PasswordResetRequestedDto, PasswordResetConfirmDto, LoginRequestDto}

class PasswordResetSpec extends AnyFunSpec with Matchers:

  private val app = AuthApi.routes.orNotFound

  private def requestReset(username: String): Response[IO] =
    val req = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/password/reset/request"))
      .withEntity(PasswordResetRequestDto(username))
    app.run(req).unsafeRunSync()

  private def confirmReset(username: String, token: String, newPassword: String): Response[IO] =
    val req = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/password/reset/confirm"))
      .withEntity(PasswordResetConfirmDto(username, token, newPassword))
    app.run(req).unsafeRunSync()

  describe("Password reset") {
    it("issues a token on request and rejects the old password and accepts the new one after a confirmed reset") {
      val username = "reset-test-user-2"
      Users.upsertForTest(username, "old-password-2")
      val token = requestReset(username).as[PasswordResetRequestedDto].unsafeRunSync().token
      confirmReset(username, token, "new-password-2").status shouldBe Status.Ok

      val oldLoginReq = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/login"))
        .withEntity(LoginRequestDto(username, "old-password-2"))
      app.run(oldLoginReq).unsafeRunSync().status shouldBe Status.Forbidden

      val newLoginReq = Request[IO](Method.POST, Uri.unsafeFromString("/api/auth/login"))
        .withEntity(LoginRequestDto(username, "new-password-2"))
      app.run(newLoginReq).unsafeRunSync().status shouldBe Status.Ok
    }

    it("rejects a replayed (already-consumed) token") {
      val username = "reset-test-user-3"
      Users.upsertForTest(username, "pw")
      val token = requestReset(username).as[PasswordResetRequestedDto].unsafeRunSync().token
      confirmReset(username, token, "pw2").status shouldBe Status.Ok
      confirmReset(username, token, "pw3").status shouldBe Status.Forbidden
    }

    it("returns NotFound for a reset request against an unknown username") {
      requestReset("no-such-user-at-all").status shouldBe Status.NotFound
    }

    it("rejects confirm with a token that was never issued") {
      val username = "reset-test-user-4"
      Users.upsertForTest(username, "pw")
      confirmReset(username, "not-a-real-token", "newpw").status shouldBe Status.Forbidden
    }
  }

package granite.studio.backend.auth

import cats.effect.IO
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*
import org.http4s.{ResponseCookie, SameSite}
import java.time.Instant
import granite.studio.protocol.{
  LoginRequestDto, SessionInfoDto, LoginResponseDto,
  MfaEnrollResponseDto, MfaConfirmRequestDto, MfaVerifyRequestDto,
  PasswordResetRequestDto, PasswordResetRequestedDto, PasswordResetConfirmDto
}

/** Real login/logout/session-check routes, plus TOTP MFA enrollment and a
  * dev-mode password reset flow. `POST /api/auth/login` verifies a
  * username+password against Users (PBKDF2-verified); if the account has no
  * MFA enrolled this issues the real session cookie immediately (`status =
  * "ok"`), same as before. If MFA is enrolled, no cookie is issued yet --
  * instead a short-lived `PendingMfaSessions` token is returned (`status =
  * "mfa_required"`), which `/api/auth/mfa/verify` redeems for the real
  * cookie once the TOTP code checks out. The role is always read back from
  * the server-side Sessions store, never trusted from client input again for
  * the rest of the session -- this is what EncryptionApi's decrypt route
  * depends on instead of a `?as=` query parameter. Login (and MFA-verify,
  * and password-reset-request) attempts are all rate-limited via
  * LoginRateLimiter to narrow credential-stuffing / code-guessing.
  */
object AuthApi:
  val cookieName = "granite_session"

  def currentSession(req: Request[IO]): Option[Session] =
    req.cookies.find(_.name == cookieName).flatMap(c => Sessions.validate(c.content))

  /** Prefers the first hop of X-Forwarded-For (set by a reverse proxy /
    * load balancer in front of this service) and falls back to the
    * connection's own remote address.
    */
  def extractClientIp(req: Request[IO]): Option[String] =
    req.headers.get[org.http4s.headers.`X-Forwarded-For`].flatMap(_.values.head)
      .map(_.toString)
      .orElse(req.remoteAddr.map(_.toString))

  private def withSessionCookie(user: User): IO[Response[IO]] =
    val session = Sessions.create(user)
    Ok(LoginResponseDto("ok", Some(user.username), Some(user.role))).map(
      _.addCookie(ResponseCookie(
        name = cookieName,
        content = session.token,
        httpOnly = true,
        sameSite = Some(SameSite.Strict),
        path = Some("/")
      ))
    )

  val routes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case req @ POST -> Root / "api" / "auth" / "login" =>
      val ip = extractClientIp(req)
      req.as[LoginRequestDto].flatMap { body =>
        if LoginRateLimiter.isLocked(body.username, ip = ip) then
          TooManyRequests(s"too many failed attempts; try again in ${LoginRateLimiter.remainingLockoutSeconds(body.username, ip = ip)}s")
        else
          Users.authenticate(body.username, body.password) match
            case None =>
              LoginRateLimiter.recordFailure(body.username, ip = ip)
              Forbidden("invalid credentials")
            case Some(user) =>
              LoginRateLimiter.recordSuccess(body.username, ip = ip)
              if Users.mfaEnabled(user.username) then
                val pending = PendingMfaSessions.create(user.username)
                Ok(LoginResponseDto("mfa_required", pendingToken = Some(pending.token)))
              else
                withSessionCookie(user)
      }

    case req @ POST -> Root / "api" / "auth" / "logout" =>
      currentSession(req).foreach(s => Sessions.invalidate(s.token))
      Ok("logged out").map(_.removeCookie(cookieName))

    case req @ GET -> Root / "api" / "auth" / "me" =>
      currentSession(req) match
        case Some(s) => Ok(SessionInfoDto(s.username, s.role))
        case None    => IO.pure(Response[IO](Status.Unauthorized).withEntity("not logged in"))

    case req @ POST -> Root / "api" / "auth" / "mfa" / "enroll" =>
      currentSession(req) match
        case None => IO.pure(Response[IO](Status.Unauthorized).withEntity("not logged in"))
        case Some(s) =>
          val secret = Totp.generateSecret()
          // Users.enrollMfa persists to disk -- IO.blocking shifts it off
          // cats-effect's fixed-size compute pool onto its blocking pool.
          IO.blocking(Users.enrollMfa(s.username, secret)).flatMap { _ =>
            Ok(MfaEnrollResponseDto(secret, Totp.otpauthUri(secret, s.username)))
          }

    case req @ POST -> Root / "api" / "auth" / "mfa" / "confirm" =>
      currentSession(req) match
        case None => IO.pure(Response[IO](Status.Unauthorized).withEntity("not logged in"))
        case Some(s) =>
          req.as[MfaConfirmRequestDto].flatMap { body =>
            Users.mfaSecret(s.username) match
              case Some(secret) if Totp.verify(secret, body.code) =>
                IO.blocking(Users.confirmMfa(s.username)).flatMap(_ => Ok("mfa enabled"))
              case _ => Forbidden("invalid code")
          }

    case req @ POST -> Root / "api" / "auth" / "mfa" / "verify" =>
      val ip = extractClientIp(req)
      req.as[MfaVerifyRequestDto].flatMap { body =>
        val limiterKey = s"mfa:${body.pendingToken}"
        if LoginRateLimiter.isLocked(limiterKey, ip = ip) then
          TooManyRequests(s"too many failed attempts; try again in ${LoginRateLimiter.remainingLockoutSeconds(limiterKey, ip = ip)}s")
        else
          (for
            pending <- PendingMfaSessions.validate(body.pendingToken)
            secret  <- Users.mfaSecret(pending.username)
            if Totp.verify(secret, body.code)
          yield pending) match
            case Some(pending) =>
              LoginRateLimiter.recordSuccess(limiterKey, ip = ip)
              PendingMfaSessions.invalidate(body.pendingToken)
              Users.authenticateForSession(pending.username) match
                case Some(user) => withSessionCookie(user)
                case None       => Forbidden("invalid credentials")
            case None =>
              LoginRateLimiter.recordFailure(limiterKey, ip = ip)
              Forbidden("invalid code")
      }

    case req @ POST -> Root / "api" / "auth" / "password" / "reset" / "request" =>
      val ip = extractClientIp(req)
      req.as[PasswordResetRequestDto].flatMap { body =>
        val limiterKey = s"reset:${body.username}"
        if LoginRateLimiter.isLocked(limiterKey, ip = ip) then
          TooManyRequests(s"too many requests; try again in ${LoginRateLimiter.remainingLockoutSeconds(limiterKey, ip = ip)}s")
        else
          LoginRateLimiter.recordFailure(limiterKey, ip = ip)
          if Users.exists(body.username) then
            val token = PasswordReset.generateToken()
            val expiresAt = Instant.now().plusSeconds(PasswordReset.ttlSeconds)
            // Users.setResetToken persists to disk -- see the enroll route's
            // comment on IO.blocking above.
            IO.blocking(Users.setResetToken(body.username, token, expiresAt)).flatMap { _ =>
              Ok(PasswordResetRequestedDto(token, PasswordReset.ttlSeconds))
            }
          else
            NotFound("no such user")
      }

    case req @ POST -> Root / "api" / "auth" / "password" / "reset" / "confirm" =>
      req.as[PasswordResetConfirmDto].flatMap { body =>
        IO.blocking(Users.consumeResetToken(body.username, body.token, Passwords.hash(body.newPassword))).flatMap {
          case true =>
            Sessions.invalidateAllFor(body.username)
            Ok("password reset")
          case false =>
            Forbidden("invalid or expired token")
        }
      }
  }

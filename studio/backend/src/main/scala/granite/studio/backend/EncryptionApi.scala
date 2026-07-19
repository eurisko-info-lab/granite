package granite.studio.backend

import cats.effect.IO
import org.http4s.HttpRoutes
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*

import granite.examples.sds.composition.RecoveredIngredient
import granite.studio.backend.auth.AuthApi
import granite.studio.protocol.{IngredientDisclosureDto, SealedCompositionDto}

/** Exposes the real encryption wiring (EncryptionWorkspace) over HTTP. The
  * role used to select a decryption key is read from the caller's
  * authenticated session (AuthApi/Sessions) -- never from client-supplied
  * input. An earlier version of this route accepted `?as=regulator` from
  * anyone, which meant "authorization" was whatever the client claimed;
  * logging in as the `regulator` user (see Users) is now what's required to
  * actually decrypt anything, exactly like a real deployment would need
  * real credentials, not a self-declared role.
  */
object EncryptionApi:

  private def toDto(entries: List[Either[(Double, Double), RecoveredIngredient]]): SealedCompositionDto =
    SealedCompositionDto(entries.map {
      case Left((lo, hi)) => IngredientDisclosureDto(sealedForRecipients = true, Some(lo), Some(hi), None, None)
      case Right(r)       => IngredientDisclosureDto(sealedForRecipients = false, None, None, Some(r.name), Some(r.exactPercent))
    })

  val routes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    // What anyone without a key sees: sealed entries show only a range band.
    // Public and unauthenticated -- this is exactly what an unsealed public
    // SDS render would show, no session required.
    case GET -> Root / "api" / "encryption" / "status" =>
      Ok(toDto(EncryptionWorkspace.attemptDecrypt(role = "anonymous")))

    // Attempts decryption using the server-held key for the CALLER'S OWN
    // authenticated role. POST (not GET), since it's a sensitive action and
    // SameSite=Strict cookies are not sent on cross-site requests at all,
    // which is the main defense against a forged cross-site call here.
    case req @ POST -> Root / "api" / "encryption" / "decrypt" =>
      val role = AuthApi.currentSession(req).map(_.role).getOrElse("anonymous")
      Ok(toDto(EncryptionWorkspace.attemptDecrypt(role)))
  }

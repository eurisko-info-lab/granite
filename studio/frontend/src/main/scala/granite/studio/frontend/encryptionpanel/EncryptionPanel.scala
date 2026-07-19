package granite.studio.frontend.encryptionpanel

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.protocol.{SealedCompositionDto, LoginRequestDto, SessionInfoDto, LoginResponseDto, MfaVerifyRequestDto, MfaEnrollResponseDto, MfaConfirmRequestDto}
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** Demonstrates the real encryption wiring (sharing/encryption +
  * examples/sds/composition.CompositionSealing + a PKI-issued X25519
  * encryption certificate): "Acetone Cleaning Solvent PRO"'s confidential
  * ingredient is sealed server-side for the regulator's real public key.
  *
  * Decryption is now gated by a real login session (auth/AuthApi), not a
  * client-chosen role: log in as the demo `regulator` user to actually
  * recover the secret, or as `guest` (or not at all) to see it stay sealed.
  * No password or key material this panel sends is ever echoed back or
  * logged -- only the session cookie the browser manages automatically.
  */
object EncryptionPanel:
  def apply(): Element =
    val statusVar = Var("")
    val sessionVar = Var[Option[SessionInfoDto]](None)
    val resultVar = Var[Option[SealedCompositionDto]](None)
    val usernameVar = Var("")
    val passwordVar = Var("")
    val pendingTokenVar = Var[Option[String]](None)
    val mfaCodeVar = Var("")
    val enrollInfoVar = Var[Option[MfaEnrollResponseDto]](None)
    val enrollCodeVar = Var("")
    val mfaStatusVar = Var("")

    def loadStatus(): Unit =
      Http.getJson[SealedCompositionDto]("/api/encryption/status").onComplete {
        case Success(r) => resultVar.set(Some(r))
        case Failure(_) => ()
      }

    def refreshSession(): Unit =
      Http.getJson[SessionInfoDto]("/api/auth/me").onComplete {
        case Success(s) => sessionVar.set(Some(s))
        case Failure(_) => sessionVar.set(None)
      }

    def login(): Unit =
      statusVar.set("logging in...")
      Http.postJson[LoginRequestDto, LoginResponseDto]("/api/auth/login", LoginRequestDto(usernameVar.now(), passwordVar.now())).onComplete {
        case Success(r) if r.status == "mfa_required" =>
          pendingTokenVar.set(r.pendingToken)
          statusVar.set("password ok -- enter your authenticator code")
        case Success(r) =>
          statusVar.set(s"logged in as ${r.username.getOrElse("")} (role: ${r.role.getOrElse("")})")
          passwordVar.set("")
          refreshSession()
        case Failure(_) =>
          statusVar.set("login failed: invalid credentials")
      }

    def verifyMfa(): Unit =
      pendingTokenVar.now() match
        case None => ()
        case Some(token) =>
          statusVar.set("verifying code...")
          Http.postJson[MfaVerifyRequestDto, LoginResponseDto]("/api/auth/mfa/verify", MfaVerifyRequestDto(token, mfaCodeVar.now())).onComplete {
            case Success(r) if r.status == "ok" =>
              pendingTokenVar.set(None); mfaCodeVar.set(""); passwordVar.set("")
              statusVar.set(s"logged in as ${r.username.getOrElse("")} (role: ${r.role.getOrElse("")})")
              refreshSession()
            case _ =>
              statusVar.set("invalid code")
          }

    def logout(): Unit =
      Http.post[String]("/api/auth/logout").onComplete { _ =>
        sessionVar.set(None); pendingTokenVar.set(None); statusVar.set("logged out"); loadStatus()
      }

    def enrollMfa(): Unit =
      Http.post[MfaEnrollResponseDto]("/api/auth/mfa/enroll").onComplete {
        case Success(r) => enrollInfoVar.set(Some(r)); mfaStatusVar.set("scan the secret into your authenticator app, then enter a code to confirm")
        case Failure(_) => mfaStatusVar.set("enroll failed")
      }

    def confirmMfa(): Unit =
      Http.postJson[MfaConfirmRequestDto, String]("/api/auth/mfa/confirm", MfaConfirmRequestDto(enrollCodeVar.now())).onComplete {
        case Success(_) => enrollInfoVar.set(None); enrollCodeVar.set(""); mfaStatusVar.set("MFA enabled for this account")
        case Failure(_) => mfaStatusVar.set("invalid code")
      }

    def attemptDecrypt(): Unit =
      statusVar.set("attempting decrypt...")
      Http.post[SealedCompositionDto]("/api/encryption/decrypt").onComplete {
        case Success(r) => resultVar.set(Some(r)); statusVar.set("decrypt attempted")
        case Failure(e) => statusVar.set(s"failed: ${e.getMessage}")
      }

    div(
      onMountCallback { _ => refreshSession(); loadStatus() },
      h3("Confidentiality: real encryption, not a flag"),
      p("\"Acetone Cleaning Solvent PRO\"'s corrosion inhibitor is sealed for a real PKI-issued X25519 encryption certificate (the regulator's). Decryption now requires actually logging in as the regulator -- the server never takes your word for your role."),

      div(
        cls("panel-row"),
        child <-- sessionVar.signal.combineWith(pendingTokenVar.signal).map {
          case (Some(s), _) =>
            div(
              p(s"Logged in as ${s.username} (role: ${s.role})"), button("Log out", onClick --> (_ => logout())),
              div(
                cls("panel-row"),
                h4("Two-factor authentication"),
                child <-- enrollInfoVar.signal.map {
                  case None =>
                    button("Enroll MFA", onClick --> (_ => enrollMfa()))
                  case Some(info) =>
                    div(
                      p("Secret: ", b(info.secretBase32)),
                      p("otpauth URI: ", code(info.otpauthUri)),
                      input(placeholder("6-digit code"), controlled(value <-- enrollCodeVar.signal, onInput.mapToValue --> enrollCodeVar)),
                      button("Confirm", onClick --> (_ => confirmMfa()))
                    )
                },
                p(child.text <-- mfaStatusVar.signal)
              )
            )
          case (None, Some(_)) =>
            div(
              p("Enter the 6-digit code from your authenticator app."),
              input(placeholder("code"), controlled(value <-- mfaCodeVar.signal, onInput.mapToValue --> mfaCodeVar)),
              button("Verify", onClick --> (_ => verifyMfa())),
              button("Cancel", onClick --> (_ => pendingTokenVar.set(None)))
            )
          case (None, None) =>
            div(
              p("Not logged in. Demo accounts: regulator / correct-horse-battery-staple, or guest / guest."),
              input(placeholder("username"), controlled(value <-- usernameVar.signal, onInput.mapToValue --> usernameVar)),
              input(placeholder("password"), typ("password"), controlled(value <-- passwordVar.signal, onInput.mapToValue --> passwordVar)),
              button("Log in", onClick --> (_ => login()))
            )
        }
      ),

      div(
        button("Refresh sealed status", onClick --> (_ => loadStatus())),
        button("Attempt decrypt (uses your session's role)", onClick --> (_ => attemptDecrypt()))
      ),
      p(child.text <-- statusVar.signal),
      children <-- resultVar.signal.map {
        case None => Nil
        case Some(dto) =>
          dto.entries.map { e =>
            if e.sealedForRecipients then
              li(s"[still sealed] range band: ${e.rangeLow.get} - ${e.rangeHigh.get} %")
            else
              li(s"[recovered] ${e.recoveredName.get}: ${e.recoveredExactPercent.get}%")
          }
      }
    )

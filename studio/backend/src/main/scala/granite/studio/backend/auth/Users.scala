package granite.studio.backend.auth

import granite.studio.backend.DataDir
import java.time.Instant

final case class User(username: String, passwordHash: Passwords.Hashed, role: String)

/** Durable, file-backed user store (see `UserStore`) -- `role` is never
  * taken from client input: it is looked up from a verified credential,
  * which is exactly the gap this module closes (see EncryptionApi, which
  * used to accept `?as=regulator` from anyone). `Users` is the only thing
  * `AuthApi` talks to; `UserStore` stays an implementation detail.
  */
object Users:
  private val store = new UserStore(DataDir.resolve())

  def authenticate(username: String, password: String): Option[User] =
    store.get(username).filter(u => Passwords.verify(password, u.passwordHash))
      .map(u => User(u.username, u.passwordHash, u.role))

  /** Looks up a user by identity alone, with no password check -- used only
    * once identity has already been separately proven (completing an
    * MFA-verify step against a password-checked pending session).
    */
  def authenticateForSession(username: String): Option[User] =
    store.get(username).map(u => User(u.username, u.passwordHash, u.role))

  def exists(username: String): Boolean = store.exists(username)

  def mfaEnabled(username: String): Boolean = store.mfaEnabled(username)
  def mfaSecret(username: String): Option[String] = store.mfaSecret(username)
  def enrollMfa(username: String, secretBase32: String): Boolean = store.enrollMfa(username, secretBase32)
  def confirmMfa(username: String): Boolean = store.confirmMfa(username)

  def setResetToken(username: String, token: String, expiresAt: Instant): Boolean =
    store.setResetToken(username, token, expiresAt)
  def consumeResetToken(username: String, token: String, newHash: Passwords.Hashed): Boolean =
    store.consumeResetToken(username, token, newHash)

  /** Testing hook: create a user with a known password directly, bypassing
    * the (nonexistent) self-registration flow, without touching the two
    * seeded demo accounts other specs' login assertions depend on.
    */
  def upsertForTest(username: String, password: String, role: String = "guest"): Unit =
    store.upsert(StoredUser(username, Passwords.hash(password), role))

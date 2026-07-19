package granite.studio.backend.auth

import io.circe.Codec
import io.circe.generic.semiauto.deriveCodec
import io.circe.parser.decode
import io.circe.syntax.*
import java.nio.charset.StandardCharsets.UTF_8
import java.nio.file.{Files, Path}
import java.time.Instant

/** A durable, file-backed user record. Instant fields are stored as ISO-8601
  * strings rather than through a custom circe Instant codec -- simplest
  * thing that works for a handful of timestamp fields.
  */
final case class StoredUser(
  username: String,
  passwordHash: Passwords.Hashed,
  role: String,
  mfaSecretBase32: Option[String] = None,
  mfaEnabled: Boolean = false,
  resetToken: Option[String] = None,
  resetTokenExpiresAt: Option[String] = None
)

object StoredUser:
  given Codec[Passwords.Hashed] = deriveCodec
  given Codec[StoredUser] = deriveCodec

/** A durable, file-backed user store: one JSON snapshot file
  * (`<dataDir>/users.json`), rewritten wholesale on every mutation --
  * the same "whole-snapshot-rewrite" strategy `repo/branches/Branches.scala`
  * uses for `branches.dat`. Deliberately JSON via circe rather than
  * `repo/persistence/FilePersistence`'s Java serialization: auth data
  * should be human-inspectable/hand-editable, unlike opaque content-addressed
  * repo objects. Mutations are `synchronized` -- a deliberate strengthening
  * over `BranchStore`'s unsynchronized map, since concurrent HTTP login
  * requests are a real concern here, unlike that store's low-traffic demo
  * use.
  *
  * A real deployment would still want a durable, admin-managed identity
  * provider rather than a flat file -- this closes the "hardcoded in-memory
  * map" gap, not the "build a real IdP" one.
  */
final class UserStore(dataDir: Path):
  private val usersFile: Path =
    Files.createDirectories(dataDir)
    dataDir.resolve("users.json")

  private var users: Map[String, StoredUser] =
    if Files.exists(usersFile) then
      decode[List[StoredUser]](Files.readString(usersFile, UTF_8))
        .getOrElse(Nil)
        .map(u => u.username -> u)
        .toMap
    else
      val seeded = List(
        StoredUser("regulator", Passwords.hash("correct-horse-battery-staple"), role = "regulator"),
        StoredUser("guest", Passwords.hash("guest"), role = "guest")
      )
      val m = seeded.map(u => u.username -> u).toMap
      writeToDisk(m)
      m

  private def writeToDisk(snapshot: Map[String, StoredUser]): Unit =
    Files.writeString(usersFile, snapshot.values.toList.asJson.spaces2, UTF_8)

  private def mutate(username: String)(f: StoredUser => StoredUser): Boolean = synchronized {
    users.get(username) match
      case None => false
      case Some(u) =>
        users = users.updated(username, f(u))
        writeToDisk(users)
        true
  }

  def get(username: String): Option[StoredUser] = synchronized(users.get(username))
  def all: List[StoredUser] = synchronized(users.values.toList)
  def exists(username: String): Boolean = synchronized(users.contains(username))

  def upsert(user: StoredUser): Unit = synchronized {
    users = users.updated(user.username, user)
    writeToDisk(users)
  }

  def mfaEnabled(username: String): Boolean = synchronized(users.get(username).exists(_.mfaEnabled))
  def mfaSecret(username: String): Option[String] = synchronized(users.get(username).flatMap(_.mfaSecretBase32))

  def enrollMfa(username: String, secretBase32: String): Boolean =
    mutate(username)(_.copy(mfaSecretBase32 = Some(secretBase32), mfaEnabled = false))

  def confirmMfa(username: String): Boolean =
    mutate(username)(_.copy(mfaEnabled = true))

  def setResetToken(username: String, token: String, expiresAt: Instant): Boolean =
    mutate(username)(_.copy(resetToken = Some(token), resetTokenExpiresAt = Some(expiresAt.toString)))

  /** One-time use: verifies the token matches and hasn't expired, sets the
    * new password hash, and clears the token fields so it can't be replayed.
    */
  def consumeResetToken(username: String, token: String, newHash: Passwords.Hashed): Boolean = synchronized {
    users.get(username) match
      case Some(u) if u.resetToken.contains(token) &&
                      u.resetTokenExpiresAt.map(Instant.parse).exists(Instant.now().isBefore) =>
        users = users.updated(username, u.copy(
          passwordHash = newHash, resetToken = None, resetTokenExpiresAt = None
        ))
        writeToDisk(users)
        true
      case _ => false
  }

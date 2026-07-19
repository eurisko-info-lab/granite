package granite.kernel.migrations

/** M(L): a versioned migration step over an object language's serialized
  * form, applied when a surface's schema version advances (PROMPT.md SS4).
  */
trait Migration[L]:
  def fromVersion: String
  def toVersion: String
  def migrate(l: L): L

object Migrations:
  def chain[L](migrations: List[Migration[L]])(l: L): L =
    migrations.foldLeft(l)((acc, m) => m.migrate(acc))

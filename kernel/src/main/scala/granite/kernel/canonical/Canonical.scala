package granite.kernel.canonical

import java.security.MessageDigest

/** Produces the canonical byte form of a value, so equal semantic artifacts
  * always hash the same way regardless of incidental representation (e.g.
  * map ordering) -- required for content-addressed storage (repo/objects)
  * and publication (sharing/ledger).
  */
trait Canonicalizer[A]:
  def canonicalBytes(a: A): Array[Byte]

object Hasher:
  def sha256(bytes: Array[Byte]): String =
    MessageDigest.getInstance("SHA-256").digest(bytes).map(b => f"$b%02x").mkString

  def hashOf[A](a: A)(using c: Canonicalizer[A]): String =
    sha256(c.canonicalBytes(a))

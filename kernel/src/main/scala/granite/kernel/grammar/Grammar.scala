package granite.kernel.grammar

/** G1: the grammar-language used to define byte surfaces (PROMPT.md SS2, SS17).
  * A Surface[A] pairs a parser and printer between raw bytes and an AST, and
  * is classified as authoring, serialization, or rendering.
  */
enum SurfaceKind:
  case Authoring, Serialization, Rendering

trait Surface[A]:
  def kind: SurfaceKind
  def parse(bytes: Array[Byte]): Either[String, A]
  def print(a: A): Array[Byte]

object SurfaceLaws:
  /** Lossless surfaces satisfy parse(print(x)) == x (PROMPT.md SS17). */
  def roundTrips[A](s: Surface[A], a: A): Boolean =
    s.parse(s.print(a)) == Right(a)

  /** Normalized surfaces satisfy print(parse(bytes)) == normalize(bytes). */
  def normalizes[A](s: Surface[A], bytes: Array[Byte], normalize: Array[Byte] => Array[Byte]): Boolean =
    s.parse(bytes).map(s.print).map(_.sameElements(normalize(bytes))).getOrElse(false)

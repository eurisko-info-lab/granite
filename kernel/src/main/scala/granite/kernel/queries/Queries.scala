package granite.kernel.queries

/** Q(L): a minimal path-query language over an object language, used by the
  * explorer/inspector to navigate without bespoke per-field accessors.
  */
enum PathSegment:
  case Field(name: String)
  case Index(i: Int)

final case class Path(segments: List[PathSegment]):
  override def toString: String = segments.map {
    case PathSegment.Field(n) => s"/$n"
    case PathSegment.Index(i) => s"[$i]"
  }.mkString

object Path:
  def parse(s: String): Path =
    Path(s.split("/").toList.filter(_.nonEmpty).map(PathSegment.Field(_)))

package granite.kernel.grammar.engine

enum TokenKind:
  case Name, Keyword, Punct, Number, Str, EndOfInput

final case class Token(kind: TokenKind, text: String, pos: Int)

final case class TokenSpec(
  keywords: Set[String],
  puncts: List[String],
  lineComment: Option[String] = Some("//")
):
  val punctsByLengthDesc: List[String] = puncts.sortBy(p => -p.length)

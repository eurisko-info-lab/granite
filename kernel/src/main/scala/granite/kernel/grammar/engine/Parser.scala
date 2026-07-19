package granite.kernel.grammar.engine

/** One generic, mutual-recursive PEG interpreter (ordered choice, full
  * backtracking on failure) over a GrammarSpec value. It contains no
  * per-construct code, ever -- every shape a grammar needs is expressed by
  * combining the fixed Elem vocabulary as data.
  */
object Parser:
  private final class ParseState(val tokens: Vector[Token]):
    var pos: Int = 0
    def current: Token = tokens(pos)

  def parse(grammar: GrammarSpec, input: String): Either[String, Cst] =
    val tokens = Lexer.tokenize(grammar.tokenSpec, input)
    val state = new ParseState(tokens)
    parseCategory(grammar, state, grammar.top) match
      case Some(cst) =>
        if state.current.kind == TokenKind.EndOfInput then Right(cst)
        else Left(s"unexpected trailing input at token ${describe(state.current)}")
      case None => Left(s"failed to parse category '${grammar.top}' at token ${describe(state.current)}")

  private def describe(t: Token): String = s"${t.kind} '${t.text}' @${t.pos}"

  private def category(g: GrammarSpec, name: String): CategorySpec =
    g.categories.getOrElse(name, throw new IllegalArgumentException(s"unknown grammar category: $name"))

  private def parseCategory(g: GrammarSpec, s: ParseState, name: String): Option[Cst] =
    tryCtors(g, s, category(g, name).ctors)

  private def tryCtors(g: GrammarSpec, s: ParseState, ctors: List[ConstructorSpec]): Option[Cst] =
    ctors match
      case Nil => None
      case ctor :: rest =>
        val start = s.pos
        parseElems(g, s, ctor.elems) match
          case Some(children) => Some(Cst.Node(ctor.tag, children))
          case None =>
            s.pos = start
            tryCtors(g, s, rest)

  private def parseElems(g: GrammarSpec, s: ParseState, elems: List[Elem]): Option[List[Cst]] =
    val children = List.newBuilder[Cst]
    def go(remaining: List[Elem]): Boolean = remaining match
      case Nil => true
      case elem :: rest =>
        parseElem(g, s, elem) match
          case Some(fields) => children ++= fields; go(rest)
          case None => false
    if go(elems) then Some(children.result()) else None

  // Tok/TokField match by text alone, regardless of whether TokenSpec
  // happened to classify that text as a Keyword or left it as a plain Name
  // -- a grammar with a fully delimited, keyword-led shape at every choice
  // point (like SDS's) doesn't need to enumerate a keyword set at all.
  // String and end-of-input tokens are excluded so a literal Tok can never
  // accidentally match user string data or the end of input.
  private def matchesText(t: Token, text: String): Boolean =
    t.kind != TokenKind.Str && t.kind != TokenKind.EndOfInput && t.text == text

  /** Every Elem parses to `Option[List[Cst]]`: None means it failed to
    * match (caller backtracks); Some(fields) means it matched, contributing
    * zero fields (Tok), one field (TokField/Cat/leaves), or one synthetic
    * Opt/List field (Opt/Star/SepBy1).
    */
  private def parseElem(g: GrammarSpec, s: ParseState, elem: Elem): Option[List[Cst]] =
    elem match
      case Elem.Tok(text) =>
        if matchesText(s.current, text) then { s.pos += 1; Some(Nil) } else None

      case Elem.TokField(text) =>
        if matchesText(s.current, text) then
          val t = s.current; s.pos += 1; Some(List(Cst.Leaf(t)))
        else None

      case Elem.Cat(name) =>
        parseCategory(g, s, name).map(cst => List(cst))

      case Elem.Opt(e) =>
        val start = s.pos
        parseElem(g, s, e) match
          case Some(fields) => Some(List(Cst.Node("Opt", fields)))
          case None => s.pos = start; Some(List(Cst.Node("Opt", Nil)))

      case Elem.Star(e) =>
        val items = List.newBuilder[Cst]
        var continue = true
        while continue do
          val start = s.pos
          parseElem(g, s, e) match
            case Some(fields) => items ++= fields
            case None => s.pos = start; continue = false
        Some(List(Cst.Node("List", items.result())))

      case Elem.SepBy1(e, sep) =>
        val items = List.newBuilder[Cst]
        parseElem(g, s, e) match
          case Some(fields) =>
            items ++= fields
            var continue = true
            while continue do
              val start = s.pos
              if matchesText(s.current, sep) then
                s.pos += 1
                parseElem(g, s, e) match
                  case Some(fields2) => items ++= fields2
                  case None => s.pos = start; continue = false
              else continue = false
            Some(List(Cst.Node("List", items.result())))
          case None => None

      case Elem.NameLeaf =>
        if s.current.kind == TokenKind.Name then
          val t = s.current; s.pos += 1; Some(List(Cst.Leaf(t)))
        else None

      case Elem.AnyIdentLeaf =>
        if s.current.kind == TokenKind.Name || s.current.kind == TokenKind.Keyword then
          val t = s.current; s.pos += 1; Some(List(Cst.Leaf(t)))
        else None

      case Elem.NumLeaf =>
        if s.current.kind == TokenKind.Number then
          val t = s.current; s.pos += 1; Some(List(Cst.Leaf(t)))
        else None

      case Elem.StrLeaf =>
        if s.current.kind == TokenKind.Str then
          val t = s.current; s.pos += 1; Some(List(Cst.Leaf(t)))
        else None

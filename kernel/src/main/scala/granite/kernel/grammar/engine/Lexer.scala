package granite.kernel.grammar.engine

/** One generic lexer, data-driven by TokenSpec. It knows nothing about any
  * particular grammar's shapes -- only character classes, the keyword set,
  * and the punctuation table (matched longest-first). Per the grammar-as-
  * data discipline: adding a new construct to a grammar never means
  * touching this file.
  */
object Lexer:
  private def isIdentStart(c: Char): Boolean = c.isLetter || c == '_'
  private def isIdentContinue(c: Char): Boolean = c.isLetterOrDigit || c == '_' || c == '.'

  def tokenize(spec: TokenSpec, input: String): Vector[Token] =
    val tokens = Vector.newBuilder[Token]
    val n = input.length
    var i = 0

    while i < n do
      val c = input(i)
      if c.isWhitespace then
        i += 1
      else if spec.lineComment.exists(marker => input.startsWith(marker, i)) then
        while i < n && input(i) != '\n' do i += 1
      else if c == '"' then
        val start = i
        i += 1
        val sb = new StringBuilder
        while i < n && input(i) != '"' do
          if input(i) == '\\' && i + 1 < n then
            sb.append(input(i + 1))
            i += 2
          else
            sb.append(input(i))
            i += 1
        if i >= n then throw new RuntimeException(s"unterminated string literal starting at $start")
        i += 1 // closing quote
        tokens += Token(TokenKind.Str, sb.toString, start)
      else if c.isDigit || (c == '-' && i + 1 < n && input(i + 1).isDigit) then
        val start = i
        if c == '-' then i += 1
        while i < n && input(i).isDigit do i += 1
        if i < n && input(i) == '.' && i + 1 < n && input(i + 1).isDigit then
          i += 1
          while i < n && input(i).isDigit do i += 1
        tokens += Token(TokenKind.Number, input.substring(start, i), start)
      else if isIdentStart(c) then
        val start = i
        while i < n && isIdentContinue(input(i)) do i += 1
        val text = input.substring(start, i)
        val kind = if spec.keywords.contains(text) then TokenKind.Keyword else TokenKind.Name
        tokens += Token(kind, text, start)
      else
        spec.punctsByLengthDesc.find(p => input.startsWith(p, i)) match
          case Some(p) =>
            tokens += Token(TokenKind.Punct, p, i)
            i += p.length
          case None =>
            throw new RuntimeException(s"unexpected character '$c' at position $i")

    tokens += Token(TokenKind.EndOfInput, "", n)
    tokens.result()

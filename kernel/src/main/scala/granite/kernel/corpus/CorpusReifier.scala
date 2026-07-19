package granite.kernel.corpus

import granite.kernel.grammar.engine.{Cst, Token, TokenKind}

/** The inverse of CorpusElaborator: CorpusTable -> Cst, printable via
  * CorpusGrammar.printTable. Leaf positions carry a dummy pos=0 -- position
  * only matters for error messages during parsing, never for printing.
  */
object CorpusReifier:
  def reify(t: CorpusTable): Cst =
    Cst.Node("Table", List(
      Cst.Leaf(Token(TokenKind.Str, t.version, 0)),
      Cst.Node("List", t.rows.map(r => Cst.Node("Row", List(
        Cst.Leaf(Token(TokenKind.Name, r.key, 0)),
        Cst.Leaf(Token(TokenKind.Name, r.locale, 0)),
        Cst.Leaf(Token(TokenKind.Str, r.text, 0))
      ))))
    ))

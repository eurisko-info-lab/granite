package granite.kernel.corpus

import granite.kernel.grammar.engine.*

/** G(corpus): the grammar-as-data definition (PROMPT.md's own doctrine,
  * kernel/grammar/engine) for GRANITE's external translation-corpus
  * resource files -- `eu-hp-phrases.corpus`, `field-labels.corpus`, and any
  * future one. Interpreted by the shared generic engine, not a
  * hand-written `line.split` parser: exactly the same discipline
  * `MetaGrammar`/`SdsGrammar` already apply to their own formats.
  *
  * Shape: a `version "..."` declaration, then any number of
  * `key locale "translated text"` rows. Free-form `#`-prefixed lines
  * anywhere are decorative prose comments, discarded as lexer trivia --
  * deliberately not the version declaration itself, whose value is real
  * data every caller reads at runtime (see the grammar-as-data checklist's
  * "what a comment is allowed to hide": here, nothing -- the version and
  * every row are real tokens, never hidden inside a comment).
  */
object CorpusGrammar:
  val tokenSpec: TokenSpec = TokenSpec(keywords = Set("version"), puncts = Nil, lineComment = Some("#"))

  private val tableCategory = CategorySpec("Table", List(
    ConstructorSpec("Table", List(Elem.Tok("version"), Elem.StrLeaf, Elem.Star(Elem.Cat("Row"))))
  ))

  private val rowCategory = CategorySpec("Row", List(
    ConstructorSpec("Row", List(Elem.NameLeaf, Elem.NameLeaf, Elem.StrLeaf))
  ))

  val grammar: GrammarSpec = GrammarSpec(
    tokenSpec,
    Map("Table" -> tableCategory, "Row" -> rowCategory),
    top = "Table"
  )

  val printTable: PrintTable = PrintTable(Map(
    "Table" -> PrintRule(List(
      PrintSeg.Lit("version "), PrintSeg.Field(0), PrintSeg.Newline, PrintSeg.Newline, PrintSeg.SepList(1, "")
    )),
    "Row" -> PrintRule(List(
      PrintSeg.Field(0), PrintSeg.Space, PrintSeg.Field(1), PrintSeg.Space, PrintSeg.Field(2), PrintSeg.Newline
    ))
  ))

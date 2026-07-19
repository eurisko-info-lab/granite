package granite.kernel.meta

import granite.kernel.grammar.engine.*

/** G1: gives M1 (and any other LanguageDef value, like the SDS one built
  * by hand in the SDS acceptance tests) a real byte surface -- described as
  * data over the exact same generic engine that SDS's textual surface
  * uses (kernel/grammar/engine), not a bespoke parser.
  *
  * Its four categories (languageDef/sortDef/constructorDef/fieldDef)
  * correspond exactly, one for one, to the four sorts M1 itself names
  * (LanguageDef/SortDef/ConstructorDef/FieldDef) -- checked directly in
  * MetaBootstrapSpec, so "M1 defines G1" isn't just an assertion in a
  * comment.
  */
object MetaGrammar:
  private val puncts = List("{", "}", ":")

  private val fieldDef = CategorySpec("fieldDef", List(
    ConstructorSpec("FieldDef", List(
      Elem.Tok("field"), Elem.NameLeaf, Elem.Tok(":"), Elem.StrLeaf, Elem.Opt(Elem.TokField("readonly"))
    ))
  ))

  private val constructorDef = CategorySpec("constructorDef", List(
    ConstructorSpec("ConstructorDef", List(
      Elem.Tok("constructor"), Elem.NameLeaf, Elem.Tok("{"), Elem.Star(Elem.Cat("fieldDef")), Elem.Tok("}")
    ))
  ))

  private val sortDef = CategorySpec("sortDef", List(
    ConstructorSpec("SortDef", List(
      Elem.Tok("sort"), Elem.NameLeaf, Elem.Tok("{"), Elem.Star(Elem.Cat("constructorDef")), Elem.Tok("}")
    ))
  ))

  private val languageDef = CategorySpec("languageDef", List(
    ConstructorSpec("LanguageDef", List(
      Elem.Tok("languageDef"), Elem.NameLeaf, Elem.StrLeaf, Elem.Tok("{"), Elem.Star(Elem.Cat("sortDef")), Elem.Tok("}")
    ))
  ))

  val grammar: GrammarSpec = GrammarSpec(
    TokenSpec(keywords = Set.empty, puncts = puncts),
    Map("languageDef" -> languageDef, "sortDef" -> sortDef, "constructorDef" -> constructorDef, "fieldDef" -> fieldDef),
    top = "languageDef"
  )

  val printTable: PrintTable = PrintTable(Map(
    "LanguageDef" -> PrintRule(List(
      PrintSeg.Lit("languageDef "), PrintSeg.Field(0), PrintSeg.Space, PrintSeg.Field(1), PrintSeg.Lit(" {"), PrintSeg.Newline,
      PrintSeg.SepList(2, "\n"), PrintSeg.Newline, PrintSeg.Lit("}")
    )),
    "SortDef" -> PrintRule(List(
      PrintSeg.Lit("sort "), PrintSeg.Field(0), PrintSeg.Lit(" {"), PrintSeg.Newline,
      PrintSeg.SepList(1, "\n"), PrintSeg.Newline, PrintSeg.Lit("}")
    )),
    "ConstructorDef" -> PrintRule(List(
      PrintSeg.Lit("constructor "), PrintSeg.Field(0), PrintSeg.Lit(" {"), PrintSeg.Newline,
      PrintSeg.SepList(1, "\n"), PrintSeg.Newline, PrintSeg.Lit("}")
    )),
    "FieldDef" -> PrintRule(List(
      PrintSeg.Lit("field "), PrintSeg.Field(0), PrintSeg.Lit(" : "), PrintSeg.Field(1), PrintSeg.OptField(2, " ")
    ))
  ))

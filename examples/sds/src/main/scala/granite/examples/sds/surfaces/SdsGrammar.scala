package granite.examples.sds.surfaces

import granite.kernel.grammar.engine.*

/** The SDS canonical textual surface (PROMPT.md SS14), described as DATA --
  * one lexer/parser/printer (kernel/grammar/engine) interprets this value;
  * no per-construct parse/print functions exist anywhere in this file or
  * its siblings (SdsElaborator/SdsReifier only translate between the
  * generic Cst this grammar produces and SDS's typed domain values).
  *
  * Every compound form here is keyword- and brace/paren-delimited (no bare
  * operator precedence, no indentation-sensitive blocks), so ordered choice
  * plus a handful of fixed leading keywords is enough to disambiguate --
  * no PrecCategory, `.block`, or `.adjacent1` needed.
  */
object SdsGrammar:
  private val puncts = List("{", "}", "(", ")", ",", "[", "]", "=", "@", ".")

  val tokenSpec: TokenSpec = TokenSpec(keywords = Set.empty, puncts = puncts)

  // "kv" is a generic NAME = "STRING" pair, reused for both identity fields
  // (cas = "67-64-1") and text-block locale fields (en = "Acetone").
  private val kv = CategorySpec("kv", List(
    ConstructorSpec("Kv", List(Elem.NameLeaf, Elem.Tok("="), Elem.StrLeaf))
  ))

  private val textBlock = CategorySpec("textBlock", List(
    ConstructorSpec("TextBlock", List(Elem.Tok("text"), Elem.Tok("{"), Elem.Star(Elem.Cat("kv")), Elem.Tok("}")))
  ))

  private val methodClause = CategorySpec("methodClause", List(
    ConstructorSpec("MethodClause", List(Elem.Tok("method"), Elem.StrLeaf))
  ))

  private val atPressure = CategorySpec("atPressure", List(
    ConstructorSpec("AtPressure", List(
      Elem.Tok("at"), Elem.Tok("pressure"), Elem.Tok("("), Elem.NumLeaf, Elem.Tok(","), Elem.NameLeaf, Elem.Tok(")")
    ))
  ))

  private val quantityExpr = CategorySpec("quantityExpr", List(
    ConstructorSpec("TemperatureQ", List(
      Elem.Tok("temperature"), Elem.Tok("("), Elem.NumLeaf, Elem.Tok(","), Elem.NameLeaf, Elem.Tok(")"),
      Elem.Opt(Elem.Cat("atPressure")), Elem.Opt(Elem.Cat("methodClause"))
    )),
    ConstructorSpec("MassPerBodyMassQ", List(
      Elem.Tok("mass_per_body_mass"), Elem.Tok("("), Elem.NumLeaf, Elem.Tok(","), Elem.NameLeaf, Elem.Tok(")"),
      Elem.Opt(Elem.Cat("methodClause"))
    )),
    ConstructorSpec("PercentageQ", List(
      Elem.Tok("percentage"), Elem.Tok("("), Elem.NumLeaf, Elem.Tok(")"),
      Elem.Opt(Elem.Cat("methodClause"))
    ))
  ))

  private val sectionMember = CategorySpec("sectionMember", List(
    // "field" is a reserved structural keyword here, so this specific,
    // fixed-literal alternative is listed before the general NameLeaf one.
    ConstructorSpec("FieldQuantityMember", List(Elem.Tok("field"), Elem.NameLeaf, Elem.Tok("="), Elem.Cat("quantityExpr"))),
    ConstructorSpec("TextMember", List(Elem.NameLeaf, Elem.Tok("="), Elem.Cat("textBlock"))),
    ConstructorSpec("SentenceMember", List(Elem.Tok("sentence"), Elem.Tok("phrase"), Elem.NameLeaf))
  ))

  private val section = CategorySpec("section", List(
    ConstructorSpec("Section", List(
      Elem.Tok("section"), Elem.NumLeaf, Elem.NameLeaf, Elem.Tok("{"), Elem.Star(Elem.Cat("sectionMember")), Elem.Tok("}")
    ))
  ))

  private val classification = CategorySpec("classification", List(
    ConstructorSpec("Classification", List(
      Elem.Tok("classification"), Elem.NameLeaf, Elem.Tok("{"),
      Elem.Tok("signalWord"), Elem.Tok("="), Elem.NameLeaf,
      Elem.Tok("pictograms"), Elem.Tok("="), Elem.Tok("["), Elem.SepBy1(Elem.NameLeaf, ","), Elem.Tok("]"),
      Elem.Tok("hazards"), Elem.Tok("="), Elem.Tok("["), Elem.SepBy1(Elem.NameLeaf, ","), Elem.Tok("]"),
      Elem.Tok("}")
    ))
  ))

  private val identity = CategorySpec("identity", List(
    ConstructorSpec("Identity", List(Elem.Tok("identity"), Elem.Tok("{"), Elem.Star(Elem.Cat("kv")), Elem.Tok("}")))
  ))

  private val member = CategorySpec("member", List(
    ConstructorSpec("IdentityMember", List(Elem.Cat("identity"))),
    ConstructorSpec("ClassificationMember", List(Elem.Cat("classification"))),
    ConstructorSpec("SectionMember", List(Elem.Cat("section")))
  ))

  private val substance = CategorySpec("substance", List(
    ConstructorSpec("Substance", List(
      Elem.Tok("substance"), Elem.NameLeaf, Elem.Tok("{"), Elem.Star(Elem.Cat("member")), Elem.Tok("}")
    ))
  ))

  private val shadowMember = CategorySpec("shadowMember", List(
    ConstructorSpec("OverrideMember", List(
      Elem.Tok("override"), Elem.Tok("section"), Elem.Tok("("), Elem.NumLeaf, Elem.Tok(")"), Elem.Tok("."),
      Elem.NameLeaf, Elem.Tok("="), Elem.Cat("textBlock")
    )),
    ConstructorSpec("AddMember", List(
      Elem.Tok("add"), Elem.Tok("section"), Elem.Tok("("), Elem.NumLeaf, Elem.Tok(")"), Elem.Tok("."),
      Elem.NameLeaf, Elem.Tok("="), Elem.Cat("textBlock")
    ))
  ))

  private val shadow = CategorySpec("shadow", List(
    ConstructorSpec("Shadow", List(
      Elem.Tok("shadow"), Elem.NameLeaf, Elem.Tok("basedOn"), Elem.NameLeaf, Elem.Tok("@"), Elem.NumLeaf,
      Elem.Tok("{"), Elem.Star(Elem.Cat("shadowMember")), Elem.Tok("}")
    ))
  ))

  private val moduleCat = CategorySpec("module", List(
    ConstructorSpec("ModuleSubstance", List(Elem.Tok("module"), Elem.NameLeaf, Elem.Cat("substance"))),
    ConstructorSpec("ModuleShadow", List(Elem.Tok("module"), Elem.NameLeaf, Elem.Cat("shadow")))
  ))

  val substanceGrammar: GrammarSpec = GrammarSpec(
    tokenSpec,
    Map(
      "module" -> moduleCat, "substance" -> substance, "member" -> member, "identity" -> identity,
      "classification" -> classification, "section" -> section, "sectionMember" -> sectionMember,
      "textBlock" -> textBlock, "quantityExpr" -> quantityExpr, "atPressure" -> atPressure,
      "methodClause" -> methodClause, "kv" -> kv, "shadow" -> shadow, "shadowMember" -> shadowMember
    ),
    top = "module"
  )

  val printTable: PrintTable = PrintTable(Map(
    "ModuleSubstance" -> PrintRule(List(PrintSeg.Lit("module "), PrintSeg.Field(0), PrintSeg.Newline, PrintSeg.Field(1))),
    "ModuleShadow" -> PrintRule(List(PrintSeg.Lit("module "), PrintSeg.Field(0), PrintSeg.Newline, PrintSeg.Field(1))),

    "Substance" -> PrintRule(List(
      PrintSeg.Lit("substance "), PrintSeg.Field(0), PrintSeg.Lit(" {"), PrintSeg.Newline,
      PrintSeg.SepList(1, "\n"), PrintSeg.Newline, PrintSeg.Lit("}")
    )),
    "IdentityMember" -> PrintRule(List(PrintSeg.Field(0))),
    "ClassificationMember" -> PrintRule(List(PrintSeg.Field(0))),
    "SectionMember" -> PrintRule(List(PrintSeg.Field(0))),

    "Identity" -> PrintRule(List(
      PrintSeg.Lit("identity {"), PrintSeg.Newline, PrintSeg.SepList(0, "\n"), PrintSeg.Newline, PrintSeg.Lit("}")
    )),
    "Kv" -> PrintRule(List(PrintSeg.Field(0), PrintSeg.Lit(" = "), PrintSeg.Field(1))),

    "Classification" -> PrintRule(List(
      PrintSeg.Lit("classification "), PrintSeg.Field(0), PrintSeg.Lit(" {"), PrintSeg.Newline,
      PrintSeg.Lit("signalWord = "), PrintSeg.Field(1), PrintSeg.Newline,
      PrintSeg.Lit("pictograms = ["), PrintSeg.SepList(2, ", "), PrintSeg.Lit("]"), PrintSeg.Newline,
      PrintSeg.Lit("hazards = ["), PrintSeg.SepList(3, ", "), PrintSeg.Lit("]"), PrintSeg.Newline,
      PrintSeg.Lit("}")
    )),

    "Section" -> PrintRule(List(
      PrintSeg.Lit("section "), PrintSeg.Field(0), PrintSeg.Space, PrintSeg.Field(1), PrintSeg.Lit(" {"), PrintSeg.Newline,
      PrintSeg.SepList(2, "\n"), PrintSeg.Newline, PrintSeg.Lit("}")
    )),
    "FieldQuantityMember" -> PrintRule(List(PrintSeg.Lit("field "), PrintSeg.Field(0), PrintSeg.Lit(" = "), PrintSeg.Field(1))),
    "TextMember" -> PrintRule(List(PrintSeg.Field(0), PrintSeg.Lit(" = "), PrintSeg.Field(1))),
    "SentenceMember" -> PrintRule(List(PrintSeg.Lit("sentence phrase "), PrintSeg.Field(0))),

    "TextBlock" -> PrintRule(List(
      PrintSeg.Lit("text {"), PrintSeg.Newline, PrintSeg.SepList(0, "\n"), PrintSeg.Newline, PrintSeg.Lit("}")
    )),

    "TemperatureQ" -> PrintRule(List(
      PrintSeg.Lit("temperature("), PrintSeg.Field(0), PrintSeg.Lit(", "), PrintSeg.Field(1), PrintSeg.Lit(")"),
      PrintSeg.OptField(2, " "), PrintSeg.OptField(3, " ")
    )),
    "MassPerBodyMassQ" -> PrintRule(List(
      PrintSeg.Lit("mass_per_body_mass("), PrintSeg.Field(0), PrintSeg.Lit(", "), PrintSeg.Field(1), PrintSeg.Lit(")"),
      PrintSeg.OptField(2, " ")
    )),
    "PercentageQ" -> PrintRule(List(
      PrintSeg.Lit("percentage("), PrintSeg.Field(0), PrintSeg.Lit(")"), PrintSeg.OptField(1, " ")
    )),
    "AtPressure" -> PrintRule(List(
      PrintSeg.Lit("at pressure("), PrintSeg.Field(0), PrintSeg.Lit(", "), PrintSeg.Field(1), PrintSeg.Lit(")")
    )),
    "MethodClause" -> PrintRule(List(PrintSeg.Lit("method "), PrintSeg.Field(0))),

    "Shadow" -> PrintRule(List(
      PrintSeg.Lit("shadow "), PrintSeg.Field(0), PrintSeg.Lit(" basedOn "), PrintSeg.Field(1), PrintSeg.Lit("@"), PrintSeg.Field(2),
      PrintSeg.Lit(" {"), PrintSeg.Newline, PrintSeg.SepList(3, "\n"), PrintSeg.Newline, PrintSeg.Lit("}")
    )),
    "OverrideMember" -> PrintRule(List(
      PrintSeg.Lit("override section("), PrintSeg.Field(0), PrintSeg.Lit(")."), PrintSeg.Field(1), PrintSeg.Lit(" = "), PrintSeg.Field(2)
    )),
    "AddMember" -> PrintRule(List(
      PrintSeg.Lit("add section("), PrintSeg.Field(0), PrintSeg.Lit(")."), PrintSeg.Field(1), PrintSeg.Lit(" = "), PrintSeg.Field(2)
    ))
  ))

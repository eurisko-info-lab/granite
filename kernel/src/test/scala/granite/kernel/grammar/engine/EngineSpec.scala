package granite.kernel.grammar.engine

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

/** Validates the generic grammar-as-data engine itself against a small toy
  * grammar (a "point" record with optional label and a list of tags),
  * independent of any real language pack -- if this engine has a bug, it
  * should show up here, not be discovered only via a much bigger SDS grammar.
  */
class EngineSpec extends AnyFunSpec with Matchers:

  // point ::= "point" "(" NUM "," NUM ")" ("as" NAME)? "tags" "[" NAME,* "]"
  private val tokenSpec = TokenSpec(
    keywords = Set("point", "as", "tags"),
    puncts = List("(", ")", ",", "[", "]")
  )

  private val pointCtor = ConstructorSpec(
    "Point",
    List(
      Elem.Tok("point"), Elem.Tok("("), Elem.NumLeaf, Elem.Tok(","), Elem.NumLeaf, Elem.Tok(")"),
      Elem.Opt(Elem.Cat("label")),
      Elem.Tok("tags"), Elem.Tok("["), Elem.SepBy1(Elem.NameLeaf, ","), Elem.Tok("]")
    )
  )
  private val labelCtor = ConstructorSpec("Label", List(Elem.Tok("as"), Elem.NameLeaf))

  private val grammar = GrammarSpec(
    tokenSpec,
    Map("point" -> CategorySpec("point", List(pointCtor)), "label" -> CategorySpec("label", List(labelCtor))),
    top = "point"
  )

  private val printTable = PrintTable(Map(
    "Point" -> PrintRule(List(
      PrintSeg.Lit("point("), PrintSeg.Field(0), PrintSeg.Lit(", "), PrintSeg.Field(1), PrintSeg.Lit(")"),
      PrintSeg.OptField(2, " as "),
      PrintSeg.Lit(" tags["), PrintSeg.SepList(3, ", "), PrintSeg.Lit("]")
    )),
    "Label" -> PrintRule(List(PrintSeg.Field(0)))
  ))

  describe("Lexer") {
    it("classifies keywords, names, numbers, and punctuation") {
      val toks = Lexer.tokenize(tokenSpec, "point(1, 2) tags[a]")
      toks.map(_.kind).toList shouldBe List(
        TokenKind.Keyword, TokenKind.Punct, TokenKind.Number, TokenKind.Punct, TokenKind.Number, TokenKind.Punct,
        TokenKind.Keyword, TokenKind.Punct, TokenKind.Name, TokenKind.Punct, TokenKind.EndOfInput
      )
    }

    it("lexes negative numbers") {
      val toks = Lexer.tokenize(tokenSpec, "-18")
      toks.head shouldBe Token(TokenKind.Number, "-18", 0)
    }
  }

  describe("Parser") {
    it("parses a point without a label") {
      val result = Parser.parse(grammar, "point(1, 2) tags[a, b, c]")
      result shouldBe a[Right[?, ?]]
      val Right(Cst.Node("Point", List(_, _, Cst.Node("Opt", Nil), Cst.Node("List", tags)))) = result: @unchecked
      tags should have size 3
    }

    it("parses a point with a label") {
      val result = Parser.parse(grammar, "point(1, 2) as origin tags[a]")
      val Right(Cst.Node("Point", List(_, _, Cst.Node("Opt", List(Cst.Node("Label", _))), _))) = result: @unchecked
      succeed
    }

    it("fails on malformed input rather than silently misparsing") {
      Parser.parse(grammar, "point(1, 2") shouldBe a[Left[?, ?]]
    }
  }

  describe("Printer") {
    it("round-trips print(parse(text)) == text for a representative sample") {
      val samples = List(
        "point(1, 2) tags[a, b, c]",
        "point(-5, 10) as origin tags[a]"
      )
      for sample <- samples do
        val cst = Parser.parse(grammar, sample).getOrElse(fail(s"parse failed for: $sample"))
        val printed = Printer.print(printTable, cst)
        printed shouldBe sample
    }
  }

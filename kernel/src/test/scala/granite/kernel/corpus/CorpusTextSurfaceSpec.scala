package granite.kernel.corpus

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class CorpusTextSurfaceSpec extends AnyFunSpec with Matchers:

  private val sample = CorpusTable(
    version = "corpus-demo-rev1",
    rows = List(
      CorpusRow("productName", "en", "Product name"),
      CorpusRow("productName", "fr", "Nom du produit"),
      CorpusRow("h225", "de", "Flüssigkeit und Dampf leicht entzündbar."),
      CorpusRow("h225", "es", "Dice \"cuidado\" y contiene una barra invertida \\ literal.")
    )
  )

  describe("CorpusTextSurface") {
    it("round-trips a corpus table losslessly: parse(print(x)) == x") {
      val bytes = CorpusTextSurface.print(sample)
      CorpusTextSurface.parse(bytes) shouldBe Right(sample)
    }

    it("is idempotent under a second round trip") {
      val printedOnce = CorpusTextSurface.print(sample)
      val reparsed = CorpusTextSurface.parse(printedOnce).toOption.get
      val printedTwice = CorpusTextSurface.print(reparsed)
      new String(printedOnce, "UTF-8") shouldBe new String(printedTwice, "UTF-8")
    }

    it("parses a hand-written .corpus text sample directly") {
      val text =
        """version "demo-rev1"
          |
          |# a decorative comment, discarded as trivia
          |greeting en "Hello"
          |greeting fr "Bonjour"
          |""".stripMargin
      CorpusTextSurface.parse(text.getBytes("UTF-8")) shouldBe Right(
        CorpusTable("demo-rev1", List(CorpusRow("greeting", "en", "Hello"), CorpusRow("greeting", "fr", "Bonjour")))
      )
    }

    it("fails to parse malformed input rather than silently misparsing") {
      CorpusTextSurface.parse("not a valid corpus missing the version header".getBytes("UTF-8")) shouldBe a[Left[?, ?]]
    }
  }

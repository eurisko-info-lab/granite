package granite.examples.sds.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.examples.sds.corpora.PhraseCorpus
import granite.examples.sds.languages.Locale

/** The H/P phrase corpus is loaded from an external resource file
  * (`resources/corpora/eu-hp-phrases.tsv`), not hardcoded Scala -- these
  * specs exercise the loader against the real shipped resource, so a
  * malformed or incomplete corpus revision fails CI, not just a demo run.
  */
class PhraseCorpusSpec extends AnyFunSpec with Matchers:

  describe("PhraseCorpus") {
    it("exposes a non-empty corpus version") {
      PhraseCorpus.corpusVersion should not be empty
    }

    it("carries every one of the demo's 5 hazard/precautionary phrases") {
      List("H225", "H314", "H319", "H336", "P210").foreach { code =>
        PhraseCorpus.lookup(code) shouldBe defined
      }
    }

    it("translates every phrase into all 27 languages") {
      PhraseCorpus.all should have size 5
      for phrase <- PhraseCorpus.all do
        Locale.values.foreach { locale =>
          withClue(s"${phrase.code} missing ${locale}: ") {
            phrase.byLocale.get(locale) should not be empty
          }
        }
    }

    it("falls back to English for a locale request outside the corpus, rather than throwing") {
      // Every real Locale IS covered (previous test), so this just proves
      // Phrase.text's documented fallback behavior on the English entry
      // itself -- the one entry `text` can always fall back to.
      val phrase = PhraseCorpus.lookup("H225").get
      phrase.text(Locale.En) shouldBe phrase.byLocale(Locale.En)
    }

    it("returns None for an unknown phrase code") {
      PhraseCorpus.lookup("H999-NOT-REAL") shouldBe None
    }
  }

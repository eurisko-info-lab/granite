package granite.examples.sds.corpora

import granite.examples.sds.languages.Locale
import granite.kernel.corpus.CorpusTextSurface
import scala.util.Using

/** A regulated H/P phrase, translated into every language the corpus
  * carries. `text` falls back to English for a locale the corpus doesn't
  * (yet) cover -- e.g. a phrase added in a corpus revision before every
  * language's translation has landed.
  */
final case class Phrase(code: String, byLocale: Map[Locale, String]):
  def text(locale: Locale): String = byLocale.getOrElse(locale, byLocale(Locale.En))

/** The predefined H/P phrase corpus (PROMPT.md SS11, SS15): official hazard
  * and precautionary phrases that SDS sentences resolve from, rather than
  * free text.
  *
  * Modeled as an external, versioned data artifact --
  * `resources/corpora/eu-hp-phrases.corpus`, parsed through the shared
  * G(corpus) grammar (`granite.kernel.corpus`) -- not Scala code. The underlying
  * regulation (Regulation (EC) No 1272/2008, "CLP") is itself periodically
  * amended by an Adaptation to Technical Progress: a new ATP, a corrected
  * translation, or a newly covered language is a new revision of that
  * resource file, not an application change. `PhraseCorpus` and everything
  * downstream (`SdsRenderer`, which embeds a corpus content hash in every
  * `RenderRecord` for traceability) only ever depend on "whatever corpus is
  * currently loaded" -- upgrading to a newly published regulation revision
  * means swapping the resource file and bumping `corpusVersion`, never
  * touching this loader or its callers.
  */
object PhraseCorpus:
  private val resourcePath = "/corpora/eu-hp-phrases.corpus"

  private def parseLocale(s: String): Locale =
    try Locale.valueOf(s)
    catch case _: IllegalArgumentException => sys.error(s"eu-hp-phrases.corpus: unknown locale code '$s'")

  private final case class Loaded(corpusVersion: String, phrases: List[Phrase]):
    val byCode: Map[String, Phrase] = phrases.map(p => p.code -> p).toMap

  private lazy val loaded: Loaded =
    val bytes = Using.resource(getClass.getResourceAsStream(resourcePath))(_.readAllBytes())
    val table = CorpusTextSurface.parse(bytes).fold(err => sys.error(s"eu-hp-phrases.corpus: $err"), identity)

    val byCode = scala.collection.mutable.LinkedHashMap.empty[String, Map[Locale, String]]
    for row <- table.rows do
      val existing = byCode.getOrElse(row.key, Map.empty)
      byCode(row.key) = existing + (parseLocale(row.locale) -> row.text)

    Loaded(table.version, byCode.toList.map((code, byLocale) => Phrase(code, byLocale)))

  def corpusVersion: String = loaded.corpusVersion
  def all: List[Phrase] = loaded.phrases
  def lookup(code: String): Option[Phrase] = loaded.byCode.get(code)

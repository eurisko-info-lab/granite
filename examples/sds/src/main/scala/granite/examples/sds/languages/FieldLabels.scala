package granite.examples.sds.languages

import granite.kernel.corpus.CorpusTextSurface
import scala.util.Using

/** Human-readable, translatable labels for SDS field *names* -- e.g. the
  * field key `"environmentalHazards"` displays as "Environmental hazards" /
  * "Dangers pour l'environnement", not the raw camelCase identifier.
  *
  * A field's raw string key (the `Section.fields` map key, and the last
  * segment of its path, e.g. "/section/14/environmentalHazards") is a
  * stable, machine-readable identifier -- it must never change, since paths
  * and `ReportFieldSource.FromTree` references depend on it. The *label* is
  * a separate, purely-display concern.
  *
  * Field names are data, not compiled-in Scala strings -- modeled as an
  * external, versioned data artifact, `resources/corpora/field-labels.corpus`,
  * parsed through the shared G(corpus) grammar (`granite.kernel.corpus`,
  * the same generic engine `SdsTextSurface`/`MetaTextSurface` use for their
  * own formats), exactly like `PhraseCorpus`. One shared dictionary backs
  * every caller:
  * `SdsRenderer` (locale-aware HTML render) and `SdsProjection`
  * (Inspector/FormView) resolve a *tree* field's generic display label
  * through it, and `granite.kernel.reports.ReportFieldDef.name` (a report's
  * own field name -- which may be a real tree field key, e.g.
  * "productName", or a report-specific synthetic one, e.g. a hazmat
  * report's "chemicalName") resolves through this exact same dictionary --
  * see `SdsReportsApi`. A report is therefore free to introduce its own
  * field name and still get a real, translated label for it, without any
  * report hardcoding its own label strings.
  */
object FieldLabels:
  private val resourcePath = "/corpora/field-labels.corpus"

  private def parseLocale(s: String): Locale =
    try Locale.valueOf(s)
    catch case _: IllegalArgumentException => sys.error(s"field-labels.corpus: unknown locale code '$s'")

  private final case class Loaded(corpusVersion: String, byKey: Map[String, Map[Locale, String]])

  private lazy val loaded: Loaded =
    val bytes = Using.resource(getClass.getResourceAsStream(resourcePath))(_.readAllBytes())
    val table = CorpusTextSurface.parse(bytes).fold(err => sys.error(s"field-labels.corpus: $err"), identity)

    val byKey = scala.collection.mutable.LinkedHashMap.empty[String, Map[Locale, String]]
    for row <- table.rows do
      val existing = byKey.getOrElse(row.key, Map.empty)
      byKey(row.key) = existing + (parseLocale(row.locale) -> row.text)

    Loaded(table.version, byKey.toMap)

  def corpusVersion: String = loaded.corpusVersion

  /** Falls back to the requested locale's English entry if untranslated,
    * and to the raw key itself if the key isn't in the dictionary at all --
    * a missing label should never break the page, just look less polished.
    */
  def label(key: String, locale: Locale): String =
    loaded.byKey.get(key).flatMap(byLocale => byLocale.get(locale).orElse(byLocale.get(Locale.En))).getOrElse(key)

  /** Whether `key` has a real dictionary entry, as opposed to `label`
    * falling back to the raw key. Useful for coverage checks -- string
    * equality between a label and its key (e.g. "pH" -> "pH") doesn't
    * imply the key is undefined. */
  def contains(key: String): Boolean = loaded.byKey.contains(key)

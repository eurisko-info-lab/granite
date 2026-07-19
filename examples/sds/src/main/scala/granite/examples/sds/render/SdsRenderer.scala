package granite.examples.sds.render

import granite.examples.sds.languages.*
import granite.examples.sds.languages.given
import granite.examples.sds.corpora.PhraseCorpus
import granite.kernel.canonical.Hasher
import granite.kernel.reports.ChangeKind

/** A rendered artifact's provenance record (PROMPT.md SS20 "SDS rendering"
  * scenario): every render carries the hashes of everything that determined
  * its content, so a printed document can always be traced back to its
  * exact typed source, phrase corpus, template, and renderer version.
  */
final case class RenderRecord(documentHash: String, phraseCorpusHash: String, templateHash: String, rendererHash: String, html: String)

/** One resolved field, ready to print -- built once by `buildSections`, then
  * interpreted by the single `printHtml` step. Keeping this as real typed
  * data (rather than interleaving tree-walking and HTML string-building in
  * one pass, the way this file used to) means the merge-with-base logic
  * lives entirely in `buildSections`, and `printHtml` never needs to know
  * *why* a field has a given value or color, only how to lay out the fixed
  * shape every `RenderedSection` already has.
  */
private final case class RenderedField(label: String, value: String, changeKind: Option[ChangeKind])
private final case class RenderedSentence(phraseCode: String, text: String)
private final case class RenderedSection(number: Int, title: String, fields: List[RenderedField], sentences: List[RenderedSentence])

/** SDS_Rendered_PDF (PROMPT.md SS17), implemented here as an HTML rendering
  * surface (a true PDF backend is a drop-in replacement behind the same
  * interface). It is a rendering surface: lossy relative to the semantic
  * artifact, but it embeds the source document's own hash so the rendered
  * output stays traceable back to the exact typed source it came from.
  *
  * Confidentiality is enforced here, not in the semantic artifact: the
  * canonical Substance (and its hash) always carries the true composition;
  * `audience` only controls what this *rendering* prints for a confidential
  * ingredient (SS "keeping the composition secret" -- see languages.Audience).
  *
  * `base`, when given, renders a *merged* document instead of just `doc`'s
  * own sections: the union of `doc`'s and `base`'s sections/fields, with
  * `doc`'s own value winning wherever it has one -- the same real,
  * mechanically-detected `ChangeKind` classification (added/replaced/
  * inherited/deleted/unchanged) `SdsReportsApi`'s report-instance view
  * uses, not a second copy of that logic. Opt-in and off by default: the
  * default (no `base`) render is exactly what it always was -- only this
  * item's own real data, nothing invented -- because a real regulatory
  * document must not silently include a different substance's data with no
  * indication. Passing a `base` is an explicit, visibly-annotated preview
  * comparison, not a change to what an unqualified render means.
  */
object SdsRenderer:
  val templateHash: String = Hasher.sha256("template:eu-clp-v1".getBytes("UTF-8"))
  val rendererHash: String = Hasher.sha256("renderer:sds-html-v1".getBytes("UTF-8"))

  def render(doc: Substance, locale: Locale, audience: Audience = Audience.Public, base: Option[Substance] = None): RenderRecord =
    val corpusContent = PhraseCorpus.all
      .map(p => p.code + p.byLocale.toList.sortBy((loc, _) => loc.toString).map((loc, t) => loc.toString + t).mkString)
      .mkString("|")
    val phraseCorpusHash = Hasher.sha256((PhraseCorpus.corpusVersion + "|" + corpusContent).getBytes("UTF-8"))
    RenderRecord(Hasher.hashOf(doc), phraseCorpusHash, templateHash, rendererHash, renderHtml(doc, locale, audience, base))

  def renderHtml(doc: Substance, locale: Locale, audience: Audience = Audience.Public, base: Option[Substance] = None): String =
    val hash = Hasher.hashOf(doc)
    val name = fieldText(doc.sections.get(1).flatMap(_.fields.get("productName")), locale).getOrElse(doc.name)
    printHtml(name, hash, audience, buildSections(doc, base, locale, audience), showChanges = base.isDefined)

  // ---- build: typed data only, no HTML -- the merge/classify step ----

  private def buildSections(item: Substance, baseOpt: Option[Substance], locale: Locale, audience: Audience): List[RenderedSection] =
    val numbers = item.sections.keySet ++ baseOpt.map(_.sections.keySet).getOrElse(Set.empty)
    numbers.toList.sorted.map(buildSection(_, item, baseOpt, locale, audience))

  private def buildSection(num: Int, item: Substance, baseOpt: Option[Substance], locale: Locale, audience: Audience): RenderedSection =
    val itemSection = item.sections.get(num)
    val baseSection = baseOpt.flatMap(_.sections.get(num))
    val title = itemSection.orElse(baseSection).map(_.title).getOrElse(s"Section $num")
    val itemFields = itemSection.map(_.fields).getOrElse(Map.empty)
    val baseFields = baseSection.map(_.fields).getOrElse(Map.empty)
    val keys = (itemFields.keySet ++ baseFields.keySet).toList.sorted

    val fields = keys.map { k =>
      val itemV = itemFields.get(k)
      val baseV = baseFields.get(k)
      val resolved = itemV.orElse(baseV).get // safe: k came from the union, at least one side has it
      val changeKind = baseOpt.map(_ => ChangeKind.classify(itemV, baseV, itemSection.isDefined))
      RenderedField(FieldLabels.label(k, locale), renderField(resolved, locale, audience), changeKind)
    }

    val sentences = itemSection.orElse(baseSection).toList.flatMap(_.sentences).map { code =>
      RenderedSentence(code, PhraseCorpus.lookup(code).map(_.text(locale)).getOrElse(code))
    }

    RenderedSection(num, title, fields, sentences)

  // ---- print: one generic function driven entirely by RenderedSection's
  // fixed shape -- adding a new field never means touching this function.

  private def printHtml(name: String, hash: String, audience: Audience, sections: List[RenderedSection], showChanges: Boolean): String =
    val sb = new StringBuilder
    sb.append("<html><head><meta charset=\"utf-8\"><title>").append(escape(name)).append("</title>")
    if showChanges then sb.append(changeStyleBlock)
    sb.append("</head><body>")
    sb.append("<h1>").append(escape(name)).append("</h1>")
    sb.append("<p class=\"doc-hash\">document hash: ").append(hash).append(" (audience: ").append(audience).append(")</p>")
    if showChanges then
      sb.append("<p class=\"change-legend\">Compared against a base substance: ")
        .append("<span class=\"field-added\">added</span> ")
        .append("<span class=\"field-replaced\">replaced</span> ")
        .append("<span class=\"field-inherited\">inherited</span> ")
        .append("<span class=\"field-deleted\">deleted</span></p>")
    for section <- sections do
      sb.append("<section><h2>SECTION ").append(section.number).append(": ").append(escape(section.title)).append("</h2><ul>")
      for f <- section.fields do
        val liClass = f.changeKind.filterNot(_ == ChangeKind.Unchanged) match
          case Some(k) => s""" class="field-${k.toString.toLowerCase}""""
          case None    => ""
        sb.append(s"<li$liClass><b>").append(escape(f.label)).append("</b>: ").append(escape(f.value)).append("</li>")
      for s <- section.sentences do
        sb.append("<li>").append(s.phraseCode).append(": ").append(escape(s.text)).append("</li>")
      sb.append("</ul></section>")
    sb.append("</body></html>")
    sb.toString

  // A light, print-appropriate palette (this HTML is a standalone document
  // on a white background, not the Studio shell's dark theme) -- same four
  // ChangeKind classes ReportShapeView colors, so the two views agree on
  // what "added"/"replaced"/"inherited"/"deleted" mean, just restyled for print.
  private val changeStyleBlock: String =
    """<style>
      |.field-added, .field-replaced, .field-inherited, .field-deleted { padding: 2px 6px; border-left: 3px solid; }
      |.field-added { background: #eafaf1; color: #1e7e4f; border-left-color: #2fa96b; }
      |.field-replaced { background: #fff8e6; color: #8a6100; border-left-color: #f0ad4e; }
      |.field-inherited { background: #f4f4f5; color: #6b7280; border-left-color: #d1d5db; }
      |.field-deleted { background: #fdecec; color: #b02a2a; border-left-color: #e57373; }
      |.change-legend span { padding: 1px 6px; border-radius: 3px; font-size: 0.85em; margin-right: 4px; }
      |</style>""".stripMargin

  private def fieldText(f: Option[SdsField], locale: Locale): Option[String] = f.collect {
    case TextField(byLocale) => byLocale.get(locale).orElse(byLocale.values.headOption).getOrElse("")
  }

  private def renderField(f: SdsField, locale: Locale, audience: Audience): String = f match
    case TextField(byLocale) => byLocale.get(locale).orElse(byLocale.values.headOption).getOrElse("")
    case PhraseField(code)   => PhraseCorpus.lookup(code).map(_.text(locale)).getOrElse(code)
    case CompositionField(composition) => renderComposition(composition, audience)
    case QuantityField(q, method) =>
      val base = q match
        case Temperature(v, u, atP) =>
          s"$v deg${u.toString.take(1)}" + atP.map(p => s" at ${p.value} ${p.unit}").getOrElse("")
        case MassPerBodyMass(v, u) => s"$v $u"
        case Percentage(v)         => s"$v %"
      base + method.map(m => s" ($m)").getOrElse("")

  /** Redacts a composition per audience. Internal/Regulator audiences see
    * the exact truth (regulators are legally entitled to the real
    * composition even when the public SDS withholds it); Public rendering
    * falls back to a GHS range band for confidential ingredients, and to a
    * generic label when the ingredient's identity itself is undisclosed --
    * exactly how a Coca-Cola-style trade-secret formula's public label
    * reads "natural flavors" instead of naming the actual ingredients.
    */
  private def renderComposition(c: Composition, audience: Audience): String =
    c.ingredients.map { ing =>
      val redact = audience == Audience.Public && ing.share.confidential
      val label = if !redact || ing.disclosedName then ing.substance.name else "Proprietary ingredient"
      val pct =
        if !redact then f"${ing.share.exactPercent}%.2f%%"
        else
          val (lo, hi) = ComponentShare.bandFor(ing.share.exactPercent)
          s"$lo - $hi %"
      s"$label: $pct"
    }.mkString("; ")

  private def escape(s: String): String =
    s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

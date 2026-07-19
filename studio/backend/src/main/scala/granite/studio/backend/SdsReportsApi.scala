package granite.studio.backend

import cats.effect.IO
import org.http4s.HttpRoutes
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*

import granite.examples.sds.languages.{Substance, Locale, FieldLabels}
import granite.examples.sds.reports.SdsReports
import granite.kernel.reports.{ChangeKind, ReportDefinition, ReportFieldDef, ReportFieldSource}
import granite.studio.protocol.{WorkspaceEntry, ReportFieldDto, ReportSectionDto, ReportDefinitionShapeDto, ReportFieldValueDto, ReportSectionValueDto, ReportInstanceDto}

/** Report-definition routes (PROMPT.md SS11): lists and inspects report
  * *shapes* (granite.kernel.reports.ReportDefinition) -- SDS/EU-CLP and the
  * DOE hazmat data sheet -- as opposed to `SdsApi`'s workspace/inspect
  * routes, which are about a specific chemical's filled-in data. Kept as a
  * separate file/sibling to SdsApi.scala rather than folded into its
  * already-substantial `extra` block.
  *
  * `ReportFieldDef` carries no label of its own -- `f.name` resolves to a
  * real, translated label via the same external `FieldLabels` dictionary
  * the Inspector/Renderer use (see `FieldLabels`'s doc comment), so this
  * route accepts a `?locale=` query param exactly like `/api/render`.
  *
  * `GET .../reports/:reportId/:itemId` fills that shape for one specific
  * workspace item instead -- e.g. "Acetone Cleaning Solvent PRO" -- falling
  * back to `?base=` (default `"main"`, i.e. `Acetone.pure`) for any field
  * the item doesn't itself resolve, so the result is always a *full*
  * report, not just the item's changes. Each field is classified against
  * the base -- `"added"` (the item has a value the base doesn't),
  * `"replaced"` (both have a value, but different), `"inherited"` (the
  * base has a value, the item's own tree doesn't, but the item *does*
  * carry the containing section -- a real, present-but-partial section
  * simply falling back for this one field) or `"deleted"` (the base has a
  * value but the item's own tree doesn't carry the containing *section*
  * at all -- e.g. a composed mixture that only ever populates 3 of 16
  * sections by construction, so the whole topic is absent from this
  * item's own data, not merely one field within it) -- or `"unchanged"`.
  *
  * `"inherited"` vs `"deleted"` is a real, mechanically-detected
  * distinction (whether `item.sections` contains the field's own section
  * number at all), not just two names for the same gap: the object
  * language's change algebra has no per-field removal, so there is no way
  * to prove a specific *field* was ever intentionally removed -- but
  * whether the item's tree engages with the *section* at all is a fact we
  * can check directly, and one that matters (a partially-described
  * section vs. a topic the item never addresses). The classification
  * itself is `granite.kernel.reports.ChangeKind` -- shared with
  * `SdsRenderer`'s own merged-render support, not duplicated here.
  */
object SdsReportsApi:
  private val treePath = """^/section/(\d+)/(.+)$""".r

  private def resolveTreeValue(doc: Substance, path: String): Option[String] = path match
    case treePath(n, key) => doc.sections.get(n.toInt).flatMap(_.fields.get(key)).map(_.toString)
    case _                => None

  private def sectionExists(doc: Substance, path: String): Boolean = path match
    case treePath(n, _) => doc.sections.contains(n.toInt)
    case _               => false

  private def wireName(k: ChangeKind): String = k match
    case ChangeKind.Added      => "added"
    case ChangeKind.Replaced   => "replaced"
    case ChangeKind.Inherited  => "inherited"
    case ChangeKind.Deleted    => "deleted"
    case ChangeKind.Unchanged  => "unchanged"

  private def toFieldDto(f: ReportFieldDef, locale: Locale): ReportFieldDto = f.source match
    case ReportFieldSource.FromTree(path) => ReportFieldDto(f.name, FieldLabels.label(f.name, locale), "tree", Some(path), None)
    case ReportFieldSource.ReportOwn(v)   => ReportFieldDto(f.name, FieldLabels.label(f.name, locale), "own", None, Some(v))

  private def toDto(r: ReportDefinition[Substance], locale: Locale): ReportDefinitionShapeDto =
    ReportDefinitionShapeDto(r.id, r.name, r.version, r.sections.map(s => ReportSectionDto(s.number, s.title, s.fields.map(toFieldDto(_, locale)))))

  private def toFieldValueDto(f: ReportFieldDef, locale: Locale, item: Substance, base: Substance): ReportFieldValueDto = f.source match
    case ReportFieldSource.FromTree(path) =>
      val itemValue = resolveTreeValue(item, path)
      val baseValue = resolveTreeValue(base, path)
      val kind = ChangeKind.classify(itemValue, baseValue, sectionExists(item, path))
      ReportFieldValueDto(f.name, FieldLabels.label(f.name, locale), "tree", Some(path), itemValue.orElse(baseValue), wireName(kind))
    case ReportFieldSource.ReportOwn(v) =>
      ReportFieldValueDto(f.name, FieldLabels.label(f.name, locale), "own", None, Some(v), wireName(ChangeKind.Unchanged))

  private def toInstanceDto(r: ReportDefinition[Substance], itemId: String, item: Substance, baseId: String, base: Substance, locale: Locale): ReportInstanceDto =
    ReportInstanceDto(r.id, r.name, r.version, itemId, baseId,
      r.sections.map(s => ReportSectionValueDto(s.number, s.title, s.fields.map(toFieldValueDto(_, locale, item, base)))))

  private def parseLocale(s: Option[String]): Locale =
    s.flatMap(v => Locale.values.find(_.toString.toLowerCase == v.toLowerCase)).getOrElse(Locale.En)

  val routes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case GET -> Root / "api" / "sds" / "reports" =>
      Ok(SdsReports.all.map(r => WorkspaceEntry(r.id, r.name, "ReportDefinition")))

    case GET -> Root / "api" / "sds" / "reports" / reportId :? LocaleQueryParam(localeOpt) =>
      SdsReports.all.find(_.id == reportId) match
        case None    => NotFound(s"no such report definition: $reportId")
        case Some(r) => Ok(toDto(r, parseLocale(localeOpt)))

    case GET -> Root / "api" / "sds" / "reports" / reportId / itemId :? LocaleQueryParam(localeOpt) +& BaseQueryParam(baseOpt) =>
      val baseId = baseOpt.getOrElse("main")
      (SdsReports.all.find(_.id == reportId), SdsApi.substanceForBranch(itemId), SdsApi.substanceForBranch(baseId)) match
        case (None, _, _)               => NotFound(s"no such report definition: $reportId")
        case (_, None, _)               => NotFound(s"no such item: $itemId")
        case (_, _, None)               => NotFound(s"no such base item: $baseId")
        case (Some(r), Some(item), Some(base)) => Ok(toInstanceDto(r, itemId, item, baseId, base, parseLocale(localeOpt)))
  }

  private object LocaleQueryParam extends org.http4s.dsl.io.OptionalQueryParamDecoderMatcher[String]("locale")
  private object BaseQueryParam extends org.http4s.dsl.io.OptionalQueryParamDecoderMatcher[String]("base")

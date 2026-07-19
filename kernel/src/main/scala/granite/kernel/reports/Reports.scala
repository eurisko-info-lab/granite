package granite.kernel.reports

/** How a report field's value is sourced: either resolved from the object
  * language's own tree via the same string-path convention `Projection[L]`'s
  * `ObjectView`/`FieldView` already use (e.g. "/section/1/productName"), or a
  * fixed value the report defines itself with no tree backing at all (e.g.
  * incident-specific data no chemical definition would ever carry).
  */
enum ReportFieldSource:
  case FromTree(path: String)
  case ReportOwn(value: String)

/** `name` is also the key a caller resolves this field's *display label*
  * through -- e.g. `granite.examples.sds.languages.FieldLabels` for SDS --
  * rather than this record carrying its own hardcoded label. Field names
  * (and their translations) are data, not compiled-in strings: the same
  * external label dictionary backs both a report's own field names and the
  * generic Inspector/Renderer path over the raw tree, so a report is free
  * to introduce its own synthetic field name (e.g. a hazmat report's
  * "chemicalName" for what the tree calls "productName") and still resolve
  * a real, translated label for it.
  */
final case class ReportFieldDef(name: String, source: ReportFieldSource)
final case class ReportSectionDef(number: Int, title: String, fields: List[ReportFieldDef])

/** A report definition is a *shape* -- an ordered list of sections/fields
  * describing which fields come from language L's tree and which are the
  * report's own -- distinct from any single filled instance. SDS is one
  * instance of this over `Substance` (PROMPT.md SS11); a differently-shaped
  * report over the same tree (e.g. a hazardous-materials incident data
  * sheet) is another. Phantom-typed over L so a report definition can only
  * ever be paired with the matching language's `Projection[L]`, mirroring
  * how `Projection[L]` itself never actually stores an L value either.
  */
final case class ReportDefinition[L](id: String, name: String, version: String, sections: List[ReportSectionDef])

/** How one field of an item relates to the same field on a base/reference
  * object, when a report or rendering merges the two (item's own value,
  * falling back to the base's) instead of showing only the item's raw
  * changes. Generic over any resolved value type `A` (a stringified field
  * for a report-shape API, a real typed field value for an HTML/PDF
  * renderer that needs to keep resolving it) -- the classification itself
  * doesn't care what `A` is, only whether it's present and equal.
  *
  * `Inherited` and `Deleted` are a real, mechanically-detected distinction,
  * not two names for one gap: whether the item's tree engages with the
  * *containing structural container* (an SDS section, say) at all.
  * `Inherited` means the container is genuinely present on the item, just
  * missing this one field within it (a partial, present section falling
  * back). `Deleted` means the whole container is absent from the item's
  * own tree (e.g. a composed mixture that only ever populates 3 of 16
  * sections by construction) -- the whole topic, not just one field, is
  * absent from this item's own data.
  */
enum ChangeKind:
  case Added, Replaced, Inherited, Deleted, Unchanged

object ChangeKind:
  def classify[A](itemValue: Option[A], baseValue: Option[A], itemHasContainer: Boolean): ChangeKind = (itemValue, baseValue) match
    case (Some(_), None)                     => ChangeKind.Added
    case (Some(i), Some(b)) if i != b        => ChangeKind.Replaced
    case (None, Some(_)) if itemHasContainer => ChangeKind.Inherited
    case (None, Some(_))                     => ChangeKind.Deleted
    case _                                    => ChangeKind.Unchanged

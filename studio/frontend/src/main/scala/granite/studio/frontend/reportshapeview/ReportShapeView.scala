package granite.studio.frontend.reportshapeview

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.protocol.ReportInstanceDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** Shows a report definition *filled* for the currently selected item (e.g.
  * "Acetone Cleaning Solvent PRO") -- every section/field populated, falling
  * back to Acetone (`main`) for whatever the item doesn't itself define, so
  * this is always a full report rather than a diff-only list of changes.
  * The underlying data is always the full merge; the "Show changes" toggle
  * only controls whether that merge is *colored* -- switching it off shows
  * the identical full report in plain text, for a clean read with no diff
  * chrome.
  *
  * When shown, each field is colored by how it relates to the base:
  * green/`.field-added` (a value the item has and the base doesn't),
  * amber/`.field-replaced` (both have one, but different), muted-grey/
  * `.field-inherited` (base has one, the item's own tree doesn't, but the
  * item's tree *does* carry the containing section -- a present-but-partial
  * section falling back for this one field), or red/`.field-deleted` (base
  * has one but the item's tree doesn't carry the containing *section* at
  * all -- the whole topic is absent from this item's own data, not merely
  * one field within it). A flat, non-drilling panel (unlike Inspector's
  * tree+form drill-down), since a report has no navigable children.
  */
object ReportShapeView:
  private def rowCls(changeKind: String): Mod[HtmlElement] = changeKind match
    case "added"      => cls("field-added")
    case "replaced"   => cls("field-replaced")
    case "inherited"  => cls("field-inherited")
    case "deleted"    => cls("field-deleted")
    case _            => emptyMod

  def apply(reportId: Signal[String], itemId: Signal[String], apiBase: String = "/api/sds"): Element =
    val viewVar = Var[Option[ReportInstanceDto]](None)
    val showChanges = Var(true)

    def load(id: String, item: String): Unit =
      Http.getJson[ReportInstanceDto](s"$apiBase/reports/$id/$item").onComplete {
        case Success(v) => viewVar.set(Some(v))
        case Failure(_) => viewVar.set(None)
      }

    div(
      reportId.combineWith(itemId) --> { (id, item) => load(id, item) },
      label(
        cls("changes-toggle"),
        input(typ("checkbox"), checked <-- showChanges.signal, onClick.mapToChecked --> showChanges),
        " Show changes (added / replaced / inherited / deleted)"
      ),
      children <-- viewVar.signal.combineWith(showChanges.signal).map { (view, show) =>
        view match
          case None => List(p("Select a report definition."))
          case Some(r) =>
            h3(s"${r.name} (v${r.version}) — ${r.itemId}") :: r.sections.map { s =>
              div(
                h4(s"${s.number}. ${s.title}"),
                table(
                  tbody(
                    s.fields.map { f =>
                      tr(
                        if show then rowCls(f.changeKind) else emptyMod,
                        td(
                          b(f.label),
                          if show && f.changeKind != "unchanged" then span(cls("field-change-label"), s" ${f.changeKind}") else emptyNode
                        ),
                        td(f.value.getOrElse(""))
                      )
                    }
                  )
                )
              )
            }
      }
    )

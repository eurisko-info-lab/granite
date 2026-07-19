package granite.studio.frontend.explorer

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.protocol.WorkspaceEntry
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** The workspace browser / artifact explorer (PROMPT.md SS10): a searchable
  * root listing two kinds of entries -- this pack's own tree-of-data
  * instances (grouped by `WorkspaceEntry.category` when the pack defines
  * one, e.g. Law/Core's "Codes"/"Regulations"/"Acts" -- a flat, single
  * "Items" group otherwise, e.g. SDS/PKI) -- and report definitions
  * (shapes over that same tree, e.g. the SDS/EU-CLP report or the DOE
  * hazmat data sheet -- see `granite.kernel.reports.ReportDefinition`).
  * Selecting an item drives the existing Inspector; selecting a report
  * definition shows its shape via `ReportShapeView` instead (wired in
  * Shell.scala). The two selections are mutually exclusive.
  */
object Explorer:
  private def iconFor(kind: String): String = kind match
    case "Substance"        => "⚗️" // a flask, for SDS substances
    case "Certificate"      => "📜" // a scroll, for PKI certificates
    case "Registry"         => "📁" // a folder, for the PKI registry
    case "ReportDefinition" => "🧾" // a receipt, for report definitions
    case "Statute"          => "⚖️" // scales, for Law/Core statutes
    case _                  => "📄"

  private def matches(e: WorkspaceEntry, query: String): Boolean =
    query.isBlank || e.name.toLowerCase.contains(query.trim.toLowerCase)

  /** Groups by `category` when the pack provides one for every entry;
    * otherwise a single flat "Items" group, preserving today's behavior
    * for packs (SDS, PKI) that have no use for categories.
    */
  private def groupedByCategory(entries: List[WorkspaceEntry]): List[(String, List[WorkspaceEntry])] =
    if entries.forall(_.category.isEmpty) then List("Items" -> entries)
    else entries.groupBy(_.category.getOrElse("Other")).toList.sortBy(_._1)

  def apply(selectedItem: Var[String], selectedReport: Var[Option[String]] = Var(None), apiBase: String = "/api"): Element =
    val itemsVar = Var[List[WorkspaceEntry]](Nil)
    val reportsVar = Var[List[WorkspaceEntry]](Nil)
    val searchVar = Var("")

    def entryRow(e: WorkspaceEntry, isSelected: Signal[Boolean], onSelect: () => Unit): Element =
      div(
        cls("item"),
        cls.toggle("selected") <-- isSelected,
        span(cls("item-icon"), iconFor(e.kind)),
        span(e.name),
        onClick --> (_ => onSelect())
      )

    div(
      onMountCallback { _ =>
        Http.getJson[List[WorkspaceEntry]](s"$apiBase/workspace").foreach(itemsVar.set(_))
        // A pack with no report definitions yet (e.g. PKI) 404s here --
        // that's fine, it just yields an empty "Report definitions" section.
        Http.getJson[List[WorkspaceEntry]](s"$apiBase/reports").onComplete {
          case Success(rs) => reportsVar.set(rs)
          case Failure(_)  => reportsVar.set(Nil)
        }
      },
      h3("Explorer"),
      input(
        placeholder("Search..."),
        controlled(value <-- searchVar.signal, onInput.mapToValue --> searchVar)
      ),
      children <-- itemsVar.signal.combineWith(searchVar.signal).map { (entries, q) =>
        groupedByCategory(entries.filter(matches(_, q))).flatMap { (category, es) =>
          h4(category) :: es.map { e =>
            entryRow(
              e,
              selectedItem.signal.combineWith(selectedReport.signal).map((sel, rep) => rep.isEmpty && sel == e.id),
              () => { selectedReport.set(None); selectedItem.set(e.id) }
            )
          }
        }
      },
      h4("Report definitions"),
      children <-- reportsVar.signal.combineWith(searchVar.signal).map { (entries, q) =>
        entries.filter(matches(_, q)).map { e =>
          entryRow(e, selectedReport.signal.map(_.contains(e.id)), () => selectedReport.set(Some(e.id)))
        }
      }
    )

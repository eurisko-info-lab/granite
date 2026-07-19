package granite.studio.frontend.timetravelview

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.protocol.LawAsOfDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** Law/Core's flagship panel (PROMPT.md SS6): pick a date, see the selected
  * statute exactly as it stood then, via the real `repo.reconstructAsOf`
  * reconstruction -- not a diff-only view. `findings` are that
  * reconstructed version's own validation results (`CitationJudgment`), so
  * a dangling cross-reference that only exists *after* a later repeal
  * shows up exactly when it would in reality, not before.
  */
object TimeTravelView:
  def apply(selectedItem: Var[String], apiBase: String = "/api/law"): Element =
    val dateVar = Var("2020-01-01")
    val resultVar = Var[Option[LawAsOfDto]](None)

    def load(item: String, date: String): Unit =
      if date.nonEmpty then
        Http.getJson[LawAsOfDto](s"$apiBase/asof/$item?date=${date}T00:00:00Z").onComplete {
          case Success(r) => resultVar.set(Some(r))
          case Failure(_) => resultVar.set(None)
        }

    div(
      selectedItem.signal.combineWith(dateVar.signal) --> { (item, date) => load(item, date) },
      h3("Time Travel"),
      div(
        cls("panel-row"),
        span("As of: "),
        input(typ("date"), controlled(value <-- dateVar.signal, onInput.mapToValue --> dateVar))
      ),
      child <-- resultVar.signal.map {
        case None => p("Select a statute and a date.")
        case Some(r) =>
          div(
            h4(s"${r.name} — as of ${r.asOfDate}"),
            if r.findings.isEmpty then p("No judgment findings for this reconstructed version.")
            else div(r.findings.map(f => div(cls(s"finding-${f.severity.toLowerCase}"), s"[${f.severity}] ${f.path}: ${f.message}"))),
            table(
              tbody(
                r.sections.map(s => tr(td(b(s"Section ${s.number}"), " ", s.heading), td(s.text)))
              )
            )
          )
      }
    )

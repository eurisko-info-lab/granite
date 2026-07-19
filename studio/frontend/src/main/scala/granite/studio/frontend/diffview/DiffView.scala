package granite.studio.frontend.diffview

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.frontend.branchpicker.BranchPicker
import granite.studio.protocol.DiffResultDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** Semantic diff viewer (PROMPT.md SS10, SS13): a real per-path diff
  * between any two branches, computed by `sdsChangeAlgebra.diff` on the
  * server -- not two fixed fields off one hardcoded tutorial run.
  */
object DiffView:
  def apply(): Element =
    val fromBranchVar = Var("main")
    val toBranchVar = Var("acetone-industrial")
    val diffVar = Var[Option[DiffResultDto]](None)

    div(
      h3("Diff"),
      div(cls("panel-row"), "From: ", BranchPicker(fromBranchVar), " To: ", BranchPicker(toBranchVar)),
      fromBranchVar.signal.combineWith(toBranchVar.signal) --> { (from, to) =>
        Http.getJson[DiffResultDto](s"/api/sds/diff?from=$from&to=$to").onComplete {
          case Success(d) => diffVar.set(Some(d))
          case Failure(_) => diffVar.set(None)
        }
      },
      child <-- diffVar.signal.map {
        case None => p("No diff available.")
        case Some(d) if d.entries.isEmpty => p("No differences between these branches.")
        case Some(d) =>
          table(
            tbody(
              tr(td("path"), td("before"), td("after")),
              d.entries.map(e => tr(td(e.path), td(e.before.getOrElse("(unset)")), td(e.after.getOrElse("(unset)"))))
            )
          )
      }
    )

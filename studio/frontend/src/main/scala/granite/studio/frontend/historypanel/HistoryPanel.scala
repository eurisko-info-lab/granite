package granite.studio.frontend.historypanel

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.frontend.branchpicker.BranchPicker
import granite.studio.protocol.PatchDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** History browser (PROMPT.md SS10): the real patch history of a chosen
  * branch, from `SdsWorkspace.repo` -- not a fixed narrative over one
  * hardcoded tutorial run.
  */
object HistoryPanel:
  def apply(): Element =
    val branchVar = Var("acetone-industrial")
    val patchesVar = Var[List[PatchDto]](Nil)

    div(
      h3("History"),
      BranchPicker(branchVar),
      branchVar.signal --> { branch =>
        Http.getJson[List[PatchDto]](s"/api/sds/history/$branch").onComplete {
          case Success(ps) => patchesVar.set(ps)
          case Failure(_)  => patchesVar.set(Nil)
        }
      },
      children <-- patchesVar.signal.map {
        case Nil => List(p("No patches on this branch."))
        case patches => patches.map { p =>
          div(
            cls("panel-row"),
            b(p.message), " (", p.trustLevel, " by ", p.author, ", ", p.createdAt, ")",
            ul(p.changedPaths.map(path => li(path)))
          )
        }
      }
    )

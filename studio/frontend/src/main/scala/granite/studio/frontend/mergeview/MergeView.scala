package granite.studio.frontend.mergeview

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.frontend.branchpicker.BranchPicker
import granite.studio.protocol.MergeResultDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** Semantic merge/conflict viewer (PROMPT.md SS6, SS10, SS13): a real
  * 3-way merge (against the shared `main` ancestor) between any two
  * branches, via `repo/merge.Merge` on the server -- typed semantic
  * conflicts, not opaque line diffs.
  */
object MergeView:
  def apply(): Element =
    val oursBranchVar = Var("acetone-industrial")
    val theirsBranchVar = Var("secret-blend-degreaser")
    val resultVar = Var[Option[MergeResultDto]](None)

    div(
      h3("Merge"),
      div(cls("panel-row"), "Ours: ", BranchPicker(oursBranchVar), " Theirs: ", BranchPicker(theirsBranchVar)),
      oursBranchVar.signal.combineWith(theirsBranchVar.signal) --> { (ours, theirs) =>
        Http.getJson[MergeResultDto](s"/api/sds/merge?ours=$ours&theirs=$theirs").onComplete {
          case Success(r) => resultVar.set(Some(r))
          case Failure(_) => resultVar.set(None)
        }
      },
      child <-- resultVar.signal.map {
        case None => p("No merge result available.")
        case Some(r) if !r.conflicted =>
          div(
            p("No conflicts -- all changes commuted."),
            r.effectiveProductNameAfterMerge
              .map(name => p("Effective product name after merge: ", b(name)))
              .getOrElse(emptyNode)
          )
        case Some(r) =>
          div(r.conflicts.map(c => div(cls("finding-error"), s"semantic conflict at ${c.path} (ours: ${c.oursPatchIds.mkString(", ")}; theirs: ${c.theirsPatchIds.mkString(", ")})")))
      }
    )

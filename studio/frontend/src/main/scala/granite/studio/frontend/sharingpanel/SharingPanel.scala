package granite.studio.frontend.sharingpanel

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.protocol.SdsTutorialReportDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** Sharing / chain panel (PROMPT.md SS7, SS10): publishes the Acetone
  * tutorial's certified revision through the sharing ledger and shows the
  * resulting chain reference. Driving this button runs SS12's full 15-step
  * flow against the real repo/sharing code on the server.
  */
object SharingPanel:
  def apply(report: Var[Option[SdsTutorialReportDto]]): Element =
    val statusVar = Var("idle")

    div(
      h3("Sharing / publication"),
      p("Runs the Acetone tutorial end-to-end: base substance, industrial shadow, rebase, conflict, publish, and branch-from-chain."),
      button(
        "Run Acetone tutorial + publish",
        onClick --> { _ =>
          statusVar.set("running...")
          Http.getJson[SdsTutorialReportDto]("/api/tutorial/run").onComplete {
            case Success(r) => report.set(Some(r)); statusVar.set("done")
            case Failure(e) => statusVar.set(s"failed: ${e.getMessage}")
          }
        }
      ),
      p(child.text <-- statusVar.signal),
      child <-- report.signal.map {
        case None => emptyNode
        case Some(r) =>
          div(
            p(s"branch head: ${r.chainBranchHead}"),
            p(s"artifact hash: ${r.chainArtifactHash}"),
            p(s"chain block index: ${r.chainBlockIndex}"),
            p(s"ledger valid: ${r.ledgerValid}"),
            p(s"branched from chain reference: ${r.branchedBlockFound}")
          )
      }
    )

package granite.studio.frontend.pkipanel

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.protocol.PkiTutorialReportDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** Drives the PKI tutorial end-to-end (issue root/intermediate/leaf, chain
  * validation, revoke, tamper, publish trust anchor) against the PKI
  * language pack -- the PKI counterpart of SharingPanel/AcetoneTutorial.
  */
object PkiTutorialPanel:
  def apply(): Element =
    val statusVar = Var("idle")
    val reportVar = Var[Option[PkiTutorialReportDto]](None)

    div(
      h3("PKI tutorial"),
      p("Issues a root -> intermediate -> leaf certificate hierarchy, validates the chain, revokes a leaf, tampers with a signature, and publishes the root as a trust anchor to the sharing ledger."),
      button(
        "Run PKI tutorial",
        onClick --> { _ =>
          statusVar.set("running...")
          Http.getJson[PkiTutorialReportDto]("/api/pki/tutorial/run").onComplete {
            case Success(r) => reportVar.set(Some(r)); statusVar.set("done")
            case Failure(e) => statusVar.set(s"failed: ${e.getMessage}")
          }
        }
      ),
      p(child.text <-- statusVar.signal),
      child <-- reportVar.signal.map {
        case None => emptyNode
        case Some(r) =>
          div(
            p(s"issued serials: ${r.issuedSerials.mkString(", ")}"),
            p(s"validation before revoke: ${if r.validationBeforeRevoke.isEmpty then "all valid" else r.validationBeforeRevoke.mkString("; ")}"),
            p(s"validation after revoking the leaf: ${r.validationAfterRevoke.mkString("; ")}"),
            p(s"validation after tampering with the intermediate's signature: ${r.validationAfterTamper.mkString("; ")}"),
            p(s"trust anchor published: branch=${r.trustAnchorBranchHead}, block=${r.trustAnchorBlockIndex}, ledger valid=${r.ledgerValid}")
          )
      }
    )

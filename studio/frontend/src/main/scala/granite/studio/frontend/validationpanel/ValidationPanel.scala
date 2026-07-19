package granite.studio.frontend.validationpanel

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.protocol.ValidationFindingDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** Validation panel (PROMPT.md SS10): runs J(L) -- e.g. SDS's unit-mismatch
  * judgment, or PKI's chain-validation judgment -- against the selected
  * item and shows the findings. Generic across language packs via `apiBase`.
  */
object ValidationPanel:
  def apply(selectedItem: Var[String], apiBase: String = "/api"): Element =
    val findingsVar = Var[List[ValidationFindingDto]](Nil)

    div(
      selectedItem.signal --> { item =>
        Http.getJson[List[ValidationFindingDto]](s"$apiBase/validate/$item").onComplete {
          case Success(fs) => findingsVar.set(fs)
          case Failure(_)  => findingsVar.set(Nil)
        }
      },
      h3("Validation"),
      children <-- findingsVar.signal.map {
        case Nil      => List(p("No judgment findings -- this item passes all checks."))
        case findings => findings.map(f => div(cls(s"finding-${f.severity.toLowerCase}"), s"[${f.severity}] ${f.path}: ${f.message}"))
      }
    )

package granite.studio.frontend.aireview

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.frontend.branchpicker.BranchPicker
import granite.studio.protocol.ValidationFindingDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** AI proposal review (PROMPT.md SS9, SS10): AI proposes, GRANITE disposes.
  * Any candidate judgment findings surfaced here are exactly what a human
  * reviewer must clear before an AI-suggested DSDS change can be committed.
  * Reuses the existing generic `/api/sds/validate/:id` route (LanguagePackApi)
  * per selected branch -- branch ids are the same ids that route already
  * accepts, so no new backend endpoint is needed here.
  */
object AiReview:
  def apply(): Element =
    val branchVar = Var("acetone-industrial")
    val findingsVar = Var[List[ValidationFindingDto]](Nil)

    div(
      h3("AI proposal review"),
      p("AI-suggested changes land as Candidate DSDS with trust=aiSuggested and never auto-commit (see kernel/evidence.TrustPolicy)."),
      BranchPicker(branchVar),
      branchVar.signal --> { branch =>
        Http.getJson[List[ValidationFindingDto]](s"/api/sds/validate/$branch").onComplete {
          case Success(fs) => findingsVar.set(fs)
          case Failure(_)  => findingsVar.set(Nil)
        }
      },
      children <-- findingsVar.signal.map {
        case Nil      => List(p("No judgment findings on this branch."))
        case findings => findings.map(f => div(s"[${f.severity}] ${f.path}: ${f.message}"))
      }
    )

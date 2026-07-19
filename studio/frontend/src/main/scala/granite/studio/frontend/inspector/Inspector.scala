package granite.studio.frontend.inspector

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.frontend.treeview.TreeView
import granite.studio.frontend.formview.FormView
import granite.studio.protocol.ObjectViewDto
import scala.concurrent.ExecutionContext.Implicits.global
import scala.util.{Success, Failure}

/** Artifact inspector (PROMPT.md SS10): asks the active language pack (via
  * the backend's Projection-backed endpoint at `apiBase`) what the selected
  * object is, at the selected path -- composing the tree and form
  * projections. Works for any language pack exposing the same
  * workspace/inspect/validate contract (SDS/Core, PKI/Core, ...).
  */
object Inspector:
  def apply(selectedItem: Var[String], path: Var[String], apiBase: String = "/api"): Element =
    val viewVar = Var[Option[ObjectViewDto]](None)
    val rootLabelVar = Var[Option[String]](None)

    def load(item: String, p: String): Unit =
      Http.getJson[ObjectViewDto](s"$apiBase/inspect/$item?path=$p").onComplete {
        case Success(v) =>
          viewVar.set(Some(v))
          if p == "/" then rootLabelVar.set(Some(v.label))
        case Failure(_) => viewVar.set(None)
      }

    div(
      selectedItem.signal.combineWith(path.signal) --> { case (item, p) => load(item, p) },
      div(cls("panel-row"),
        div(cls("tree-col"), TreeView(viewVar.signal, path, rootLabelVar.signal)),
        div(cls("form-col"), FormView(viewVar.signal))
      )
    )

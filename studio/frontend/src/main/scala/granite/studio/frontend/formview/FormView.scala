package granite.studio.frontend.formview

import com.raquo.laminar.api.L.*
import granite.studio.protocol.ObjectViewDto

/** Form inspector (PROMPT.md SS10): shows an object's editable fields and
  * the operations valid at this path. The UI never mutates artifacts
  * directly -- these fields are read-only previews of what a DL edit would
  * target; wiring "commit" is the natural next step once SDS/UI needs to
  * emit real DSDS terms back to the server.
  */
object FormView:
  def apply(view: Signal[Option[ObjectViewDto]]): Element =
    div(
      children <-- view.map {
        case None => List(p("Select an item in the explorer."))
        case Some(v) =>
          List(
            h3(s"${v.kind}: ${v.label}"),
            table(
              tbody(
                v.fields.map { f =>
                  tr(td(b(f.name)), td(f.value), td(if f.editable then "editable" else "read-only"))
                }
              )
            ),
            h4("Valid operations here"),
            ul(v.operations.map(o => li(b(o.name), " -- ", o.description)))
          )
      }
    )

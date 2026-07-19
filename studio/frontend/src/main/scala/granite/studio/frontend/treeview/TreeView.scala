package granite.studio.frontend.treeview

import com.raquo.laminar.api.L.*
import granite.studio.protocol.ObjectViewDto

/** Tree projection (PROMPT.md SS10): renders an object's children as
  * navigable nodes, and a breadcrumb back to the root. The breadcrumb
  * shows the root object's own label (e.g. a statute's name, a
  * substance's name) rather than the generic word "root" -- that generic
  * tree/filesystem term reads oddly for e.g. a Law/Core statute, which
  * isn't naturally described as having a "root" at all.
  */
object TreeView:
  def apply(view: Signal[Option[ObjectViewDto]], path: Var[String], rootLabel: Signal[Option[String]] = Val(None)): Element =
    div(
      div(
        cls("breadcrumb"),
        a(child.text <-- rootLabel.map(_.getOrElse("root")), href := "#", onClick.preventDefault --> (_ => path.set("/")))
      ),
      children <-- view.map {
        case None => Nil
        case Some(v) =>
          v.children.map { childPath =>
            div(
              cls("item"),
              childPath,
              onClick --> (_ => path.set(childPath))
            )
          }
      }
    )

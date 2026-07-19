package granite.studio.frontend.branchpicker

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.protocol.BranchDto
import scala.concurrent.ExecutionContext.Implicits.global

/** A `<select>` of every real, repo-backed branch (PROMPT.md SS10) --
  * shared by History/Diff/Merge/AI-review so branch-fetching logic isn't
  * duplicated per panel (Diff and Merge each need two of these).
  */
object BranchPicker:
  def apply(selected: Var[String], apiBase: String = "/api/sds"): Element =
    val branchesVar = Var[List[BranchDto]](Nil)

    select(
      onMountCallback { _ =>
        Http.getJson[List[BranchDto]](s"$apiBase/branches").foreach(branchesVar.set(_))
      },
      children <-- branchesVar.signal.map(_.map(b => option(value := b.name, b.name))),
      // Setting `value` before any <option> exists is a silent no-op in the
      // browser, so binding it off `selected.signal` alone would leave the
      // visible selection stuck on whichever option the browser defaulted
      // to once the list populates. Combining with `branchesVar.signal`
      // re-applies `value` right after the real <option>s land in the DOM.
      controlled(
        value <-- branchesVar.signal.combineWith(selected.signal).map(_._2),
        onChange.mapToValue --> selected
      )
    )

package granite.examples.law.languages

import granite.kernel.projections.{Projection, ObjectView, FieldView, OperationView}

/** V(Law): the same "ask the language" doctrine `SdsProjection`/
  * `PkiProjection` already implement, over a `Statute` instead of a
  * `Substance`/`Registry` -- a third, independent proof GRANITE Studio's
  * generic panels aren't SDS-specific.
  */
object LawProjection extends Projection[Statute]:
  private val sectionPath = """^/section/(.+)$""".r

  def view(statute: Statute, path: String): Option[ObjectView] =
    path match
      case "" | "/" =>
        Some(ObjectView(
          kind = "Statute",
          label = statute.name,
          children = statute.sections.keys.toList.sorted.map(n => s"/section/$n"),
          fields = List(
            FieldView("name", "/name", statute.name, editable = false),
            FieldView("sectionCount", "/sectionCount", statute.sections.size.toString, editable = false)
          ),
          operations = List(OperationView("EnactSection", "Enact a new section"))
        ))
      case sectionPath(number) =>
        statute.sections.get(number).map { s =>
          ObjectView(
            kind = "StatuteSection",
            label = s"Section ${s.number}: ${s.heading}",
            children = Nil,
            fields = List(
              FieldView("heading", s"$path/heading", s.heading, editable = false),
              FieldView("text", s"$path/text", s.text, editable = false)
            ),
            operations = List(OperationView("AmendSection", "Amend this section"), OperationView("RepealSection", "Repeal this section"))
          )
        }
      case _ => None

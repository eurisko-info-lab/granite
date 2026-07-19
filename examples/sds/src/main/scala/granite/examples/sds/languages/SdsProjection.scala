package granite.examples.sds.languages

import granite.kernel.projections.{Projection, ObjectView, FieldView, OperationView}

/** V(SDS): answers "what is this object, what children does it expose, what
  * fields are editable, what operations are valid here" (PROMPT.md SS10),
  * so GRANITE Studio never needs a bespoke SDS screen.
  */
object SdsProjection extends Projection[Substance]:
  private val sectionPath = """^/section/(\d+)$""".r

  def view(doc: Substance, path: String): Option[ObjectView] =
    path match
      case "" | "/" =>
        Some(ObjectView(
          kind = "Substance",
          label = doc.name,
          children = doc.sections.keys.toList.sorted.map(n => s"/section/$n"),
          fields = List(
            FieldView(FieldLabels.label("name", Locale.En), "/name", doc.name, editable = false),
            FieldView(FieldLabels.label("cas", Locale.En), "/identity/cas", doc.identity.cas, editable = false),
            FieldView(FieldLabels.label("ec", Locale.En), "/identity/ec", doc.identity.ec, editable = false),
            FieldView(FieldLabels.label("formula", Locale.En), "/identity/formula", doc.identity.formula, editable = false),
            FieldView(FieldLabels.label("iupac", Locale.En), "/identity/iupac", doc.identity.iupac, editable = false),
            FieldView(FieldLabels.label("regime", Locale.En), "/classification/regime", doc.classification.regime, editable = false),
            FieldView(FieldLabels.label("signalWord", Locale.En), "/classification/signalWord", doc.classification.signalWord.toString, editable = false),
            FieldView(FieldLabels.label("pictograms", Locale.En), "/classification/pictograms", doc.classification.pictograms.mkString(", "), editable = false),
            FieldView(FieldLabels.label("hazards", Locale.En), "/classification/hazards", doc.classification.hazards.mkString(", "), editable = false),
            FieldView(FieldLabels.label("revision", Locale.En), "/revision", doc.revision.toString, editable = false),
            FieldView(FieldLabels.label("hasComposition", Locale.En), "/composition", doc.composition.isDefined.toString, editable = false)
          ),
          operations = List(OperationView("AddSection", "Add a new SDS section"))
        ))
      case sectionPath(n) =>
        doc.sections.get(n.toInt).map { s =>
          ObjectView(
            kind = "Section",
            label = s"${s.number} ${s.title}",
            children = Nil,
            fields = s.fields.toList.sortBy(_._1).map((k, v) => FieldView(FieldLabels.label(k, Locale.En), s"$path/$k", v.toString, editable = true)),
            operations = List(OperationView("SetField", "Edit a field"), OperationView("RemoveSection", "Remove this section"))
          )
        }
      case _ => None

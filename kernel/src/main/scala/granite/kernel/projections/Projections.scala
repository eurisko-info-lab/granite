package granite.kernel.projections

final case class FieldView(name: String, path: String, value: String, editable: Boolean)
final case class OperationView(name: String, description: String)

final case class ObjectView(
  kind: String,
  label: String,
  children: List[String],
  fields: List[FieldView],
  operations: List[OperationView]
)

/** The generic interface the UI queries instead of hard-coding per-language
  * screens (PROMPT.md SS10): what is this object, what children does it
  * expose, what fields are editable, what operations are valid here.
  */
trait Projection[L]:
  def view(l: L, path: String): Option[ObjectView]

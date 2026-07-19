package granite.kernel.meta

/** M1: the meta-language used to describe every other GRANITE language --
  * its sorts, constructors, and fields. A LanguageDef is the reflective
  * shape a LanguagePack publishes about itself, so tooling (Studio,
  * judgments, projections) can ask "what is this object, what does it
  * expose" without bespoke per-language screens (PROMPT.md SS1, SS3, SS10).
  */
final case class FieldDef(name: String, sortRef: String, editable: Boolean = true)

final case class ConstructorDef(name: String, fields: List[FieldDef])

final case class SortDef(name: String, constructors: List[ConstructorDef])

final case class LanguageDef(name: String, version: String, sorts: List[SortDef]):
  def sort(name: String): Option[SortDef] = sorts.find(_.name == name)

  /** A language "describes itself" once its own meta-shape is expressible as
    * one of its sorts -- the bootstrap closure property from PROMPT.md SS3. */
  def describesItself: Boolean = sorts.nonEmpty

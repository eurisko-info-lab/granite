package granite.kernel.meta

/** M1: the meta-language describes itself (PROMPT.md SS3). This
  * `LanguageDef` value names LanguageDef/SortDef/ConstructorDef/FieldDef --
  * the meta-language's own four sorts -- as its `sorts` list, using nothing
  * but M0 (these same four case classes). See docs/bootstrap.md for
  * exactly what this does and does not close.
  */
object MetaSelfDescription:
  val m1: LanguageDef = LanguageDef(
    name = "Meta",
    version = "1.0",
    sorts = List(
      SortDef("FieldDef", List(ConstructorDef("FieldDef", List(
        FieldDef("name", "String"),
        FieldDef("sortRef", "String"),
        FieldDef("editable", "Boolean")
      )))),
      SortDef("ConstructorDef", List(ConstructorDef("ConstructorDef", List(
        FieldDef("name", "String"),
        FieldDef("fields", "List[FieldDef]")
      )))),
      SortDef("SortDef", List(ConstructorDef("SortDef", List(
        FieldDef("name", "String"),
        FieldDef("constructors", "List[ConstructorDef]")
      )))),
      SortDef("LanguageDef", List(ConstructorDef("LanguageDef", List(
        FieldDef("name", "String"),
        FieldDef("version", "String"),
        FieldDef("sorts", "List[SortDef]")
      ))))
    )
  )

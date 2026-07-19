package granite.kernel.meta

import granite.kernel.grammar.engine.*

/** The inverse of MetaElaborator: LanguageDef -> Cst, printable via
  * MetaGrammar.printTable.
  */
object MetaReifier:
  def reifyLanguageDef(ld: LanguageDef): Cst =
    Cst.Node("LanguageDef", List(nameLeaf(ld.name), strLeaf(ld.version), listNode(ld.sorts.map(reifySortDef))))

  private def reifySortDef(s: SortDef): Cst =
    Cst.Node("SortDef", List(nameLeaf(s.name), listNode(s.constructors.map(reifyConstructorDef))))

  private def reifyConstructorDef(c: ConstructorDef): Cst =
    Cst.Node("ConstructorDef", List(nameLeaf(c.name), listNode(c.fields.map(reifyFieldDef))))

  private def reifyFieldDef(f: FieldDef): Cst =
    val readonlyMarker = if f.editable then Nil else List(Cst.Leaf(Token(TokenKind.Name, "readonly", 0)))
    Cst.Node("FieldDef", List(nameLeaf(f.name), strLeaf(f.sortRef), Cst.Node("Opt", readonlyMarker)))

  private def nameLeaf(s: String): Cst = Cst.Leaf(Token(TokenKind.Name, s, 0))
  private def strLeaf(s: String): Cst = Cst.Leaf(Token(TokenKind.Str, s, 0))
  private def listNode(items: List[Cst]): Cst = Cst.Node("List", items)

package granite.kernel.meta

import granite.kernel.grammar.engine.*

/** Elaborates a G1-parsed Cst into a typed LanguageDef -- the same
  * elaboration discipline as SDS's SdsElaborator, applied to the
  * meta-language's own four sorts.
  */
object MetaElaborator:
  def elaborateLanguageDef(cst: Cst): Either[String, LanguageDef] = cst match
    case Cst.Node("LanguageDef", List(nameLeaf, versionLeaf, Cst.Node("List", sortCsts))) =>
      sequence(sortCsts.map(elaborateSortDef)).map(sorts => LanguageDef(text(nameLeaf), text(versionLeaf), sorts))
    case other => Left(s"expected LanguageDef, got: $other")

  private def elaborateSortDef(cst: Cst): Either[String, SortDef] = cst match
    case Cst.Node("SortDef", List(nameLeaf, Cst.Node("List", ctorCsts))) =>
      sequence(ctorCsts.map(elaborateConstructorDef)).map(ctors => SortDef(text(nameLeaf), ctors))
    case other => Left(s"expected SortDef, got: $other")

  private def elaborateConstructorDef(cst: Cst): Either[String, ConstructorDef] = cst match
    case Cst.Node("ConstructorDef", List(nameLeaf, Cst.Node("List", fieldCsts))) =>
      sequence(fieldCsts.map(elaborateFieldDef)).map(fields => ConstructorDef(text(nameLeaf), fields))
    case other => Left(s"expected ConstructorDef, got: $other")

  private def elaborateFieldDef(cst: Cst): Either[String, FieldDef] = cst match
    case Cst.Node("FieldDef", List(nameLeaf, sortRefLeaf, Cst.Node("Opt", readonlyMarker))) =>
      Right(FieldDef(text(nameLeaf), text(sortRefLeaf), editable = readonlyMarker.isEmpty))
    case other => Left(s"expected FieldDef, got: $other")

  private def text(cst: Cst): String = cst match
    case Cst.Leaf(tok) => tok.text
    case other          => throw new IllegalArgumentException(s"expected a leaf token, got: $other")

  private def sequence[A](es: List[Either[String, A]]): Either[String, List[A]] =
    es.foldRight[Either[String, List[A]]](Right(Nil))((e, accE) => for a <- e; acc <- accE yield a :: acc)

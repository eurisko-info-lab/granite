package granite.kernel.corpus

import granite.kernel.grammar.engine.Cst

/** Elaborates a G(corpus)-parsed Cst into a typed CorpusTable -- the same
  * bootstrap-closure pattern `MetaElaborator`/`SdsElaborator` use for their
  * own grammars.
  */
object CorpusElaborator:
  def elaborate(cst: Cst): Either[String, CorpusTable] = cst match
    case Cst.Node("Table", List(Cst.Leaf(versionTok), Cst.Node("List", rowCsts))) =>
      val rows = rowCsts.collect {
        case Cst.Node("Row", List(Cst.Leaf(k), Cst.Leaf(l), Cst.Leaf(t))) => CorpusRow(k.text, l.text, t.text)
      }
      if rows.size == rowCsts.size then Right(CorpusTable(versionTok.text, rows))
      else Left(s"malformed row among ${rowCsts.size} parsed rows")
    case other => Left(s"expected Table, got: $other")

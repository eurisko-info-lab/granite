package granite.kernel.grammar.engine

enum PrintSeg:
  case Lit(text: String)
  case Space
  case Newline
  /** Print the child Cst at this position (recursively, via its own tag's rule, or as a leaf token). */
  case Field(index: Int)
  /** If the Opt child at this position is present, print `prefix` then its inner value; else print nothing. */
  case OptField(index: Int, prefix: String)
  /** Print a List child's items, each via its own rule, separated by `sep`. */
  case SepList(index: Int, sep: String)

final case class PrintRule(segs: List[PrintSeg])
final case class PrintTable(rules: Map[String, PrintRule], escapeString: String => String = Printer.defaultEscape)

/** One generic printer, interpreting a PrintTable against a Cst. It never
  * special-cases an individual construct -- printing a new shape means
  * adding one PrintRule entry, not a new function.
  */
object Printer:
  def defaultEscape(s: String): String = s.replace("\\", "\\\\").replace("\"", "\\\"")

  def print(table: PrintTable, cst: Cst): String =
    val sb = new StringBuilder
    printCst(table, cst, sb)
    sb.toString

  private def printCst(table: PrintTable, cst: Cst, sb: StringBuilder): Unit =
    cst match
      case Cst.Leaf(tok) =>
        if tok.kind == TokenKind.Str then sb.append('"').append(table.escapeString(tok.text)).append('"')
        else sb.append(tok.text)
      case Cst.Node(tag, children) =>
        table.rules.get(tag) match
          case None => throw new IllegalArgumentException(s"no print rule for tag '$tag'")
          case Some(rule) => rule.segs.foreach(seg => printSeg(table, seg, children, sb))

  private def printSeg(table: PrintTable, seg: PrintSeg, children: List[Cst], sb: StringBuilder): Unit =
    seg match
      case PrintSeg.Lit(text) => sb.append(text)
      case PrintSeg.Space => sb.append(' ')
      case PrintSeg.Newline => sb.append('\n')
      case PrintSeg.Field(i) => printCst(table, children(i), sb)
      case PrintSeg.OptField(i, prefix) =>
        children(i) match
          case Cst.Node("Opt", inner) if inner.nonEmpty =>
            sb.append(prefix)
            printCst(table, inner.head, sb)
          case _ => ()
      case PrintSeg.SepList(i, sep) =>
        children(i) match
          case Cst.Node("List", items) =>
            items.zipWithIndex.foreach { (item, idx) =>
              if idx > 0 then sb.append(sep)
              printCst(table, item, sb)
            }
          case _ => ()

package granite.kernel.grammar.engine

/** The untyped concrete syntax tree every parse produces and every print
  * consumes. Nothing downstream needs a bespoke AST type to get started --
  * elaborate this into a typed value separately (see e.g.
  * examples/sds/surfaces/SdsElaborator.scala).
  */
enum Cst:
  case Leaf(token: Token)
  case Node(tag: String, children: List[Cst])

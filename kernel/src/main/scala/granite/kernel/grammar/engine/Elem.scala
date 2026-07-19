package granite.kernel.grammar.engine

/** Parser combinators as data -- the core grammar-as-data trick. A
  * ConstructorSpec is a tag plus a sequence of these; the generic parser
  * interprets the sequence, the generic printer interprets the paired
  * PrintRule. Neither ever special-cases an individual construct.
  */
enum Elem:
  /** Match exact text (keyword or punctuation), discard -- contributes no field. */
  case Tok(text: String)
  /** Match exact text, keep as a leaf field. */
  case TokField(text: String)
  /** Recurse into another category; contributes one field. */
  case Cat(name: String)
  /** Zero or one; contributes one field, a synthetic "Opt" node (0 or 1 children). */
  case Opt(e: Elem)
  /** Zero or more, no separator; contributes one field, a synthetic "List" node. */
  case Star(e: Elem)
  /** One or more, joined by an explicit separator token; contributes one field, a synthetic "List" node. */
  case SepBy1(e: Elem, sep: String)
  /** Strict identifier, excludes keywords. */
  case NameLeaf
  /** Identifier or keyword -- for positions where a reserved word may double as an ordinary label. */
  case AnyIdentLeaf
  case NumLeaf
  case StrLeaf

final case class ConstructorSpec(tag: String, elems: List[Elem])
final case class CategorySpec(name: String, ctors: List[ConstructorSpec])
final case class GrammarSpec(tokenSpec: TokenSpec, categories: Map[String, CategorySpec], top: String)

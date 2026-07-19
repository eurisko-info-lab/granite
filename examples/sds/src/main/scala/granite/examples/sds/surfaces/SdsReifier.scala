package granite.examples.sds.surfaces

import granite.kernel.grammar.engine.*
import granite.examples.sds.languages.*

/** The inverse of SdsElaborator: turns SDS's typed domain values back into
  * the generic Cst shape SdsGrammar's print table knows how to print.
  * Together, parse . elaborate and reify . print (via the generic
  * engine) realize a real Surface[Substance] (SdsTextSurface).
  */
object SdsReifier:

  // The module path isn't part of Substance/SdsChangeSet's own shape (it's
  // purely a textual-surface concern); elaboration discards it, so any
  // well-formed placeholder round-trips correctly.
  private val placeholderModulePath = "examples.sds.generated"

  def reifySubstance(s: Substance): Cst =
    Cst.Node("ModuleSubstance", List(
      nameLeaf(placeholderModulePath),
      Cst.Node("Substance", List(
        nameLeaf(s.name),
        listNode(
          List(Cst.Node("IdentityMember", List(reifyIdentity(s.identity)))) ++
          List(Cst.Node("ClassificationMember", List(reifyClassification(s.classification)))) ++
          s.sections.toList.sortBy(_._1).map((_, sec) => Cst.Node("SectionMember", List(reifySection(sec))))
        )
      ))
    ))

  def reifyShadowModule(name: String, baseRef: String, baseRevision: Long, overlay: SdsChangeSet): Cst =
    Cst.Node("ModuleShadow", List(
      nameLeaf(placeholderModulePath),
      Cst.Node("Shadow", List(
        nameLeaf(name), nameLeaf(baseRef), intLeaf(baseRevision.toInt),
        listNode(overlay.changes.map(reifyShadowChange))
      ))
    ))

  private def reifyShadowChange(c: SdsChange): Cst = c match
    case OverridePath(section, field, value: TextField) =>
      Cst.Node("OverrideMember", List(intLeaf(section), nameLeaf(field), reifyTextBlock(value.byLocale)))
    case SetField(section, field, value: TextField) =>
      Cst.Node("AddMember", List(intLeaf(section), nameLeaf(field), reifyTextBlock(value.byLocale)))
    case other =>
      throw new UnsupportedOperationException(
        s"the SDS textual surface only supports TextField-valued override/add shadow changes today, got: $other"
      )

  private def reifyIdentity(id: Identity): Cst =
    Cst.Node("Identity", List(listNode(List(
      Cst.Node("Kv", List(nameLeaf("cas"), strLeaf(id.cas))),
      Cst.Node("Kv", List(nameLeaf("ec"), strLeaf(id.ec))),
      Cst.Node("Kv", List(nameLeaf("formula"), strLeaf(id.formula))),
      Cst.Node("Kv", List(nameLeaf("iupac"), strLeaf(id.iupac)))
    ))))

  private def reifyClassification(c: Classification): Cst =
    Cst.Node("Classification", List(
      nameLeaf(c.regime),
      nameLeaf(c.signalWord.toString),
      listNode(c.pictograms.map(nameLeaf)),
      listNode(c.hazards.map(nameLeaf))
    ))

  private def reifySection(s: Section): Cst =
    val fieldMembers = s.fields.toList.sortBy(_._1).map(reifySectionField)
    val sentenceMembers = s.sentences.map(p => Cst.Node("SentenceMember", List(nameLeaf(p))))
    Cst.Node("Section", List(intLeaf(s.number), nameLeaf(s.title), listNode(fieldMembers ++ sentenceMembers)))

  private def reifySectionField(entry: (String, SdsField)): Cst = entry match
    case (name, QuantityField(q, method)) => Cst.Node("FieldQuantityMember", List(nameLeaf(name), reifyQuantity(q, method)))
    case (name, TextField(byLocale))      => Cst.Node("TextMember", List(nameLeaf(name), reifyTextBlock(byLocale)))
    case (_, other) =>
      throw new UnsupportedOperationException(s"the SDS textual surface does not yet support printing field: $other")

  private def reifyQuantity(q: Quantity, method: Option[String]): Cst =
    val methodOpt = method.map(m => Cst.Node("MethodClause", List(strLeaf(m))))
    q match
      case Temperature(value, unit, atPressure) =>
        val atOpt = atPressure.map(p => Cst.Node("AtPressure", List(numLeaf(p.value), nameLeaf(reifyPressureUnit(p.unit)))))
        Cst.Node("TemperatureQ", List(numLeaf(value), nameLeaf(unit.toString), optNode(atOpt), optNode(methodOpt)))
      case MassPerBodyMass(value, unit) =>
        Cst.Node("MassPerBodyMassQ", List(numLeaf(value), nameLeaf(unit.toString), optNode(methodOpt)))
      case Percentage(value) =>
        Cst.Node("PercentageQ", List(numLeaf(value), optNode(methodOpt)))

  private def reifyPressureUnit(u: PressureUnit): String = u match
    case PressureUnit.HPa => "hPa"
    case PressureUnit.KPa => "kPa"
    case PressureUnit.Atm => "atm"

  private def reifyTextBlock(byLocale: Map[Locale, String]): Cst =
    Cst.Node("TextBlock", List(listNode(
      byLocale.toList.sortBy((loc, _) => loc.toString).map((loc, txt) => Cst.Node("Kv", List(nameLeaf(reifyLocale(loc)), strLeaf(txt))))
    )))

  private def reifyLocale(l: Locale): String = l.toString.toLowerCase

  private def nameLeaf(s: String): Cst = Cst.Leaf(Token(TokenKind.Name, s, 0))
  private def strLeaf(s: String): Cst = Cst.Leaf(Token(TokenKind.Str, s, 0))
  private def numLeaf(d: Double): Cst = Cst.Leaf(Token(TokenKind.Number, d.toString, 0))
  private def intLeaf(n: Int): Cst = Cst.Leaf(Token(TokenKind.Number, n.toString, 0))
  private def listNode(items: List[Cst]): Cst = Cst.Node("List", items)
  private def optNode(inner: Option[Cst]): Cst = Cst.Node("Opt", inner.toList)

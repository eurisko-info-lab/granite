package granite.examples.sds.surfaces

import granite.kernel.grammar.engine.*
import granite.examples.sds.languages.*

/** Elaborates the untyped Cst the generic parser produces (per SdsGrammar)
  * into SDS's real typed domain values. This is the one place allowed to
  * know about individual constructs -- translating an already-parsed
  * generic tree into typed data is a fundamentally different (and much
  * smaller) task than hand-rolling the recursive descent itself.
  */
object SdsElaborator:

  final case class ElaboratedShadow(name: String, baseRef: String, baseRevision: Long, overlay: SdsChangeSet)

  def elaborateSubstance(cst: Cst): Either[String, Substance] = cst match
    case Cst.Node("ModuleSubstance", List(_, Cst.Node("Substance", List(nameLeaf, Cst.Node("List", memberCsts))))) =>
      for
        identity <- memberCsts.collect { case Cst.Node("IdentityMember", List(c)) => c }
          .headOption.toRight("substance is missing an identity block").flatMap(elaborateIdentity)
        classification <- memberCsts.collect { case Cst.Node("ClassificationMember", List(c)) => c }
          .headOption.toRight("substance is missing a classification block").flatMap(elaborateClassification)
        sections <- sequence(memberCsts.collect { case Cst.Node("SectionMember", List(c)) => c }.map(elaborateSection))
      yield Substance(text(nameLeaf), identity, classification, sections.map(s => s.number -> s).toMap)
    case other => Left(s"expected ModuleSubstance, got: $other")

  def elaborateShadowModule(cst: Cst): Either[String, ElaboratedShadow] = cst match
    case Cst.Node("ModuleShadow", List(_, Cst.Node("Shadow", List(nameLeaf, baseRefLeaf, baseRevLeaf, Cst.Node("List", memberCsts))))) =>
      for
        baseRevision <- int(baseRevLeaf)
        changes <- sequence(memberCsts.map(elaborateShadowMember))
      yield ElaboratedShadow(text(nameLeaf), text(baseRefLeaf), baseRevision.toLong, SdsChangeSet(changes))
    case other => Left(s"expected ModuleShadow, got: $other")

  private def elaborateShadowMember(cst: Cst): Either[String, SdsChange] = cst match
    case Cst.Node("OverrideMember", List(sectionLeaf, fieldLeaf, textBlockCst)) =>
      for
        section <- int(sectionLeaf)
        value <- elaborateTextBlock(textBlockCst)
      yield OverridePath(section, text(fieldLeaf), value)
    case Cst.Node("AddMember", List(sectionLeaf, fieldLeaf, textBlockCst)) =>
      for
        section <- int(sectionLeaf)
        value <- elaborateTextBlock(textBlockCst)
      yield SetField(section, text(fieldLeaf), value)
    case other => Left(s"unknown shadow member: $other")

  private def elaborateIdentity(cst: Cst): Either[String, Identity] = cst match
    case Cst.Node("Identity", List(Cst.Node("List", kvCsts))) =>
      val kvs = kvCsts.collect { case Cst.Node("Kv", List(k, v)) => text(k) -> text(v) }.toMap
      for
        cas <- kvs.get("cas").toRight("identity missing 'cas'")
        ec <- kvs.get("ec").toRight("identity missing 'ec'")
        formula <- kvs.get("formula").toRight("identity missing 'formula'")
        iupac <- kvs.get("iupac").toRight("identity missing 'iupac'")
      yield Identity(cas, ec, formula, iupac)
    case other => Left(s"expected Identity, got: $other")

  private def elaborateClassification(cst: Cst): Either[String, Classification] = cst match
    case Cst.Node("Classification", List(regimeLeaf, signalWordLeaf, Cst.Node("List", pictoCsts), Cst.Node("List", hazardCsts))) =>
      parseSignalWord(text(signalWordLeaf)).map { signalWord =>
        Classification(text(regimeLeaf), signalWord, pictoCsts.map(text), hazardCsts.map(text))
      }
    case other => Left(s"expected Classification, got: $other")

  private def elaborateSection(cst: Cst): Either[String, Section] = cst match
    case Cst.Node("Section", List(numLeaf, titleLeaf, Cst.Node("List", memberCsts))) =>
      for
        number <- int(numLeaf)
        results <- sequence(memberCsts.map(elaborateSectionMember))
      yield
        val fields = results.collect { case Left(kv) => kv }.toMap
        val sentences = results.collect { case Right(phrase) => phrase }
        Section(number, text(titleLeaf), fields, sentences)
    case other => Left(s"expected Section, got: $other")

  private def elaborateSectionMember(cst: Cst): Either[String, Either[(String, SdsField), String]] = cst match
    case Cst.Node("FieldQuantityMember", List(nameLeaf, quantityCst)) =>
      elaborateQuantityField(quantityCst).map(qf => Left(text(nameLeaf) -> qf))
    case Cst.Node("TextMember", List(nameLeaf, textBlockCst)) =>
      elaborateTextBlock(textBlockCst).map(tf => Left(text(nameLeaf) -> tf))
    case Cst.Node("SentenceMember", List(phraseLeaf)) =>
      Right(Right(text(phraseLeaf)))
    case other => Left(s"unknown section member: $other")

  private def elaborateQuantityField(cst: Cst): Either[String, SdsField] = cst match
    case Cst.Node("TemperatureQ", List(valueLeaf, unitLeaf, atPressureOpt, methodOpt)) =>
      for
        value <- double(valueLeaf)
        unit <- parseTemperatureUnit(text(unitLeaf))
        pressure <- elaborateOptAtPressure(atPressureOpt)
        method <- elaborateOptMethod(methodOpt)
      yield QuantityField(Temperature(value, unit, pressure), method)
    case Cst.Node("MassPerBodyMassQ", List(valueLeaf, unitLeaf, methodOpt)) =>
      for
        value <- double(valueLeaf)
        unit <- parseMassUnit(text(unitLeaf))
        method <- elaborateOptMethod(methodOpt)
      yield QuantityField(MassPerBodyMass(value, unit), method)
    case Cst.Node("PercentageQ", List(valueLeaf, methodOpt)) =>
      for
        value <- double(valueLeaf)
        method <- elaborateOptMethod(methodOpt)
      yield QuantityField(Percentage(value), method)
    case other => Left(s"unknown quantity expression: $other")

  private def elaborateOptAtPressure(optCst: Cst): Either[String, Option[Pressure]] = optCst match
    case Cst.Node("Opt", Nil) => Right(None)
    case Cst.Node("Opt", List(Cst.Node("AtPressure", List(valueLeaf, unitLeaf)))) =>
      for
        value <- double(valueLeaf)
        unit <- parsePressureUnit(text(unitLeaf))
      yield Some(Pressure(value, unit))
    case other => Left(s"expected Opt(AtPressure), got: $other")

  private def elaborateOptMethod(optCst: Cst): Either[String, Option[String]] = optCst match
    case Cst.Node("Opt", Nil) => Right(None)
    case Cst.Node("Opt", List(Cst.Node("MethodClause", List(textLeaf)))) => Right(Some(text(textLeaf)))
    case other => Left(s"expected Opt(MethodClause), got: $other")

  private def elaborateTextBlock(cst: Cst): Either[String, TextField] = cst match
    case Cst.Node("TextBlock", List(Cst.Node("List", kvCsts))) =>
      sequence(kvCsts.map {
        case Cst.Node("Kv", List(k, v)) => parseLocale(text(k)).map(loc => loc -> text(v))
        case other => Left(s"expected Kv, got: $other")
      }).map(pairs => TextField(pairs.toMap))
    case other => Left(s"expected TextBlock, got: $other")

  private def parseSignalWord(s: String): Either[String, SignalWord] = s match
    case "Danger"  => Right(SignalWord.Danger)
    case "Warning" => Right(SignalWord.Warning)
    case other     => Left(s"unknown signal word: $other")

  private def parseTemperatureUnit(s: String): Either[String, TemperatureUnit] = s match
    case "Celsius"    => Right(TemperatureUnit.Celsius)
    case "Fahrenheit" => Right(TemperatureUnit.Fahrenheit)
    case "Kelvin"     => Right(TemperatureUnit.Kelvin)
    case other        => Left(s"unknown temperature unit: $other")

  // Surface spelling follows PROMPT.md SS14's own example ("hPa"), which
  // does not match the Scala enum's PascalCase names -- the two are
  // intentionally decoupled, so this table is the only place that knows both.
  private def parsePressureUnit(s: String): Either[String, PressureUnit] = s match
    case "hPa" => Right(PressureUnit.HPa)
    case "kPa" => Right(PressureUnit.KPa)
    case "atm" => Right(PressureUnit.Atm)
    case other => Left(s"unknown pressure unit: $other")

  private def parseMassUnit(s: String): Either[String, MassPerBodyMassUnit] = s match
    case "MgPerKg" => Right(MassPerBodyMassUnit.MgPerKg)
    case "GPerKg"  => Right(MassPerBodyMassUnit.GPerKg)
    case other     => Left(s"unknown mass/body-mass unit: $other")

  private def parseLocale(s: String): Either[String, Locale] =
    Locale.values.find(_.toString.toLowerCase == s).toRight(s"unknown locale: $s")

  private def text(cst: Cst): String = cst match
    case Cst.Leaf(tok) => tok.text
    case other          => throw new IllegalArgumentException(s"expected a leaf token, got: $other")

  private def double(cst: Cst): Either[String, Double] = cst match
    case Cst.Leaf(tok) => tok.text.toDoubleOption.toRight(s"not a number: ${tok.text}")
    case other          => Left(s"expected a numeric leaf, got: $other")

  private def int(cst: Cst): Either[String, Int] = cst match
    case Cst.Leaf(tok) => tok.text.toIntOption.toRight(s"not an integer: ${tok.text}")
    case other          => Left(s"expected a numeric leaf, got: $other")

  private def sequence[A](es: List[Either[String, A]]): Either[String, List[A]] =
    es.foldRight[Either[String, List[A]]](Right(Nil))((e, accE) => for a <- e; acc <- accE yield a :: acc)

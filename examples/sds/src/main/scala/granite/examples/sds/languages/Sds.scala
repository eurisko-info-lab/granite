package granite.examples.sds.languages

/** SDS/Core object language (PROMPT.md SS11, SS14b). An SDS is not a
  * document -- it is a compiled view of typed regulatory objects.
  */

enum TemperatureUnit:
  case Celsius, Fahrenheit, Kelvin

enum PressureUnit:
  case HPa, KPa, Atm

enum MassPerBodyMassUnit:
  case MgPerKg, GPerKg

/** The 27 languages the predefined H/P phrase corpus (`PhraseCorpus`) is
  * translated into: the 24 official EU languages (per current CLP/REACH
  * regulation) plus Norwegian, Icelandic, and Ukrainian.
  */
enum Locale:
  case En, Fr, Bg, Cs, Da, De, El, Es, Et, Fi, Ga, Hr, Hu, Is, It, Lt, Lv, Mt, Nl, No, Pl, Pt, Ro, Sk, Sl, Sv, Uk

final case class Pressure(value: Double, unit: PressureUnit)

sealed trait Quantity
final case class Temperature(value: Double, unit: TemperatureUnit, atPressure: Option[Pressure] = None) extends Quantity
final case class MassPerBodyMass(value: Double, unit: MassPerBodyMassUnit) extends Quantity
final case class Percentage(value: Double) extends Quantity

sealed trait SdsField
final case class QuantityField(quantity: Quantity, method: Option[String] = None) extends SdsField
final case class TextField(byLocale: Map[Locale, String]) extends SdsField
final case class PhraseField(phraseCode: String) extends SdsField
final case class CompositionField(composition: Composition) extends SdsField

final case class Identity(cas: String, ec: String, formula: String, iupac: String)

enum SignalWord:
  case Danger, Warning

final case class Classification(
  regime: String,
  signalWord: SignalWord,
  pictograms: List[String],
  hazards: List[String]
)

final case class Section(number: Int, title: String, fields: Map[String, SdsField], sentences: List[String] = Nil)

final case class Substance(
  name: String,
  identity: Identity,
  classification: Classification,
  sections: Map[Int, Section],
  revision: Long = 1,
  /** Present iff this Substance is a mixture composed via MixtureCompositor
    * -- a real, directly accessible top-level property rather than
    * something hidden inside a section's opaque field map. A pure
    * substance's `composition` is None; there is deliberately no separate
    * `Mixture` sort duplicating SDS/Core's kernel machinery (ChangeAlgebra,
    * Canonicalizer, Projection, judgments) just to carry this one flag --
    * mixtures are still Substances, now with mixture-ness promoted to a
    * field instead of requiring a path lookup into section 3.
    */
  composition: Option[Composition] = None
)

enum SdsError:
  case UnitMismatch(field: String, expected: String, got: String)
  case NoSuchSection(number: Int)
  case NoSuchField(path: String)

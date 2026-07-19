package granite.examples.sds.products

import granite.examples.sds.languages.*
import granite.examples.sds.chemicals.Acetone
import granite.examples.sds.composition.MixtureCompositor

/** ShadowDocument = base revision + overlay ChangeSet (PROMPT.md SS13). */
final case class ShadowDocument(baseName: String, baseRevision: Long, overlay: SdsChangeSet):
  def effective(base: Substance): Either[SdsError, Substance] =
    SdsInterpreter.apply(base, overlay)

object AcetoneIndustrial:
  def overlay: SdsChangeSet = SdsChangeSet(List(
    SetField(1, "productName", TextField(Map(
      Locale.En -> "Acetone 99.5%, Industrial Grade",
      Locale.Fr -> "Acetone 99,5 %, qualite industrielle"
    ))),
    // Section 16 already exists on the base (Acetone.pure now has all 16
    // mandatory sections) -- SetField overrides just this one field within
    // it. AddSection would instead replace the whole section, discarding
    // the base's own "revisionDate"/"otherInformation" fields.
    SetField(16, "revisionNote", TextField(Map(
      Locale.En -> "Adapted from pure acetone SDS for industrial grade product.",
      Locale.Fr -> "Adapte de la FDS acetone pure pour le produit de qualite industrielle."
    )))
  ))
  def shadow: ShadowDocument = ShadowDocument("Acetone", 1, overlay)

object AcetoneHplcGrade:
  def shadow: ShadowDocument = ShadowDocument("Acetone", 1, SdsChangeSet(List(
    SetField(1, "productName", TextField(Map(Locale.En -> "Acetone HPLC Grade", Locale.Fr -> "Acetone qualite HPLC")))
  )))

object AcetoneCleaningSolvent:
  def shadow: ShadowDocument = ShadowDocument("Acetone", 1, SdsChangeSet(List(
    SetField(1, "productName", TextField(Map(Locale.En -> "Acetone Cleaning Solvent", Locale.Fr -> "Acetone solvant de nettoyage")))
  )))

/** A real mixture, composed via MixtureCompositor from its own ingredients
  * -- not a shadow override of a text field. Mixture-ness is a top-level
  * `Substance.composition` property (see languages/Sds.scala), not a
  * separate ADT, so this reuses every bit of SDS/Core's kernel machinery
  * (ChangeAlgebra, Canonicalizer, Projection, judgments) unmodified.
  */
object AcetoneNailRemover:
  val denatoniumBenzoate: Substance = Substance(
    name = "Denatonium Benzoate",
    identity = Identity(cas = "3734-33-6", ec = "223-095-2", formula = "C28H34N2O3", iupac = "denatonium benzoate"),
    classification = Classification("EU_CLP", SignalWord.Warning, Nil, Nil),
    sections = Map(1 -> Section(1, "Identification", Map(
      "productName" -> TextField(Map(Locale.En -> "Denatonium Benzoate (bittering agent)"))
    )))
  )

  val composition: Composition = Composition(List(
    Ingredient(Acetone.pure, ComponentShare(97.0, confidential = false)),
    Ingredient(denatoniumBenzoate, ComponentShare(3.0, confidential = false))
  ))

  def substance: Substance = MixtureCompositor.compose(
    name = "Acetone Nail Polish Remover",
    identity = Identity(cas = "mixture", ec = "mixture", formula = "mixture", iupac = "mixture"),
    regime = "EU_CLP",
    composition = composition
  )

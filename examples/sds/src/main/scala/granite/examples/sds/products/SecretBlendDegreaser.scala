package granite.examples.sds.products

import granite.examples.sds.languages.*
import granite.examples.sds.chemicals.{Acetone, Ethanol}
import granite.examples.sds.composition.MixtureCompositor

/** A worked example of composing an SDS from its ingredients' own SDS data
  * while keeping part of the recipe a trade secret -- the mechanic the user
  * asked for, in the spirit of a Coca-Cola-style confidential formula, but
  * built on real hazardous chemicals so classification/hazard derivation
  * actually means something.
  *
  * The corrosion inhibitor's identity and exact share are confidential: the
  * public SDS shows "Proprietary ingredient: 1 - 3 %" (a GHS range band),
  * while its own hazard statement (H315) still contributes to the mixture's
  * classification, and internal/regulator renders see the real name and
  * exact percentage.
  */
object SecretBlendDegreaser:
  val proprietaryInhibitor: Substance = Substance(
    name = "CI-7 Corrosion Inhibitor (confidential)",
    identity = Identity(cas = "trade-secret", ec = "trade-secret", formula = "trade-secret", iupac = "trade-secret"),
    classification = Classification("EU_CLP", SignalWord.Warning, List("GHS07"), List("H315")),
    sections = Map(1 -> Section(1, "Identification", Map(
      "productName" -> TextField(Map(Locale.En -> "CI-7 Corrosion Inhibitor"))
    )))
  )

  val composition: Composition = Composition(List(
    Ingredient(Acetone.pure,           ComponentShare(92.0, confidential = false)),
    Ingredient(Ethanol.pure,           ComponentShare(5.0,  confidential = false)),
    Ingredient(proprietaryInhibitor,   ComponentShare(3.0,  confidential = true), disclosedName = false)
  ))

  def substance: Substance = MixtureCompositor.compose(
    name = "Acetone Cleaning Solvent PRO",
    identity = Identity(cas = "mixture", ec = "mixture", formula = "mixture", iupac = "mixture"),
    regime = "EU_CLP",
    composition = composition
  )

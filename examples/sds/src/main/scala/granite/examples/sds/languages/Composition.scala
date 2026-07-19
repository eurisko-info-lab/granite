package granite.examples.sds.languages

/** Who a rendered SDS is being produced for. Confidentiality is a
  * projection concern (PROMPT.md SS10/SS21): the canonical Substance always
  * holds the exact composition; only rendering redacts it per audience.
  */
enum Audience:
  case Internal, Regulator, Public

/** A component's share of a mixture. `exactPercent` is always the true
  * value carried in the semantic artifact -- it is what hazard
  * classification is computed from (MixtureCompositor), regardless of
  * `confidential`. Only rendering for Audience.Public consults `confidential`
  * to decide whether to print the exact value or fall back to a range band.
  */
final case class ComponentShare(exactPercent: Double, confidential: Boolean)

object ComponentShare:
  /** Standard GHS/OSHA HazCom (29 CFR 1910.1200 Appendix D) concentration
    * range bands used to disclose a trade-secret ingredient's share without
    * revealing its exact percentage.
    */
  private val bands: List[(Double, Double)] = List(
    (0.1, 1), (1, 3), (3, 5), (5, 10), (10, 20), (20, 30),
    (30, 40), (40, 50), (50, 60), (60, 70), (70, 80), (80, 90), (90, 100)
  )

  def bandFor(pct: Double): (Double, Double) =
    bands.find((lo, hi) => pct > lo && pct <= hi).getOrElse(bands.last)

/** One ingredient of a mixture: its own SDS-bearing Substance, its share,
  * and whether its identity itself (not just its percentage) may be shown
  * to the public -- e.g. "proprietary corrosion inhibitor" instead of a
  * chemical name, the way a Coca-Cola-style trade-secret formula would list
  * "natural flavors" rather than the exact recipe.
  */
final case class Ingredient(substance: Substance, share: ComponentShare, disclosedName: Boolean = true)

final case class Composition(ingredients: List[Ingredient]):
  def totalPercent: Double = ingredients.map(_.share.exactPercent).sum

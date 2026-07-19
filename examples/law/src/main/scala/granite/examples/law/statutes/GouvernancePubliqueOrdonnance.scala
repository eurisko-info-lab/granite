package granite.examples.law.statutes

import granite.examples.law.languages.*
import java.time.Instant

/** A second demo scenario -- unlike the fully-fictional
  * `ModelChemicalSafetyAct`, this one is anchored to a real French legal
  * instrument and its real later amendment:
  *
  *   - Ordonnance n° 2014-948 du 20 août 2014 relative à la gouvernance et
  *     aux opérations sur le capital des sociétés à participation publique
  *     -- the framework governing the French State's company shareholdings
  *     and the procedure for capital operations (privatizations, capital
  *     increases) affecting State-owned companies. Its Article 22 requires
  *     prior statutory authorization (a decree alone is not enough) for a
  *     transfer of majority State ownership to the private sector, once
  *     the State has held that majority for more than five years, when the
  *     company exceeds an employee-count or turnover threshold.
  *   - Loi n° 2019-486 du 22 mai 2019, "loi PACTE" (Plan d'Action pour la
  *     Croissance et la Transformation des Entreprises) -- lowered Article
  *     22's thresholds from 1,000 employees / EUR150m consolidated
  *     turnover to 500 employees / EUR75m, widening which State-held
  *     companies fall under that statutory-authorization requirement.
  *     (PACTE separately, and directly, authorized privatizing Aéroports
  *     de Paris via its own dedicated provisions -- the change that
  *     triggered the 2019 "RIP" (référendum d'initiative partagée)
  *     petition campaign -- which is *not* the Article 22 change modeled
  *     here.)
  *
  * IMPORTANT CAVEAT: the instrument identifiers, dates, and the Article 22
  * threshold figures above were verified against contemporary legal
  * sources, but the section *text* below is still a short illustrative
  * paraphrase for this demo's schema, NOT a verbatim quotation of the
  * official text -- consult Légifrance for the authoritative text. Treat
  * this exactly the way `SecretBlendDegreaser`'s "fictional, for
  * demonstration only" ingredients are treated: realistic and anchored to
  * a real instrument, but never itself an authoritative legal source.
  *
  * Note this pack originally (and wrongly) attributed this ordonnance to
  * number 2014-947 -- that number actually belongs to a same-day, entirely
  * unrelated ordonnance about the legal interest rate (see
  * `TauxInteretLegalOrdonnance`), an easy mix-up since both were published
  * in the same JORF issue of 20 août 2014.
  */
object GouvernancePubliqueOrdonnance:
  val enactedAt: Instant = Instant.parse("2014-08-20T00:00:00Z") // ordonnance n° 2014-948
  val pacteAmendmentAt: Instant = Instant.parse("2019-05-22T00:00:00Z") // loi n° 2019-486, "loi PACTE"

  val enactment: LawChangeSet = LawChangeSet(List(
    EnactSection(StatuteSection("1", "Objet",
      "La présente ordonnance fixe les règles de gouvernance applicables aux sociétés dans lesquelles l'État détient une participation, ainsi que la procédure applicable aux opérations sur leur capital.")),
    EnactSection(StatuteSection("22", "Opérations de transfert au secteur privé",
      "Lorsque l'État détient directement plus de la moitié du capital d'une société mentionnée en Section 1 depuis plus de cinq ans, le transfert au secteur privé de cette participation majoritaire ne peut être décidé par décret qu'après autorisation par la loi, dès lors que la société emploie plus de 1 000 salariés ou réalise un chiffre d'affaires consolidé supérieur à 150 millions d'euros."))
  ))

  /** PACTE's verified change to Article 22: the same statutory-
    * authorization mechanism, with both thresholds roughly halved.
    */
  val pacteAmendment: LawChangeSet = LawChangeSet(List(
    AmendSection("22",
      "Lorsque l'État détient directement plus de la moitié du capital d'une société mentionnée en Section 1 depuis plus de cinq ans, le transfert au secteur privé de cette participation majoritaire ne peut être décidé par décret qu'après autorisation par la loi, dès lors que la société emploie plus de 500 salariés ou réalise un chiffre d'affaires consolidé supérieur à 75 millions d'euros.")
  ))

  def base: Statute = Statute("Ordonnance n° 2014-948 relative à la gouvernance et aux opérations sur le capital des sociétés à participation publique")

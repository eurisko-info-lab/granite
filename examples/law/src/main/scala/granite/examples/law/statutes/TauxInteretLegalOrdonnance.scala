package granite.examples.law.statutes

import granite.examples.law.languages.*
import java.time.Instant

/** A third demo scenario -- the real subject of ordonnance n° 2014-947 du
  * 20 août 2014, "relative au taux de l'intérêt légal" (the legal interest
  * rate). This is the instrument this pack originally, wrongly, attributed
  * to `GouvernancePubliqueOrdonnance` (which is actually ordonnance
  * n° 2014-948) -- an easy mix-up, since both were made under delegated
  * authority and published in the same JORF issue of 20 août 2014.
  *
  * Before this ordonnance: French law set a single legal interest rate,
  * revised once a year by decree, computed from average French Treasury
  * bond yields -- a method that, through the 2008 financial crisis and the
  * ECB's low-rate policy that followed, drove the rate from 3.99% (2008)
  * down to 0.04% (2013-2014), no longer representative of real borrowing
  * costs. The ordonnance, in force from 1 January 2015, replaced this with
  * two separate rates -- one for individual (non-professional) creditors,
  * one for all other cases -- each revised twice a year (1 January and 1
  * July) from the ECB's refinancing rate.
  *
  * IMPORTANT CAVEAT: the instrument identifier, the 1 January 2015 entry
  * into force, and the described mechanism (single annual Treasury-bond-
  * yield rate -> dual semi-annual ECB-refinancing-rate-based rates) were
  * verified against contemporary legal/financial sources. The single-rate
  * regime *did* really exist beforehand (its own history traces back
  * further, through earlier reforms this demo doesn't model), but
  * `priorRegimeAt` below is this demo's own illustrative baseline date, not
  * a claimed citation to whichever specific earlier law last set that
  * regime -- this demo only needs "some point safely before the 2015
  * reform," not that regime's own real enactment date. The section *text*
  * is a short illustrative paraphrase for this demo's schema, not a
  * verbatim quotation of the official text -- consult Légifrance for the
  * authoritative text.
  */
object TauxInteretLegalOrdonnance:
  val priorRegimeAt: Instant = Instant.parse("2000-01-01T00:00:00Z") // illustrative baseline, not a real citation -- see caveat above
  val reformInForceAt: Instant = Instant.parse("2015-01-01T00:00:00Z") // ordonnance n° 2014-947, in force 1 January 2015 (verified)

  val priorRegime: LawChangeSet = LawChangeSet(List(
    EnactSection(StatuteSection("1", "Objet", "La présente loi fixe les modalités de détermination du taux de l'intérêt légal.")),
    EnactSection(StatuteSection("2", "Taux unique",
      "Le taux de l'intérêt légal est fixé une fois par an par décret, sur la base du rendement moyen des bons du Trésor à taux fixe à treize semaines."))
  ))

  /** Ordonnance n° 2014-947's real reform: a dual rate, revised
    * semi-annually, tracking the ECB's refinancing rate instead of
    * Treasury bond yields.
    */
  val reform: LawChangeSet = LawChangeSet(List(
    AmendSection("2",
      "Le taux de l'intérêt légal comprend deux taux distincts, révisés au 1er janvier et au 1er juillet de chaque année : un taux applicable aux créanciers personnes physiques n'agissant pas pour des besoins professionnels, et un taux applicable à tous les autres cas, l'un et l'autre calculés par référence au taux de refinancement de la Banque centrale européenne.")
  ))

  def base: Statute = Statute("Ordonnance n° 2014-947 relative au taux de l'intérêt légal")

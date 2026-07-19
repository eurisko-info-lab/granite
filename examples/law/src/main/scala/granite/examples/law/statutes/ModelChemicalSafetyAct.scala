package granite.examples.law.statutes

import granite.examples.law.languages.*
import java.time.Instant

/** A clearly-fictional demo statute (no real jurisdiction's law) with a
  * genuine, realistic amendment history spread over real dates -- the fixed
  * demo data `LawTutorial`/`LawAcceptanceSpec` reconstruct at various
  * points in time. Mirrors how `SecretBlendDegreaser` and `DemoPki` are
  * clearly-fictional-but-realistic, not real regulatory content.
  *
  * The story: Section 7 cites Section 3 from the moment it's enacted (a
  * perfectly valid cross-reference at the time). The 2020 amendment act
  * repeals Section 3 without updating Section 7 -- a real, common
  * legal-drafting defect that `CitationJudgment` only catches once you
  * reconstruct the statute *as it stood after* that repeal; the original
  * and the 2015-amended versions are both entirely citation-clean.
  */
object ModelChemicalSafetyAct:
  val enactedAt: Instant = Instant.parse("2010-01-01T00:00:00Z")
  val amendment2015At: Instant = Instant.parse("2015-06-01T00:00:00Z")
  val amendment2020At: Instant = Instant.parse("2020-03-15T00:00:00Z")

  val enactment: LawChangeSet = LawChangeSet(List(
    EnactSection(StatuteSection("3", "Definitions", "In this Act, \"regulated substance\" has the meaning given by regulation.")),
    EnactSection(StatuteSection("5", "Handling requirements", "A regulated substance must be stored in a sealed, labeled container.")),
    EnactSection(StatuteSection("7", "Penalties", "A violation of Section 5 or Section 3 is subject to a civil fine not exceeding $5,000."))
  ))

  /** The 2015 amendment act: raises the fine, leaves everything else (and
    * every citation) untouched.
    */
  val amendment2015: LawChangeSet = LawChangeSet(List(
    AmendSection("7", "A violation of Section 5 or Section 3 is subject to a civil fine not exceeding $25,000.")
  ))

  /** The 2020 amendment act: folds the old Section 3 definition directly
    * into Section 5's own text and repeals Section 3 outright -- a real
    * consolidation-style amendment -- without updating Section 7's still-
    * outstanding cross-reference to the now-repealed section.
    */
  val amendment2020: LawChangeSet = LawChangeSet(List(
    AmendSection("5", "A regulated substance (any substance designated as such by regulation) must be stored in a sealed, labeled container."),
    RepealSection("3")
  ))

  def base: Statute = Statute("Model Chemical Safety Act")

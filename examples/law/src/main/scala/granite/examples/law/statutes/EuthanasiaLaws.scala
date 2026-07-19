package granite.examples.law.statutes

import granite.examples.law.languages.*
import java.time.Instant

/** Global usefulness, demonstrated: the *same* generic Law/Core mechanism
  * (`Statute`/`LawChangeSet`/`repo.reconstructAsOf`) applied to two
  * unrelated countries' real assisted-dying legislation, each with its own
  * genuine, independently-verified amendment history -- proof this isn't a
  * France-specific trick (see `GouvernancePubliqueOrdonnance`,
  * `TauxInteretLegalOrdonnance`), but a jurisdiction-agnostic capability:
  * point-in-time legal reconstruction works identically whether the
  * underlying legal system is French civil law or a Canadian/Belgian one.
  *
  * IMPORTANT CAVEAT (same discipline as this pack's other real-world
  * statutes): the instrument identifiers and headline dates below were
  * checked against contemporary legal/news sources; the section *text* is
  * a short, neutral, factual paraphrase of what each law changed, NOT a
  * verbatim quotation of the official text -- consult each jurisdiction's
  * official legislative record for the authoritative text. This is
  * presented purely as comparative point-in-time legal-history data, with
  * no advocacy either direction on the underlying policy question.
  */
object EuthanasiaLaws:

  /** Belgium: the Act of 28 May 2002 legalized euthanasia for competent
    * adults and emancipated minors; a 2014 amending Act removed the age
    * restriction entirely for minors with capacity of discernment, making
    * Belgium the first country to do so. (Administrative entry into force
    * of the 2002 Act followed its 28 May 2002 passage by a few months;
    * this demo uses the passage date itself as the unambiguous reference
    * point rather than the specific September 2002 day, which contemporary
    * sources state inconsistently.)
    */
  object Belgium:
    val enactedAt: Instant = Instant.parse("2002-05-28T00:00:00Z")
    val minorsAmendmentAt: Instant = Instant.parse("2014-02-13T00:00:00Z")

    val enactment: LawChangeSet = LawChangeSet(List(
      EnactSection(StatuteSection("3", "Conditions",
        "A physician who performs euthanasia commits no offence where the patient is an adult or emancipated minor, is legally competent and conscious at the time of the request, and the request is voluntary, considered, and repeated."))
    ))

    /** The 2014 amendment's real headline change: removing the adult/
      * emancipated-minor restriction for minors who have "capacity of
      * discernment," subject to additional safeguards (parental consent,
      * a terminal condition causing constant and unbearable suffering).
      */
    val minorsAmendment: LawChangeSet = LawChangeSet(List(
      AmendSection("3",
        "A physician who performs euthanasia commits no offence where the patient is legally competent and conscious at the time of the request and the request is voluntary, considered, and repeated; a minor patient without regard to age may so request if found by a pediatric team to possess capacity of discernment, with the additional consent of the minor's legal representatives.")
    ))

    def base: Statute = Statute("Belgium, Act of 28 May 2002 on Euthanasia")

  /** Canada: Bill C-14 (royal assent 17 June 2016) created the federal
    * medical assistance in dying (MAID) framework, conditioning eligibility
    * on the applicant's natural death being "reasonably foreseeable." Bill
    * C-7 (royal assent 17 March 2021) removed that requirement entirely
    * for the general track, replacing it with a two-track safeguard
    * system distinguishing reasonably-foreseeable and not-reasonably-
    * foreseeable natural death.
    */
  object Canada:
    val c14RoyalAssentAt: Instant = Instant.parse("2016-06-17T00:00:00Z")
    val c7RoyalAssentAt: Instant = Instant.parse("2021-03-17T00:00:00Z")

    val enactment: LawChangeSet = LawChangeSet(List(
      EnactSection(StatuteSection("241.2", "Eligibility for medical assistance in dying",
        "A person is eligible to receive medical assistance in dying only if, among other criteria, they have a grievous and irremediable medical condition, meaning in particular that their natural death has become reasonably foreseeable."))
    ))

    /** Bill C-7's real headline change: dropping "reasonably foreseeable
      * natural death" as an eligibility gate, while adding a longer
      * assessment/reflection track for applicants whose natural death is
      * not reasonably foreseeable.
      */
    val c7Amendment: LawChangeSet = LawChangeSet(List(
      AmendSection("241.2",
        "A person is eligible to receive medical assistance in dying if, among other criteria, they have a grievous and irremediable medical condition; a reasonably foreseeable natural death is no longer required, but where it is not reasonably foreseeable, additional safeguards apply, including a minimum 90-day assessment period.")
    ))

    def base: Statute = Statute("Canada, Criminal Code medical assistance in dying provisions")

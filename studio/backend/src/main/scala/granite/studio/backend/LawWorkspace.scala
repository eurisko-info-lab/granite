package granite.studio.backend

import granite.examples.law.languages.*
import granite.examples.law.languages.given
import granite.examples.law.statutes.{ModelChemicalSafetyAct, GouvernancePubliqueOrdonnance, TauxInteretLegalOrdonnance, EuthanasiaLaws}
import granite.kernel.canonical.Hasher
import granite.kernel.evidence.{Provenance, TrustLevel}
import granite.repo.localstore.LocalRepo
import granite.repo.branches.BranchName
import granite.repo.patches.{Patch, PatchId}
import java.time.Instant

/** The Law/Core workspace GRANITE Studio's explorer shows: five real,
  * dated statutes (the fictional Model Chemical Safety Act, two real
  * French ordonnances, and Belgium's/Canada's real assisted-dying
  * legislation -- see `examples/law/statutes` for the accuracy caveats on
  * each), each seeded as its own branch in a real `LocalRepo` so
  * `LawApi`'s time-travel endpoint can call `repo.reconstructAsOf` on it.
  * Sibling to `SdsWorkspace`/`PkiWorkspace`.
  */
object LawWorkspace:
  private final case class DatedChange(change: LawChangeSet, at: Instant, author: String, message: String)
  /** `category` groups the Explorer listing (PROMPT.md SS10) the way real
    * legal systems already do -- a statute is conventionally an "Act," a
    * consolidated body of law is a "Code," a government-issued instrument
    * under delegated authority is a "Regulation" -- rather than one flat,
    * undifferentiated list.
    */
  private final case class Entry(base: Statute, category: String, changes: List[DatedChange])

  private val entries: Map[String, Entry] = Map(
    "model-chemical-safety-act" -> Entry(ModelChemicalSafetyAct.base, "Acts", List(
      DatedChange(ModelChemicalSafetyAct.enactment, ModelChemicalSafetyAct.enactedAt, "2010 Legislature", "Model Chemical Safety Act, as enacted"),
      DatedChange(ModelChemicalSafetyAct.amendment2015, ModelChemicalSafetyAct.amendment2015At, "2015 Legislature", "Model Chemical Safety Act Amendment Act 2015"),
      DatedChange(ModelChemicalSafetyAct.amendment2020, ModelChemicalSafetyAct.amendment2020At, "2020 Legislature", "Model Chemical Safety Act Amendment Act 2020")
    )),
    "gouvernance-publique-2014-948" -> Entry(GouvernancePubliqueOrdonnance.base, "Regulations", List(
      DatedChange(GouvernancePubliqueOrdonnance.enactment, GouvernancePubliqueOrdonnance.enactedAt, "French Government (ordonnance)", "Ordonnance n° 2014-948"),
      DatedChange(GouvernancePubliqueOrdonnance.pacteAmendment, GouvernancePubliqueOrdonnance.pacteAmendmentAt, "French Parliament", "Loi n° 2019-486 (PACTE)")
    )),
    "taux-interet-legal-2014-947" -> Entry(TauxInteretLegalOrdonnance.base, "Regulations", List(
      DatedChange(TauxInteretLegalOrdonnance.priorRegime, TauxInteretLegalOrdonnance.priorRegimeAt, "French Government", "Prior single-rate regime (illustrative baseline)"),
      DatedChange(TauxInteretLegalOrdonnance.reform, TauxInteretLegalOrdonnance.reformInForceAt, "French Government (ordonnance)", "Ordonnance n° 2014-947")
    )),
    "belgium-euthanasia" -> Entry(EuthanasiaLaws.Belgium.base, "Acts", List(
      DatedChange(EuthanasiaLaws.Belgium.enactment, EuthanasiaLaws.Belgium.enactedAt, "Belgian Parliament", "Act of 28 May 2002 on Euthanasia"),
      DatedChange(EuthanasiaLaws.Belgium.minorsAmendment, EuthanasiaLaws.Belgium.minorsAmendmentAt, "Belgian Parliament", "2014 amending Act (minors)")
    )),
    "canada-maid" -> Entry(EuthanasiaLaws.Canada.base, "Codes", List(
      DatedChange(EuthanasiaLaws.Canada.enactment, EuthanasiaLaws.Canada.c14RoyalAssentAt, "Parliament of Canada", "Bill C-14"),
      DatedChange(EuthanasiaLaws.Canada.c7Amendment, EuthanasiaLaws.Canada.c7RoyalAssentAt, "Parliament of Canada", "Bill C-7")
    ))
  )

  /** In-memory: every statute here is fixed demo data recomputed
    * identically on every restart (Studio never lets the UI mutate
    * artifacts, SS21#3), so there is nothing durability would buy.
    */
  val repo: LocalRepo[Statute, LawChangeSet] = new LocalRepo[Statute, LawChangeSet]()

  private def mkPatch(d: DatedChange): Patch[LawChangeSet] =
    Patch(PatchId(Hasher.sha256(s"${d.change}|${d.at}|${d.message}".getBytes("UTF-8"))), d.change, Set.empty,
      Provenance(TrustLevel.HumanReviewed, d.author), d.at, d.message)

  private def seed(): Unit =
    for (id, entry) <- entries do
      val patches = entry.changes.map(mkPatch)
      patches.foreach(repo.record)
      val branch = repo.branches.create(BranchName(id))
      repo.branches.update(branch.copy(head = patches.map(_.id)))

  if repo.branches.all.isEmpty then seed()

  /** "Current" state for the plain Explorer/Inspector view: the base with
    * every dated change applied, in order.
    */
  val items: Map[String, Statute] = entries.map { (id, entry) =>
    val allChanges = LawChangeSet(entry.changes.flatMap(_.change.changes))
    id -> LawInterpreter.apply(entry.base, allChanges).toOption.get
  }

  def baseFor(id: String): Option[Statute] = entries.get(id).map(_.base)
  def categoryFor(id: String): Option[String] = entries.get(id).map(_.category)

package granite.studio.backend

import granite.examples.sds.languages.*
import granite.examples.sds.languages.given
import granite.examples.sds.chemicals.{Acetone, Ethanol, Propan2ol, SodiumHydroxide}
import granite.examples.sds.products.{AcetoneIndustrial, AcetoneHplcGrade, AcetoneCleaningSolvent, AcetoneNailRemover, SecretBlendDegreaser}
import granite.kernel.evidence.{Provenance, TrustLevel}
import granite.repo.localstore.LocalRepo
import granite.repo.branches.BranchName
import granite.repo.patches.{Patch, PatchId}
import java.time.Instant

/** The workspace GRANITE Studio's explorer lists: base substances and their
  * shadow products, resolved to their effective document (PROMPT.md SS10,
  * SS11). This is server-side state built from the SDS/Core language pack --
  * the backend is the SDS/Core Scala target in action. Sibling to
  * PkiWorkspace, which serves the same role for PKI/Core.
  */
object SdsWorkspace:
  private val acetoneBase: Substance = Acetone.pure.copy(revision = 17)

  private def effectiveOf(shadow: granite.examples.sds.products.ShadowDocument): Substance =
    shadow.effective(acetoneBase).getOrElse(sys.error("shadow failed to apply"))

  val items: Map[String, Substance] = Map(
    "acetone-pure"          -> acetoneBase,
    "acetone-industrial"    -> effectiveOf(AcetoneIndustrial.shadow),
    "acetone-hplc"          -> effectiveOf(AcetoneHplcGrade.shadow),
    "acetone-cleaning"      -> effectiveOf(AcetoneCleaningSolvent.shadow),
    "acetone-nail-remover"  -> AcetoneNailRemover.substance,
    "secret-blend-degreaser" -> SecretBlendDegreaser.substance,
    "ethanol"               -> Ethanol.pure,
    "propan-2-ol"           -> Propan2ol.pure,
    "sodium-hydroxide"      -> SodiumHydroxide.pure
  )

  def entries: List[(String, Substance)] = items.toList.sortBy(_._1)

  /** A real, persistent-capable repository, seeded so every branch name in
    * `items` (plus `"main"` for the base substance) is a genuine addressable
    * branch backed by `repo/branches`+`repo/localstore`, not just a map key
    * -- what History/Diff/Merge/AI-review panels query (PROMPT.md SS10).
    * `Explorer`/`Inspector`/`ValidationPanel`/`RenderPreview` keep reading
    * `items` directly and are untouched by this.
    */
  val repo: LocalRepo[Substance, SdsChangeSet] = new LocalRepo(Some(DataDir.resolve().resolve("sds-repo")))

  private def seedPatch(id: String, change: SdsChangeSet): Patch[SdsChangeSet] =
    Patch(PatchId(s"seed-$id"), change, Set.empty, Provenance(TrustLevel.HumanReviewed, "seed"), Instant.now(), s"seed: $id")

  private def seed(): Unit =
    repo.store(acetoneBase)
    val mainPatch = seedPatch("main", SdsChangeSet.empty)
    repo.record(mainPatch)
    val mainBranch = repo.branches.create(BranchName("main"))
    repo.branches.update(mainBranch.copy(head = List(mainPatch.id)))

    for (id, substance) <- items if id != "main" do
      repo.store(substance)
      val patch = seedPatch(id, sdsChangeAlgebra.diff(acetoneBase, substance))
      repo.record(patch)
      val branch = repo.branches.create(BranchName(id), from = Some(BranchName("main")))
      repo.branches.update(branch.copy(head = List(patch.id)))

  // Idempotent: a restart against a persisted dataDir must not duplicate
  // branches, since BranchStore/LocalRepo pick up existing state on
  // construction.
  if repo.branches.all.isEmpty then seed()

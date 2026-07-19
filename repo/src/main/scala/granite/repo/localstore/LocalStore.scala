package granite.repo.localstore

import granite.repo.objects.{ObjectId, ObjectStore, InMemoryObjectStore, FileObjectStore}
import granite.repo.patches.{Patch, PatchId}
import granite.repo.branches.{Branch, BranchName, BranchStore}
import granite.repo.persistence.FilePersistence
import granite.repo.timetravel.TimeTravel
import granite.kernel.canonical.Canonicalizer
import granite.kernel.changes.ChangeAlgebra
import java.nio.file.{Files, Path}
import java.time.Instant

/** Repo: the local-first semantic repository workspace, tying together
  * content-addressed objects, patches, and branches (PROMPT.md SS6). Local
  * repositories keep full artifact data; only publication events travel to
  * the sharing ledger (SS7).
  *
  * In-memory by default (`baseDir = None`), matching prior behavior. Pass a
  * `baseDir` to make objects, branches, and the patch log all durable
  * across restarts -- a fresh `LocalRepo` pointed at the same directory
  * picks up exactly where the last one left off.
  */
final class LocalRepo[L, D](baseDir: Option[Path] = None):
  val objects: ObjectStore[L] = baseDir match
    case Some(dir) => new FileObjectStore[L](dir.resolve("objects"))
    case None      => new InMemoryObjectStore[L]

  val branches: BranchStore = new BranchStore(baseDir.map(_.resolve("branches")))

  private val patchLogFile: Option[Path] = baseDir.map { dir =>
    Files.createDirectories(dir)
    dir.resolve("patches.dat")
  }

  private var patchLog: Map[PatchId, Patch[D]] =
    patchLogFile.filter(Files.exists(_))
      .map(f => FilePersistence.deserialize[Map[PatchId, Patch[D]]](Files.readAllBytes(f)))
      .getOrElse(Map.empty)

  def record(patch: Patch[D]): Unit =
    patchLog += (patch.id -> patch)
    patchLogFile.foreach(f => Files.write(f, FilePersistence.serialize(patchLog)))

  def history(branch: BranchName): List[Patch[D]] =
    branches.get(branch).toList.flatMap(_.head).flatMap(patchLog.get)

  /** Just the patches that were actually in effect as of `cutoff` -- e.g.
    * "which amendments applied to this statute on this date." See
    * `granite.repo.timetravel.TimeTravel` for the language-agnostic filter.
    */
  def historyAsOf(branch: BranchName, cutoff: Instant): List[Patch[D]] =
    TimeTravel.historyAsOf(history(branch), cutoff)

  /** Reconstructs `base` as it stood at `cutoff`, folding only the patches
    * recorded at or before that instant -- real point-in-time
    * reconstruction (PROMPT.md SS6's append-only patch log was always
    * capable of this; `history` alone just never filtered by it).
    */
  def reconstructAsOf(branch: BranchName, base: L, cutoff: Instant)(using alg: ChangeAlgebra[L, D]): Either[String, L] =
    TimeTravel.asOf(alg)(base, history(branch), cutoff)

  def snapshot(id: ObjectId): Option[L] = objects.get(id)

  def store(l: L)(using Canonicalizer[L]): ObjectId = objects.put(l)

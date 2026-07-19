package granite.repo.branches

import granite.repo.patches.PatchId
import granite.repo.persistence.FilePersistence
import java.nio.file.{Files, Path}

/** A branch is a named view over a set of accepted changes (PROMPT.md SS6). */
final case class BranchName(value: String) extends AnyVal
final case class Branch(name: BranchName, head: List[PatchId])

/** In-memory by default; pass `persistDir` to make it durable across
  * restarts (one snapshot file of the whole branch map -- branch counts are
  * small enough that per-branch files would be needless complexity).
  */
final class BranchStore(persistDir: Option[Path] = None):
  private val branches = scala.collection.mutable.Map.empty[BranchName, Branch]
  private val snapshotFile: Option[Path] = persistDir.map { dir =>
    Files.createDirectories(dir)
    dir.resolve("branches.dat")
  }

  snapshotFile.filter(Files.exists(_)).foreach { f =>
    branches ++= FilePersistence.deserialize[Map[BranchName, Branch]](Files.readAllBytes(f))
  }

  private def persist(): Unit =
    snapshotFile.foreach(f => Files.write(f, FilePersistence.serialize(branches.toMap)))

  def create(name: BranchName, from: Option[BranchName] = None): Branch =
    val head = from.flatMap(branches.get).map(_.head).getOrElse(Nil)
    val b = Branch(name, head)
    branches.update(name, b)
    persist()
    b

  def get(name: BranchName): Option[Branch] = branches.get(name)
  def update(b: Branch): Unit = { branches.update(b.name, b); persist() }
  def all: List[Branch] = branches.values.toList

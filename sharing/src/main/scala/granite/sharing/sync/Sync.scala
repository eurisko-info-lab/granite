package granite.sharing.sync

import granite.kernel.changes.PathedChange
import granite.repo.patches.Patch
import granite.repo.merge.{Merge, MergeResult}

/** Repos synchronize by exchanging semantic patches and resolving typed
  * conflicts (PROMPT.md SS7 step 9) -- built directly on repo/merge.
  */
object Sync:
  def exchange[D](local: List[Patch[D]], remote: List[Patch[D]])
                  (using pc: PathedChange[D]): MergeResult[D] =
    val common     = local.map(_.id).toSet.intersect(remote.map(_.id).toSet)
    val localOnly  = local.filterNot(p => common.contains(p.id))
    val remoteOnly = remote.filterNot(p => common.contains(p.id))
    val base       = local.filter(p => common.contains(p.id))
    Merge(base, remoteOnly, localOnly)

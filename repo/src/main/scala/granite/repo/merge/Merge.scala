package granite.repo.merge

import granite.kernel.changes.PathedChange
import granite.repo.patches.Patch
import granite.repo.conflicts.Conflict

enum MergeResult[D]:
  case Merged(patches: List[Patch[D]])
  case Conflicted(patches: List[Patch[D]], conflicts: List[Conflict])

/** Independent changes commute; changes touching the same path are typed
  * semantic conflicts, not opaque line diffs (PROMPT.md SS6, SS21). Works
  * generically over any pathed change language DL.
  */
object Merge:
  def apply[D](base: List[Patch[D]], theirs: List[Patch[D]], ours: List[Patch[D]])
              (using pc: PathedChange[D]): MergeResult[D] =
    val oursPaths   = ours.flatMap(p => pc.pathsTouched(p.change)).toSet
    val theirsPaths = theirs.flatMap(p => pc.pathsTouched(p.change)).toSet
    val overlap = oursPaths.intersect(theirsPaths)

    if overlap.isEmpty then
      MergeResult.Merged(base ++ ours ++ theirs)
    else
      val conflicts = overlap.toList.map { path =>
        Conflict(
          path,
          ours.filter(p => pc.pathsTouched(p.change).contains(path)).map(_.id),
          theirs.filter(p => pc.pathsTouched(p.change).contains(path)).map(_.id)
        )
      }
      MergeResult.Conflicted(base ++ ours ++ theirs, conflicts)

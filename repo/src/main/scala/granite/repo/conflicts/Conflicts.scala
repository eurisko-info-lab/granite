package granite.repo.conflicts

import granite.repo.patches.PatchId

/** Conflicts are typed semantic objects, not text markers (PROMPT.md SS6, SS21). */
final case class Conflict(path: String, oursPatches: List[PatchId], theirsPatches: List[PatchId])

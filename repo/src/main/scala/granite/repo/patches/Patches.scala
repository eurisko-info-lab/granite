package granite.repo.patches

import granite.kernel.evidence.Provenance
import java.time.Instant

/** The fundamental unit of a GRANITE repository is not a file diff -- it is
  * a typed change in DL, wrapped here with dependency and provenance
  * metadata (PROMPT.md SS6).
  */
final case class PatchId(hash: String) extends AnyVal

final case class Patch[D](
  id: PatchId,
  change: D,
  dependsOn: Set[PatchId],
  provenance: Provenance,
  createdAt: Instant,
  message: String
)

final case class ChangeSet[D](patches: List[Patch[D]])

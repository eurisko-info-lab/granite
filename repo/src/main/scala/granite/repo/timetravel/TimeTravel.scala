package granite.repo.timetravel

import granite.kernel.changes.ChangeAlgebra
import granite.repo.patches.Patch
import java.time.Instant

/** Reconstructs an object language value as it stood at any point in the
  * past, by folding only the patches recorded at or before a cutoff instant
  * -- generic over any `ChangeAlgebra[L, D]` (PROMPT.md SS6): every patch
  * already carries a real `createdAt: Instant`, but nothing in `repo` used
  * to filter by it -- `LocalRepo.history` always folded the entire branch.
  * This is the first consumer that treats `createdAt` as a query dimension
  * instead of just an audit timestamp.
  *
  * `patches` is expected in the same order `LocalRepo.history` returns it
  * (the branch's own accepted order, already the compose order every other
  * repo consumer -- Merge, Rebase -- relies on); this function only
  * additionally filters that list by `cutoff`, it never reorders it.
  */
object TimeTravel:
  def historyAsOf[D](patches: List[Patch[D]], cutoff: Instant): List[Patch[D]] =
    patches.filter(p => !p.createdAt.isAfter(cutoff))

  def asOf[L, D](alg: ChangeAlgebra[L, D])(base: L, patches: List[Patch[D]], cutoff: Instant): Either[String, L] =
    val composed = historyAsOf(patches, cutoff).map(_.change).foldLeft(alg.empty)(alg.compose)
    alg.apply(base, composed)

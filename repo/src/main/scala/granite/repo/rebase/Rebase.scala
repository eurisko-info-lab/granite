package granite.repo.rebase

import granite.kernel.changes.{ChangeAlgebra, PathedChange}

final case class RebaseOutcome[D](rebased: D, conflictedPaths: Set[String])

/** Implements PROMPT.md SS13's ShadowDocument rebase laws generically over
  * any object language L and its free changes language D.
  */
object Rebase:
  /** effective(base, overlay) */
  def effective[L, D](alg: ChangeAlgebra[L, D])(base: L, overlay: D): Either[String, L] =
    alg.apply(base, overlay)

  /** rebase(oldBase, newBase, overlay). An overlay only ever contains the
    * paths the shadow explicitly overrides, never the inherited ones -- so
    * replaying it verbatim against newBase already satisfies both rebase
    * laws: non-overridden paths flow from newBase, overridden paths keep
    * the shadow's own value. What still needs detecting is whether the
    * base's own change touched a path the shadow also overrides -- that is
    * the "base changed underneath" semantic conflict from SS13.
    */
  def rebase[L, D](alg: ChangeAlgebra[L, D])(oldBase: L, newBase: L, overlay: D)
                   (using pc: PathedChange[D]): RebaseOutcome[D] =
    val baseChange = alg.diff(oldBase, newBase)
    val conflicted = pc.pathsTouched(baseChange).intersect(pc.pathsTouched(overlay))
    RebaseOutcome(overlay, conflicted)

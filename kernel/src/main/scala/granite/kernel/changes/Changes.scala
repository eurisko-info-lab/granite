package granite.kernel.changes

/** For every language L there is a free changes language DL (PROMPT.md SS5).
  * ChangeAlgebra[L, D] packages applyL / composeD / emptyD / diffL for a
  * given object language L and its change language D.
  */
trait ChangeAlgebra[L, D]:
  def empty: D
  def apply(l: L, d: D): Either[String, L]
  def compose(a: D, b: D): D
  def diff(before: L, after: L): D
  def isIndependent(a: D, b: D): Boolean

/** A change language is "pathed" when every change can report which paths of
  * the object it touches. This is the minimal capability repo/merge and
  * repo/rebase need to decide commuting vs. conflicting changes generically,
  * without knowing anything about the concrete language L.
  */
trait PathedChange[D]:
  def pathsTouched(d: D): Set[String]

object ChangeLaws:
  def identity[L, D](alg: ChangeAlgebra[L, D], x: L): Boolean =
    alg.apply(x, alg.empty) == Right(x)

  def associativeApply[L, D](alg: ChangeAlgebra[L, D], x: L, a: D, b: D): Boolean =
    val viaSequential = alg.apply(x, a).flatMap(alg.apply(_, b))
    val viaComposed   = alg.apply(x, alg.compose(a, b))
    viaSequential == viaComposed

  /** Independent changes commute (PROMPT.md SS5) means they reach the same
    * resulting state regardless of order -- not that the composed DL terms
    * are structurally identical. A list-based DL like SDS-Changes keeps
    * insertion order in composeD, so two composed terms with swapped
    * argument order are different values that must still apply to the same
    * effect; hence this checks effect equality against a witness x.
    */
  def commuteIfIndependent[L, D](alg: ChangeAlgebra[L, D], x: L, a: D, b: D): Boolean =
    !alg.isIndependent(a, b) || alg.apply(x, alg.compose(a, b)) == alg.apply(x, alg.compose(b, a))

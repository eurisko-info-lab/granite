package granite.examples.law.languages

import granite.kernel.changes.{ChangeAlgebra, PathedChange}
import granite.kernel.canonical.Canonicalizer
import java.nio.charset.StandardCharsets

private def pathOf(c: LawChange): String = c match
  case EnactSection(s)         => s"/section/${s.number}"
  case AmendSection(number, _) => s"/section/$number"
  case RepealSection(number)   => s"/section/$number"

private def pathsOf(cs: LawChangeSet): Set[String] = cs.changes.map(pathOf).toSet

/** `diff` only ever reconstructs enactments/amendments from comparing two
  * full statutes (present-in-after, differing-or-new) -- exactly
  * `sdsChangeAlgebra`/`pkiChangeAlgebra`'s own convention. It cannot
  * reconstruct a *repeal* this way (a section missing from `after` looks
  * identical whether it was repealed or simply never existed on `after`'s
  * side of the comparison) -- real repeals are only ever recorded as an
  * authored `RepealSection` change in a patch, never inferred after the
  * fact. This is exactly why `repo/timetravel` -- replaying the real,
  * authored patch history -- matters here: the point-in-time
  * reconstruction this whole pack exists to demonstrate depends on that
  * authored history being available, not just a before/after value diff.
  */
given lawChangeAlgebra: ChangeAlgebra[Statute, LawChangeSet] with
  def empty: LawChangeSet = LawChangeSet.empty

  def apply(l: Statute, d: LawChangeSet): Either[String, Statute] =
    LawInterpreter.apply(l, d).left.map(_.toString)

  def compose(a: LawChangeSet, b: LawChangeSet): LawChangeSet = LawChangeSet(a.changes ++ b.changes)

  def diff(before: Statute, after: Statute): LawChangeSet =
    val changes = after.sections.toList.collect {
      case (number, section) if before.sections.get(number) != Some(section) =>
        if before.sections.contains(number) then AmendSection(number, section.text) else EnactSection(section)
    }
    LawChangeSet(changes)

  def isIndependent(a: LawChangeSet, b: LawChangeSet): Boolean =
    pathsOf(a).intersect(pathsOf(b)).isEmpty

given lawPathedChange: PathedChange[LawChangeSet] with
  def pathsTouched(d: LawChangeSet): Set[String] = pathsOf(d)

given lawCanonicalizer: Canonicalizer[Statute] with
  def canonicalBytes(a: Statute): Array[Byte] =
    val sb = new StringBuilder
    sb.append(a.name).append('|')
    for (number, s) <- a.sections.toList.sortBy(_._1) do
      sb.append(s"[$number:${s.heading}]").append(s.text).append(';')
    sb.toString.getBytes(StandardCharsets.UTF_8)

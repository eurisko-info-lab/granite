package granite.examples.sds.languages

import granite.kernel.changes.{ChangeAlgebra, PathedChange}
import granite.kernel.canonical.Canonicalizer
import java.nio.charset.StandardCharsets

private def pathOf(c: SdsChange): String = c match
  case SetField(sec, field, _)      => s"/section/$sec/$field"
  case OverridePath(sec, field, _)  => s"/section/$sec/$field"
  case AddSection(s)                => s"/section/${s.number}"
  case RemoveSection(n)             => s"/section/$n"
  case AddSentence(sec, phrase)     => s"/section/$sec/sentence/$phrase"

private def pathsOf(cs: SdsChangeSet): Set[String] = cs.changes.map(pathOf).toSet

/** ChangeAlgebra instance wiring SDS-Changes into the generic kernel/repo
  * machinery: applyL, composeD, emptyD, diffL (PROMPT.md SS5).
  */
given sdsChangeAlgebra: ChangeAlgebra[Substance, SdsChangeSet] with
  def empty: SdsChangeSet = SdsChangeSet.empty

  def apply(l: Substance, d: SdsChangeSet): Either[String, Substance] =
    SdsInterpreter.apply(l, d).left.map(_.toString)

  def compose(a: SdsChangeSet, b: SdsChangeSet): SdsChangeSet = SdsChangeSet(a.changes ++ b.changes)

  def diff(before: Substance, after: Substance): SdsChangeSet =
    val changes = for
      (num, afterSection) <- after.sections.toList
      beforeSection = before.sections.get(num)
      (fieldName, value) <- afterSection.fields
      if beforeSection.flatMap(_.fields.get(fieldName)) != Some(value)
    yield SetField(num, fieldName, value)
    SdsChangeSet(changes)

  def isIndependent(a: SdsChangeSet, b: SdsChangeSet): Boolean =
    pathsOf(a).intersect(pathsOf(b)).isEmpty

given sdsPathedChange: PathedChange[SdsChangeSet] with
  def pathsTouched(d: SdsChangeSet): Set[String] = pathsOf(d)

/** Canonicalizer instance: deterministic (key-sorted) byte serialization so
  * equal substances always hash identically (PROMPT.md SS17, repo/objects).
  */
given sdsCanonicalizer: Canonicalizer[Substance] with
  def canonicalBytes(a: Substance): Array[Byte] =
    val sb = new StringBuilder
    sb.append(a.name).append('|').append(a.identity).append('|')
    for (num, sec) <- a.sections.toList.sortBy(_._1) do
      sb.append(s"[$num:${sec.title}]")
      for (k, v) <- sec.fields.toList.sortBy(_._1) do sb.append(s"$k=$v;")
      for s <- sec.sentences do sb.append(s"sentence:$s;")
    sb.toString.getBytes(StandardCharsets.UTF_8)

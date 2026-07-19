package granite.examples.law.languages

import granite.kernel.judgments.{Judgment, JudgmentResult, Severity}

/** A real, recurring legal-drafting defect: a section's text cites another
  * section by number ("as defined in Section 3") that no longer exists --
  * typically because a later amendment repealed the section being cited
  * without updating everything that referenced it. This is exactly the
  * kind of defect that only shows up when you reconstruct the statute at a
  * *specific* point in time (`repo/timetravel`): the citation was valid
  * when Section 7 was first enacted, and only becomes dangling after a
  * later repeal -- a static check against the current statute alone would
  * never reveal that history.
  */
object CitationJudgment extends Judgment[Statute]:
  val name = "citation-check"

  private val citation = """Section (\S+)""".r

  def check(statute: Statute): List[JudgmentResult] =
    for
      (number, section) <- statute.sections.toList
      m <- citation.findAllMatchIn(section.text)
      cited = m.group(1).stripSuffix(".").stripSuffix(",")
      if !statute.sections.contains(cited)
    yield JudgmentResult(
      s"/section/$number",
      Severity.Error,
      s"Section $number cites Section $cited, which does not exist in this version of the statute"
    )

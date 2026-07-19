package granite.examples.sds.languages

import granite.kernel.judgments.{Judgment, JudgmentResult, Severity}

/** J(SDS) for mixtures: ingredient shares must sum to (approximately) 100%,
  * regardless of which ingredients are confidential -- confidentiality
  * redacts *disclosure*, never the underlying arithmetic the artifact is
  * checked against.
  */
object CompositionJudgment extends Judgment[Substance]:
  val name = "composition-check"
  private val tolerance = 0.5

  def check(doc: Substance): List[JudgmentResult] =
    for
      (num, section) <- doc.sections.toList
      (fieldName, field) <- section.fields
      result <- field match
        case CompositionField(composition) =>
          val total = composition.totalPercent
          if math.abs(total - 100.0) > tolerance then
            List(JudgmentResult(s"/section/$num/$fieldName", Severity.Error,
              f"composition sums to $total%.2f%%, expected ~100%%"))
          else Nil
        case _ => Nil
    yield result

package granite.kernel.judgments

enum Severity:
  case Error, Warning, Info

final case class JudgmentResult(path: String, severity: Severity, message: String)

/** J(L): a named validator over an object language L (PROMPT.md SS4). */
trait Judgment[L]:
  def name: String
  def check(l: L): List[JudgmentResult]

object Judgment:
  def combine[L](judgments: List[Judgment[L]])(l: L): List[JudgmentResult] =
    judgments.flatMap(_.check(l))

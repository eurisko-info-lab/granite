package granite.kernel.evidence

/** Trust levels every artifact and change carries (PROMPT.md SS8). AI output
  * always lands at one of the ai* levels and is never auto-promoted.
  */
enum TrustLevel:
  case KernelChecked, RuleValidated, Tested, HumanReviewed, External,
       AiSuggested, AiExtracted, AiTranslatedDraft, UnsafeTrust, Rejected

final case class TrustPolicy(
  requiresHumanReview: Set[TrustLevel] = Set(
    TrustLevel.AiSuggested, TrustLevel.AiExtracted, TrustLevel.AiTranslatedDraft, TrustLevel.UnsafeTrust
  )
):
  def canAutoCommit(level: TrustLevel): Boolean =
    level != TrustLevel.Rejected && !requiresHumanReview.contains(level)

final case class Provenance(trust: TrustLevel, author: String, note: Option[String] = None)

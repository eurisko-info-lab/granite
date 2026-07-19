package granite.examples.sds.languages

/** Translation states (PROMPT.md SS15). Regulated phrases resolve from an
  * official corpus and are never "stale"; free-text translations are, once
  * their English source changes underneath them.
  */
enum TranslationState:
  case OfficialCorpus, HumanReviewed, AiDraft, StaleBecauseSourceChanged, Rejected

final case class TranslatedText(text: String, translatedFromHash: String, state: TranslationState)

object Multilingual:
  /** When the English source free text changes, dependent translations
    * become stale unless they are official phrase references (SS15, SS20
    * "Multilingual staleness" scenario).
    */
  def restale(current: Map[Locale, TranslatedText], newEnglishHash: String): Map[Locale, TranslatedText] =
    current.map {
      case (Locale.En, t) => Locale.En -> t
      case (loc, t) if t.state == TranslationState.OfficialCorpus => loc -> t
      case (loc, t) if t.translatedFromHash == newEnglishHash => loc -> t
      case (loc, t) => loc -> t.copy(state = TranslationState.StaleBecauseSourceChanged)
    }

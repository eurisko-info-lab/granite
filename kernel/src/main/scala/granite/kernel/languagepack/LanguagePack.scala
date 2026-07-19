package granite.kernel.languagepack

import granite.kernel.meta.LanguageDef
import granite.kernel.grammar.Surface
import granite.kernel.changes.ChangeAlgebra
import granite.kernel.judgments.Judgment
import granite.kernel.evidence.TrustPolicy
import granite.kernel.projections.Projection

/** The core record every GRANITE language is packaged as (PROMPT.md SS4):
  * object language L, free changes language D, its surfaces, judgments,
  * projection, and trust policy, bundled as one addressable unit.
  */
final case class LanguagePack[L, D](
  name: String,
  version: String,
  languageDef: LanguageDef,
  changes: ChangeAlgebra[L, D],
  surfaces: Map[String, Surface[L]],
  judgments: List[Judgment[L]],
  projection: Projection[L],
  trustPolicy: TrustPolicy
)

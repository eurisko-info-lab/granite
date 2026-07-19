# AI in GRANITE (this implementation)

PROMPT.md SS9's doctrine: "AI proposes. GRANITE disposes." AI output is
never committed as authoritative automatically.

What's implemented:

- `kernel/evidence.TrustLevel` includes `AiSuggested`, `AiExtracted`, and
  `AiTranslatedDraft` alongside `KernelChecked`, `HumanReviewed`, etc.
- `kernel/evidence.TrustPolicy.canAutoCommit` returns `false` for all three
  AI trust levels (and for `UnsafeTrust`/`Rejected`) by default -- see the
  "AI proposal" acceptance test, which builds a `Patch[SdsChangeSet]` with
  `Provenance(TrustLevel.AiSuggested, ...)` and asserts it cannot auto-commit.
- `studio/frontend/aireview/AiReview.scala` is the panel a human reviewer
  would use to clear judgment findings before promoting a candidate change.

What's not implemented: an actual model call. There is no LLM integration in
this prototype -- "AI-suggested" here means "a `Patch` constructed with
`TrustLevel.AiSuggested` provenance," which is enough to exercise the trust
policy and the review-gating doctrine without depending on an external
model. Wiring a real proposal generator (e.g. legacy-document extraction or
translation drafting per SS9) would plug in at the same point: it would
produce a `Candidate SdsChangeSet` with AI provenance, subject to the same
`TrustPolicy` gate.

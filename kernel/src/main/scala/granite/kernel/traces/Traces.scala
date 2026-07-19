package granite.kernel.traces

import java.time.Instant

/** T(L): a trace of what happened to produce/validate an artifact -- the
  * spine of the audit trail (PROMPT.md SS6, SS8).
  */
final case class TraceEvent(at: Instant, actor: String, action: String, detail: String)

final case class Trace(events: List[TraceEvent]):
  def append(e: TraceEvent): Trace = Trace(events :+ e)

object Trace:
  def empty: Trace = Trace(Nil)

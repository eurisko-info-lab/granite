package granite.examples.sds.languages

import granite.kernel.judgments.{Judgment, JudgmentResult, Severity}

/** J(SDS): rejects quantities entered under the wrong physical dimension,
  * e.g. LD50 = 56 C (PROMPT.md SS16, SS20 "Units" scenario).
  */
object UnitJudgment extends Judgment[Substance]:
  val name = "unit-check"

  private val expectedKind: Map[String, String] = Map(
    "LD50" -> "mass_per_body_mass",
    "LD50Dermal" -> "mass_per_body_mass",
    "boilingPoint" -> "temperature",
    "flashPoint" -> "temperature",
    "meltingPoint" -> "temperature",
    "autoIgnitionTemperature" -> "temperature"
  )

  def check(doc: Substance): List[JudgmentResult] =
    for
      (num, section) <- doc.sections.toList
      (fieldName, field) <- section.fields
      expected <- expectedKind.get(fieldName).toList
      result <- field match
        case QuantityField(q, _) if kindOf(q) != expected =>
          List(JudgmentResult(s"/section/$num/$fieldName", Severity.Error,
            s"$fieldName requires $expected, got ${kindOf(q)}"))
        case _ => Nil
    yield result

  private def kindOf(q: Quantity): String = q match
    case _: Temperature      => "temperature"
    case _: MassPerBodyMass  => "mass_per_body_mass"
    case _: Percentage       => "percentage"

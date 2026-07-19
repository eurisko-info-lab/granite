package granite.studio.frontend.renderpreview

import com.raquo.laminar.api.L.*
import granite.studio.frontend.Http
import granite.studio.protocol.RenderResultDto
import scala.concurrent.ExecutionContext.Implicits.global
import com.raquo.laminar.codecs.StringAsIsCodec
import scala.util.{Success, Failure}

private val srcDoc = htmlAttr("srcdoc", StringAsIsCodec)

/** Render preview (PROMPT.md SS10, SS17): renders the selected substance to
  * the SDS_Rendered_PDF surface (here, HTML) and shows the hashes the
  * rendered artifact carries. The audience toggle demonstrates that
  * confidential composition is redacted only at render time -- switch from
  * Public to Internal/Regulator on a mixture with a trade-secret ingredient
  * (e.g. "Acetone Cleaning Solvent PRO") to see the exact recipe appear.
  *
  * "Compare against Acetone" is off by default: the plain render is exactly
  * this item's own real data, nothing invented -- a real regulatory
  * document must not silently include a different substance's data with no
  * indication. Checking it adds `?base=main`, which renders the same
  * merged, change-colored preview `ReportShapeView` shows (added/replaced/
  * inherited/deleted), useful for spotting gaps before publishing, but
  * never the default.
  */
object RenderPreview:
  // Matches granite.examples.sds.languages.Locale (27 languages: the 24
  // official EU languages per current CLP/REACH regulation, plus Norwegian,
  // Icelandic, and Ukrainian) -- kept in sync by hand since the frontend
  // has no reflection access to the backend's Scala enum.
  private val locales: List[(String, String)] = List(
    "en" -> "English", "fr" -> "French", "bg" -> "Bulgarian", "cs" -> "Czech", "da" -> "Danish",
    "de" -> "German", "el" -> "Greek", "es" -> "Spanish", "et" -> "Estonian", "fi" -> "Finnish",
    "ga" -> "Irish", "hr" -> "Croatian", "hu" -> "Hungarian", "is" -> "Icelandic", "it" -> "Italian",
    "lt" -> "Lithuanian", "lv" -> "Latvian", "mt" -> "Maltese", "nl" -> "Dutch", "no" -> "Norwegian",
    "pl" -> "Polish", "pt" -> "Portuguese", "ro" -> "Romanian", "sk" -> "Slovak", "sl" -> "Slovenian",
    "sv" -> "Swedish", "uk" -> "Ukrainian"
  )

  def apply(selectedItem: Var[String]): Element =
    val localeVar = Var("en")
    val audienceVar = Var("public")
    val compareVar = Var(false)
    val resultVar = Var[Option[RenderResultDto]](None)

    div(
      cls("render-preview"),
      selectedItem.signal.combineWith(localeVar.signal, audienceVar.signal, compareVar.signal) --> { case (item, locale, audience, compare) =>
        val baseParam = if compare then "&base=main" else ""
        Http.getJson[RenderResultDto](s"/api/render/$item?locale=$locale&audience=$audience$baseParam").onComplete {
          case Success(r) => resultVar.set(Some(r))
          case Failure(_) => resultVar.set(None)
        }
      },
      h3("Render preview"),
      div(
        span("Locale: "),
        select(
          controlled(value <-- localeVar.signal, onChange.mapToValue --> localeVar),
          locales.map((code, name) => option(value := code, name))
        ),
        span(" | Audience: "),
        button("Public", onClick --> (_ => audienceVar.set("public"))),
        button("Regulator", onClick --> (_ => audienceVar.set("regulator"))),
        button("Internal", onClick --> (_ => audienceVar.set("internal"))),
        span(" | "),
        label(
          input(typ("checkbox"), checked <-- compareVar.signal, onClick.mapToChecked --> compareVar),
          " Compare against Acetone"
        )
      ),
      child <-- resultVar.signal.map {
        case None => p("Loading...")
        case Some(r) =>
          div(
            cls("render-preview-result"),
            p(s"document hash: ${r.documentHash}"),
            p(s"phrase corpus hash: ${r.phraseCorpusHash}"),
            p(s"template hash: ${r.templateHash} / renderer hash: ${r.rendererHash}"),
            iframe(idAttr := "render-frame", srcDoc := r.html)
          )
      }
    )

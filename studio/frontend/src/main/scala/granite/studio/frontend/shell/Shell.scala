package granite.studio.frontend.shell

import com.raquo.laminar.api.L.*
import granite.studio.frontend.explorer.Explorer
import granite.studio.frontend.inspector.Inspector
import granite.studio.frontend.validationpanel.ValidationPanel
import granite.studio.frontend.renderpreview.RenderPreview
import granite.studio.frontend.historypanel.HistoryPanel
import granite.studio.frontend.diffview.DiffView
import granite.studio.frontend.mergeview.MergeView
import granite.studio.frontend.aireview.AiReview
import granite.studio.frontend.sharingpanel.SharingPanel
import granite.studio.frontend.pkipanel.PkiTutorialPanel
import granite.studio.frontend.encryptionpanel.EncryptionPanel
import granite.studio.frontend.reportshapeview.ReportShapeView
import granite.studio.frontend.timetravelview.TimeTravelView
import granite.studio.protocol.SdsTutorialReportDto

/** GRANITE Studio shell (PROMPT.md SS10): the generic workbench shell that
  * hosts every panel over the active language pack. Three language packs
  * are wired in, in their real build-dependency order (see build.sbt) --
  * PKI/Core (built first), Law/Core (built second, depends on PKI), SDS/Core
  * (built third, depends on Law, the user-facing flagship) -- switchable via
  * the workspace selector, whose button order matches that same PKI / Law /
  * SDS chain. All three are driven by the same generic Explorer/Inspector/
  * ValidationPanel components (just pointed at a different `apiBase`:
  * "/api/pki", "/api/law", or "/api/sds", all served by the same generic
  * LanguagePackApi on the backend), proving those panels are not
  * SDS-specific. Law/Core additionally gets its own "Time Travel" tab --
  * the one capability (point-in-time reconstruction) none of the generic
  * panels can show.
  */
object Shell:
  private val sdsTabs = List("Inspector", "Validation", "Render preview", "Confidentiality", "History", "Diff", "Merge", "AI review", "Sharing")
  private val pkiTabs = List("Inspector", "Validation", "PKI tutorial")
  private val lawTabs = List("Inspector", "Validation", "Time Travel")

  def appElement(): Element =
    val workspaceMode = Var("sds") // "sds" | "pki" | "law"

    val sdsSelectedItem = Var("acetone-pure")
    val sdsSelectedPath = Var("/")
    val sdsSelectedReport = Var[Option[String]](None)
    val tutorialReport = Var[Option[SdsTutorialReportDto]](None)

    val pkiSelectedItem = Var("registry")
    val pkiSelectedPath = Var("/")

    val lawSelectedItem = Var("model-chemical-safety-act")
    val lawSelectedPath = Var("/")

    val activeTab = Var(sdsTabs.head)

    div(
      idAttr := "shell",
      div(
        idAttr := "explorer",
        div(
          cls("workspace-toggle"),
          button("PKI", cls.toggle("active") <-- workspaceMode.signal.map(_ == "pki"), onClick --> (_ => { workspaceMode.set("pki"); activeTab.set(pkiTabs.head) })),
          button("Law", cls.toggle("active") <-- workspaceMode.signal.map(_ == "law"), onClick --> (_ => { workspaceMode.set("law"); activeTab.set(lawTabs.head) })),
          button("SDS", cls.toggle("active") <-- workspaceMode.signal.map(_ == "sds"), onClick --> (_ => { workspaceMode.set("sds"); activeTab.set(sdsTabs.head) }))
        ),
        hr(),
        child <-- workspaceMode.signal.map {
          case "pki" => Explorer(pkiSelectedItem, apiBase = "/api/pki")
          case "law" => Explorer(lawSelectedItem, apiBase = "/api/law")
          case _     => Explorer(sdsSelectedItem, sdsSelectedReport, apiBase = "/api/sds")
        }
      ),
      div(
        idAttr := "main",
        div(
          idAttr := "tabs",
          children <-- workspaceMode.signal.map { mode =>
            val tabs = mode match
              case "pki" => pkiTabs
              case "law" => lawTabs
              case _     => sdsTabs
            tabs.map(t => button(t, cls("tab-btn"), cls.toggle("active") <-- activeTab.signal.map(_ == t), onClick --> (_ => activeTab.set(t))))
          }
        ),
        div(
          idAttr := "content",
          sdsSelectedItem.signal --> (_ => sdsSelectedPath.set("/")),
          pkiSelectedItem.signal --> (_ => pkiSelectedPath.set("/")),
          lawSelectedItem.signal --> (_ => lawSelectedPath.set("/")),
          child <-- workspaceMode.signal.combineWith(activeTab.signal, sdsSelectedReport.signal).map {
            case ("pki", "Inspector", _)   => Inspector(pkiSelectedItem, pkiSelectedPath, apiBase = "/api/pki")
            case ("pki", "Validation", _) => ValidationPanel(pkiSelectedItem, apiBase = "/api/pki")
            case ("pki", "PKI tutorial", _) => PkiTutorialPanel()
            case ("law", "Inspector", _)  => Inspector(lawSelectedItem, lawSelectedPath, apiBase = "/api/law")
            case ("law", "Validation", _) => ValidationPanel(lawSelectedItem, apiBase = "/api/law")
            case ("law", "Time Travel", _) => TimeTravelView(lawSelectedItem)
            case (_, "Inspector", Some(reportId)) => ReportShapeView(Val(reportId), sdsSelectedItem.signal)
            case (_, "Inspector", None)      => Inspector(sdsSelectedItem, sdsSelectedPath, apiBase = "/api/sds")
            case (_, "Validation", _)     => ValidationPanel(sdsSelectedItem, apiBase = "/api/sds")
            case (_, "Render preview", _) => RenderPreview(sdsSelectedItem)
            case (_, "Confidentiality", _) => EncryptionPanel()
            case (_, "History", _)        => HistoryPanel()
            case (_, "Diff", _)           => DiffView()
            case (_, "Merge", _)          => MergeView()
            case (_, "AI review", _)      => AiReview()
            case (_, "Sharing", _)        => SharingPanel(tutorialReport)
            case _                     => div()
          }
        )
      )
    )

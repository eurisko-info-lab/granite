package granite.studio.backend

import cats.effect.{IO, IOApp, ExitCode}
import cats.data.OptionT
import cats.syntax.semigroupk.*
import com.comcast.ip4s.*
import fs2.io.file.Path as Fs2Path
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.ember.server.EmberServerBuilder
import org.http4s.server.Router
import org.http4s.headers.`Content-Type`
import granite.studio.backend.auth.{AuthApi, Users}
import granite.examples.sds.corpora.PhraseCorpus

/** GRANITE Studio server (PROMPT.md SS10): serves the generic Studio API
  * over the SDS language pack, plus the SDS/UI frontend -- Scala.js today,
  * compiled toward WebAssembly as its Wasm backend matures.
  */
object Main extends IOApp:

  private val indexHtml: String =
    """<!doctype html>
      |<html lang="en">
      |<head>
      |  <meta charset="utf-8">
      |  <title>GRANITE Studio -- SDS</title>
      |  <style>
      |    :root {
      |      color-scheme: dark;
      |      --bg: #16171a;
      |      --bg-elevated: #1c1e22;
      |      --bg-hover: #24262b;
      |      --border: #2c2f36;
      |      --text: #e6e7ea;
      |      --text-muted: #9299a6;
      |      --accent: #5b8cff;
      |      --accent-soft: rgba(91, 140, 255, 0.16);
      |      --danger: #ff6b6b;
      |      --danger-soft: rgba(255, 107, 107, 0.12);
      |      --warning: #f5b942;
      |      --warning-soft: rgba(245, 185, 66, 0.12);
      |      --success: #4caf82;
      |      --success-soft: rgba(76, 175, 130, 0.14);
      |      --radius: 8px;
      |      --font: -apple-system, BlinkMacSystemFont, "Segoe UI", system-ui, sans-serif;
      |    }
      |    * { box-sizing: border-box; }
      |    body {
      |      font-family: var(--font); margin: 0; display: flex; height: 100vh;
      |      background: var(--bg); color: var(--text); font-size: 14px;
      |    }
      |    #app { display: flex; flex: 1; min-width: 0; height: 100%; }
      |    #shell { display: flex; flex: 1; min-width: 0; height: 100%; }
      |    #explorer {
      |      width: 240px; flex-shrink: 0; border-right: 1px solid var(--border);
      |      overflow-y: auto; padding: 12px; background: var(--bg-elevated);
      |      display: flex; flex-direction: column; gap: 10px;
      |    }
      |    #explorer h3 {
      |      margin: 4px 0 0; font-size: 11px; font-weight: 700;
      |      text-transform: uppercase; letter-spacing: 0.08em; color: var(--text-muted);
      |    }
      |    .workspace-toggle {
      |      display: flex; gap: 4px; padding: 3px;
      |      background: var(--bg); border: 1px solid var(--border); border-radius: var(--radius);
      |    }
      |    .workspace-toggle button {
      |      flex: 1; border: none; background: transparent; color: var(--text-muted);
      |      padding: 6px 10px; border-radius: 6px; font-size: 12px; font-weight: 600; letter-spacing: 0.02em;
      |    }
      |    .workspace-toggle button:hover { color: var(--text); }
      |    .workspace-toggle button.active { background: var(--accent); color: white; }
      |    #main { flex: 1; display: flex; flex-direction: column; overflow: hidden; min-width: 0; }
      |    #tabs {
      |      border-bottom: 1px solid var(--border); padding: 10px 16px;
      |      display: flex; gap: 4px; flex-wrap: wrap; background: var(--bg-elevated);
      |    }
      |    .tab-btn {
      |      border: 1px solid transparent; background: transparent; color: var(--text-muted);
      |      padding: 6px 12px; border-radius: 6px; font-size: 13px; font-weight: 500; cursor: pointer;
      |    }
      |    .tab-btn:hover { background: var(--bg-hover); color: var(--text); }
      |    .tab-btn.active { background: var(--accent-soft); color: var(--accent); font-weight: 600; }
      |    #content { flex: 1; overflow-y: auto; padding: 20px 24px; }
      |    #content h3 { margin-top: 0; font-size: 16px; }
      |    #content h4 {
      |      font-size: 12px; text-transform: uppercase; letter-spacing: 0.05em;
      |      color: var(--text-muted); margin-bottom: 8px;
      |    }
      |    button {
      |      cursor: pointer; font-family: var(--font); background: var(--bg-hover); color: var(--text);
      |      border: 1px solid var(--border); border-radius: 6px; padding: 6px 12px; font-size: 13px;
      |    }
      |    button:hover { border-color: var(--accent); color: var(--accent); }
      |    button:active { transform: translateY(1px); }
      |    select, input {
      |      background: var(--bg-elevated); color: var(--text); border: 1px solid var(--border);
      |      border-radius: 6px; padding: 5px 8px; font-size: 13px; font-family: var(--font);
      |    }
      |    select:focus, input:focus { outline: none; border-color: var(--accent); }
      |    .item {
      |      padding: 7px 10px; cursor: pointer; border-radius: 6px; color: var(--text);
      |      display: flex; align-items: center; gap: 8px; font-size: 13px;
      |    }
      |    .item:hover { background: var(--bg-hover); }
      |    .item.selected { background: var(--accent-soft); color: var(--accent); font-weight: 600; }
      |    .item-icon { font-size: 14px; opacity: 0.85; }
      |    .breadcrumb { margin-bottom: 8px; }
      |    .breadcrumb a { color: var(--accent); text-decoration: none; font-size: 13px; }
      |    .breadcrumb a:hover { text-decoration: underline; }
      |    .panel-row { display: flex; gap: 24px; flex-wrap: wrap; align-items: flex-start; }
      |    .tree-col { width: 220px; flex-shrink: 0; }
      |    .form-col { flex: 1; min-width: 280px; }
      |    table { border-collapse: collapse; width: 100%; font-size: 13px; }
      |    table td, table th {
      |      border-bottom: 1px solid var(--border); padding: 8px 10px; text-align: left; vertical-align: top;
      |    }
      |    table tr:hover td { background: var(--bg-elevated); }
      |    .finding-error, .finding-warning {
      |      padding: 8px 12px; border-radius: 6px; margin-bottom: 6px; font-size: 13px;
      |    }
      |    .finding-error { background: var(--danger-soft); color: var(--danger); border-left: 3px solid var(--danger); }
      |    .finding-warning { background: var(--warning-soft); color: var(--warning); border-left: 3px solid var(--warning); }
      |    .badge-tree, .badge-own {
      |      padding: 2px 8px; border-radius: 999px; font-size: 12px; font-family: monospace;
      |    }
      |    .badge-tree { background: var(--accent-soft); color: var(--accent); }
      |    .badge-own { background: var(--bg-hover); color: var(--text-muted); }
      |    .field-added, .field-replaced, .field-inherited, .field-deleted {
      |      border-left: 3px solid transparent;
      |    }
      |    .field-added { background: var(--success-soft); color: var(--success); border-left-color: var(--success); }
      |    .field-replaced { background: var(--warning-soft); color: var(--warning); border-left-color: var(--warning); }
      |    .field-inherited { background: var(--bg-hover); color: var(--text-muted); border-left-color: var(--border); }
      |    .field-deleted { background: var(--danger-soft); color: var(--danger); border-left-color: var(--danger); }
      |    .field-change-label { font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; margin-left: 6px; }
      |    .changes-toggle { display: flex; align-items: center; gap: 6px; margin-bottom: 12px; font-size: 13px; color: var(--text-muted); }
      |    .render-preview { display: flex; flex-direction: column; height: 100%; min-height: 0; }
      |    .render-preview-result { flex: 1; min-height: 0; display: flex; flex-direction: column; }
      |    iframe#render-frame {
      |      width: 100%; flex: 1; min-height: 0; border: 1px solid var(--border); border-radius: var(--radius); background: white;
      |    }
      |    pre {
      |      background: var(--bg-elevated); border: 1px solid var(--border); padding: 10px;
      |      border-radius: 6px; overflow-x: auto; font-size: 12px;
      |    }
      |    hr { border: none; border-top: 1px solid var(--border); margin: 12px 0; }
      |    ul { padding-left: 20px; margin: 8px 0; }
      |    li { margin-bottom: 4px; font-size: 13px; }
      |    ::-webkit-scrollbar { width: 10px; height: 10px; }
      |    ::-webkit-scrollbar-track { background: transparent; }
      |    ::-webkit-scrollbar-thumb { background: var(--border); border-radius: 5px; }
      |    ::-webkit-scrollbar-thumb:hover { background: var(--text-muted); }
      |  </style>
      |</head>
      |<body>
      |  <div id="app"></div>
      |  <script src="/main.js"></script>
      |</body>
      |</html>
      |""".stripMargin

  private def serveJs(request: Request[IO]): IO[Response[IO]] =
    val candidates = List(
      // Production (fullLinkJS) output, checked first so a Docker image
      // that only ships the optimized build still resolves.
      Fs2Path("studio/frontend/target/scala-3.3.4/granite-studio-frontend-opt/main.js"),
      Fs2Path("frontend/target/scala-3.3.4/granite-studio-frontend-opt/main.js"),
      Fs2Path("target/scala-3.3.4/granite-studio-frontend-opt/main.js"),
      // Dev (fastLinkJS) output, unchanged.
      Fs2Path("studio/frontend/target/scala-3.3.4/granite-studio-frontend-fastopt/main.js"),
      Fs2Path("frontend/target/scala-3.3.4/granite-studio-frontend-fastopt/main.js"),
      Fs2Path("target/scala-3.3.4/granite-studio-frontend-fastopt/main.js")
    )
    def tryAll(paths: List[Fs2Path]): OptionT[IO, Response[IO]] = paths match
      case Nil => OptionT.none
      case p :: rest => OptionT(StaticFile.fromPath(p, Some(request)).value).orElse(tryAll(rest))
    tryAll(candidates).getOrElseF(NotFound("main.js not built yet -- run: sbt studioFrontend/fastLinkJS"))

  private val staticRoutes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case GET -> Root =>
      Ok(indexHtml).map(_.withContentType(`Content-Type`(MediaType.text.html)))
    case req @ GET -> Root / "main.js" =>
      serveJs(req)
  }

  private val httpApp = Router("/" -> (staticRoutes <+> PkiApi.routes <+> SdsApi.routes <+> LawApi.routes <+> EncryptionApi.routes <+> AuthApi.routes)).orNotFound

  /** Forces every object whose *first* touch does blocking file/classpath
    * I/O (SdsWorkspace's repo seeding -- several `Files.write` calls --
    * PhraseCorpus's classpath resource read, Users' UserStore construction)
    * to happen here, wrapped in `IO.blocking`, before the server accepts any
    * connections. Without this, that I/O runs lazily on whatever thread
    * handles the first matching request -- one of cats-effect's small,
    * fixed-size compute-pool threads, never meant to block -- which is
    * exactly the "CPU is probably starving" warning Ember logs when a
    * blocking call stalls a fiber for >100ms.
    */
  private val warmup: IO[Unit] = IO.blocking {
    SdsWorkspace.repo.branches.all
    PhraseCorpus.corpusVersion
    Users.exists("__warmup__")
    ()
  }

  def run(args: List[String]): IO[ExitCode] =
    val p = sys.env.get("GRANITE_STUDIO_PORT").flatMap(_.toIntOption).flatMap(Port.fromInt).getOrElse(port"8088")
    warmup.flatMap { _ =>
      EmberServerBuilder
        .default[IO]
        .withHost(host"0.0.0.0")
        .withPort(p)
        .withHttpApp(httpApp)
        .build
        .use(_ => IO.never)
        .as(ExitCode.Success)
    }

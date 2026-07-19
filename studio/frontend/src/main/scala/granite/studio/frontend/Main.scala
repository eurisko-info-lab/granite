package granite.studio.frontend

import com.raquo.laminar.api.L.*
import org.scalajs.dom
import granite.studio.frontend.shell.Shell

/** SDS/UI entry point (PROMPT.md SS18): Scala.js today, WebAssembly once
  * Scala.js's Wasm backend is production-ready (see docs/sds-studio.md).
  */
object Main:
  def main(args: Array[String]): Unit =
    documentEvents(_.onDomContentLoaded).foreach { _ =>
      val container = dom.document.getElementById("app")
      render(container, Shell.appElement())
    }(unsafeWindowOwner)

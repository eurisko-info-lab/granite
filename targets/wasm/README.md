# targets/wasm

This is the primary target for **SDS/UI** (PROMPT.md SS18) -- but not yet
literally: Scala.js today compiles to JavaScript, not WebAssembly. Its
experimental Wasm backend isn't production-ready, so `studio/frontend`
compiles to JS via `sbt studioFrontend/fastLinkJS` and runs in the browser
that way today (see `studio/backend/src/main/scala/.../Main.scala`, which
serves the linked `main.js`).

Nothing about `studio/frontend`'s code depends on the JS backend
specifically -- it's plain Scala using Laminar for DOM binding and circe for
the wire protocol. When Scala.js's Wasm-GC backend matures (or Scala Native's
Wasm target stabilizes), retargeting this module should not require
rewriting the panels themselves, only the linker/build configuration.

package granite.studio.backend

import java.nio.file.{Path, Paths}

/** Where GRANITE Studio keeps its durable state on disk (auth/UserStore,
  * SDS's persistent LocalRepo, ...) -- a single resolver so every store
  * agrees on the same base directory. Follows the same env-var-with-fallback
  * convention Main.scala already uses for GRANITE_STUDIO_PORT. The system
  * property takes precedence over the env var so tests can redirect writes
  * (see studioBackend's `Test / javaOptions` in build.sbt) without touching
  * the process environment.
  */
object DataDir:
  def resolve(): Path =
    Paths.get(sys.props.getOrElse("granite.studio.dataDir",
      sys.env.getOrElse("GRANITE_STUDIO_DATA_DIR", "./data")))

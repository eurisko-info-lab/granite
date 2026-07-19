import sbtcrossproject.CrossPlugin.autoImport.{crossProject, CrossType}

ThisBuild / scalaVersion := "3.3.4"
ThisBuild / version      := "0.1.0-SNAPSHOT"
ThisBuild / organization := "granite"

val Http4sVersion  = "0.23.30"
val CirceVersion   = "0.14.10"
val LaminarVersion = "17.2.0"
val ScalaTestVer   = "3.2.19"

// Module list mirrors the actual dependency chain, maven-reactor-style:
// kernel/repo/sharing (the generic spine) < examplesPki (built first, no
// example deps) < examplesLaw (depends on Pki) < examplesSds (depends on
// Law, and transitively on Pki through it) < everything studio/*.
lazy val root = (project in file("."))
  .aggregate(
    kernel, repo, sharing, examplesPki, examplesLaw, examplesSds,
    protocolJVM, protocolJS, studioBackend, studioFrontend
  )
  .settings(
    name := "granite",
    publish / skip := true
  )

// ---------------------------------------------------------------------------
// kernel/ — meta-language, grammar-language, language packs, and everything
// every LanguagePack derives: ΔL, surfaces, canonical forms, judgments,
// evidence, traces, projections, queries, migrations.
// ---------------------------------------------------------------------------
lazy val kernel = (project in file("kernel"))
  .settings(
    name := "granite-kernel",
    libraryDependencies += "org.scalatest" %% "scalatest" % ScalaTestVer % Test
  )

// ---------------------------------------------------------------------------
// repo/ — the local Pijul-like semantic repository: objects, patches,
// branches, merge, rebase, conflicts, local store.
// ---------------------------------------------------------------------------
lazy val repo = (project in file("repo"))
  .dependsOn(kernel)
  .settings(
    name := "granite-repo",
    libraryDependencies += "org.scalatest" %% "scalatest" % ScalaTestVer % Test
  )

// ---------------------------------------------------------------------------
// sharing/ — the publication/sharing ledger spine (blockchain-like, but not
// the runtime database): ledger, signatures, publication, sync, chain-refs.
// ---------------------------------------------------------------------------
lazy val sharing = (project in file("sharing"))
  .dependsOn(repo)
  .settings(
    name := "granite-sharing",
    libraryDependencies += "org.scalatest" %% "scalatest" % ScalaTestVer % Test
  )

// ---------------------------------------------------------------------------
// examples/pki/ — PKI/Core: the FIRST application built on GRANITE, and the
// base of the example-app dependency chain (PKI < Law < SDS). Its own
// object language (Certificate, Registry), free changes (Issue/Revoke), and
// chain-validation judgment are built directly on the generic kernel/repo/
// sharing layers, with no other example's code anywhere beneath it. PKI is
// the trust/identity substrate every other example app builds on, not the
// other way round.
// ---------------------------------------------------------------------------
lazy val examplesPki = (project in file("examples/pki"))
  .dependsOn(kernel, repo, sharing)
  .settings(
    name := "granite-examples-pki",
    libraryDependencies += "org.scalatest" %% "scalatest" % ScalaTestVer % Test
  )

// ---------------------------------------------------------------------------
// examples/law/ — Law/Core: the SECOND application built on GRANITE, built
// directly on examples/pki -- a real dependency, not just a build-graph
// formality: LawTutorial signs its ledger publications with a real,
// chain-validatable PKI certificate (DemoPki), not an anonymous throwaway
// keypair, so a reconstructed historical statute's signature is backed by
// an identity PKI/Core's own ChainValidationJudgment can verify. Object
// language is a Statute -- Section text amended, repealed over time -- and
// the flagship capability it demonstrates is point-in-time reconstruction
// (repo/timetravel): "what did this statute say as of this past date,"
// reconstructed from the same append-only patch log every language pack
// already gets for free. No Studio UI wiring beyond PKI's own scope --
// languages, statutes, tutorial, plus acceptance tests.
// ---------------------------------------------------------------------------
lazy val examplesLaw = (project in file("examples/law"))
  .dependsOn(kernel, repo, sharing, examplesPki)
  .settings(
    name := "granite-examples-law",
    libraryDependencies += "org.scalatest" %% "scalatest" % ScalaTestVer % Test
  )

// ---------------------------------------------------------------------------
// examples/sds/ — SDS/Core: the THIRD application built on GRANITE, and the
// user-facing flagship. Depends on examples/law (not examples/pki directly
// -- PKI's certificate/encryption types reach SDS transitively through Law,
// completing the PKI < Law < SDS chain) for the recipient certificates its
// confidential-composition encryption seals data to. languages, corpora,
// chemicals, products, composition, render, tutorial, plus acceptance
// tests.
// ---------------------------------------------------------------------------
lazy val examplesSds = (project in file("examples/sds"))
  .dependsOn(kernel, repo, sharing, examplesLaw)
  .settings(
    name := "granite-examples-sds",
    libraryDependencies += "org.scalatest" %% "scalatest" % ScalaTestVer % Test
  )

// ---------------------------------------------------------------------------
// studio/protocol — shared JVM+JS DTOs/codecs between the studio backend
// (Scala/JVM) and studio frontend (Scala.js), so both sides of SDS/UI speak
// the same wire types.
// ---------------------------------------------------------------------------
lazy val protocol = crossProject(JSPlatform, JVMPlatform)
  .withoutSuffixFor(JVMPlatform)
  .crossType(CrossType.Full)
  .in(file("studio/protocol"))
  .settings(
    name := "granite-studio-protocol",
    libraryDependencies ++= Seq(
      "io.circe" %%% "circe-core"    % CirceVersion,
      "io.circe" %%% "circe-generic" % CirceVersion,
      "io.circe" %%% "circe-parser"  % CirceVersion
    )
  )
lazy val protocolJVM = protocol.jvm
lazy val protocolJS  = protocol.js

// ---------------------------------------------------------------------------
// studio/backend — GRANITE Studio server: exposes the generic "ask the
// language" API (explorer, inspector, validation, diff, render preview,
// sharing panel) over three language packs, in dependency order -- PKI/Core
// (built first), Law/Core (built second, depends on PKI), and SDS/Core
// (built third, depends on Law, transitively on PKI) -- plus session-
// authenticated routes (auth/) guarding the confidential-composition
// decryption demo.
// ---------------------------------------------------------------------------
lazy val studioBackend = (project in file("studio/backend"))
  .enablePlugins(AssemblyPlugin)
  .dependsOn(examplesPki, examplesLaw, examplesSds, protocolJVM)
  .settings(
    name := "granite-studio-backend",
    libraryDependencies ++= Seq(
      "org.http4s" %% "http4s-ember-server" % Http4sVersion,
      "org.http4s" %% "http4s-dsl"          % Http4sVersion,
      "org.http4s" %% "http4s-circe"        % Http4sVersion,
      "org.scalatest" %% "scalatest" % ScalaTestVer % Test
    ),
    // DataDir.resolve() defaults to ./data -- fork tests and redirect that
    // default under target/ so `sbt studioBackend/test` never writes into
    // the live repo root.
    Test / fork := true,
    Test / javaOptions += s"-Dgranite.studio.dataDir=${(Test / target).value / "test-data"}",
    // Single runnable fat jar for the Docker image.
    assembly / mainClass := Some("granite.studio.backend.Main"),
    assembly / assemblyMergeStrategy := {
      case PathList("META-INF", xs @ _*) => MergeStrategy.discard
      case "module-info.class"           => MergeStrategy.discard
      case x =>
        val oldStrategy = (assembly / assemblyMergeStrategy).value
        oldStrategy(x)
    }
  )

// ---------------------------------------------------------------------------
// studio/frontend — GRANITE Studio client: the projectional UI running in
// the browser. SDS/UI target: Scala.js today, compiled toward WebAssembly
// as Scala.js's Wasm backend matures (see docs/sds-studio.md).
// ---------------------------------------------------------------------------
lazy val studioFrontend = (project in file("studio/frontend"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(protocolJS)
  .settings(
    name := "granite-studio-frontend",
    scalaJSUseMainModuleInitializer := true,
    libraryDependencies ++= Seq(
      "com.raquo" %%% "laminar" % LaminarVersion,
      "org.scala-js" %%% "scalajs-dom" % "2.8.0",
      "io.circe" %%% "circe-parser" % CirceVersion
    )
  )

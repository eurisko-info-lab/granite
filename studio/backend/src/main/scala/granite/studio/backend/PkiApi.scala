package granite.studio.backend

import cats.effect.IO
import org.http4s.HttpRoutes
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*
import cats.syntax.semigroupk.*

import granite.examples.pki.languages.*
import granite.examples.pki.tutorial.PkiTutorial
import granite.studio.protocol.*

/** PKI/Core's Studio API: the workspace/inspect/validate routes are the
  * generic LanguagePackApi (shared with SdsApi); tutorial-run is
  * PKI-specific and stays here. Sibling to SdsApi.
  */
object PkiApi:
  private val generic = LanguagePackApi[Registry](
    apiBase = "pki",
    items = PkiWorkspace.items,
    entryName = (_, _) => "PKI Registry",
    entryKind = "Registry",
    projection = PkiProjection,
    judgments = List(ChainValidationJudgment)
  )

  private val extra: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case GET -> Root / "api" / "pki" / "tutorial" / "run" =>
      val report = PkiTutorial.run()
      Ok(PkiTutorialReportDto(
        registryHash = report.registryHash,
        issuedSerials = report.issuedSerials,
        validationBeforeRevoke = report.validationBeforeRevoke,
        validationAfterRevoke = report.validationAfterRevoke,
        validationAfterTamper = report.validationAfterTamper,
        trustAnchorBranchHead = report.trustAnchorChainRef.branchHead,
        trustAnchorArtifactHash = report.trustAnchorChainRef.artifactHash,
        trustAnchorBlockIndex = report.trustAnchorChainRef.blockIndex,
        ledgerValid = report.ledgerValid
      ))
  }

  val routes: HttpRoutes[IO] = generic.routes <+> extra

package granite.studio.backend

import cats.effect.IO
import org.http4s.HttpRoutes
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*
import cats.syntax.semigroupk.*

import granite.examples.law.languages.*
import granite.examples.law.languages.given
import granite.repo.branches.BranchName
import granite.studio.protocol.*
import java.time.Instant
import scala.util.Try

/** Law/Core's Studio API: the workspace/inspect/validate routes are the
  * generic LanguagePackApi (shared with SdsApi/PkiApi); the time-travel
  * route is Law-specific and stays here -- it's the one endpoint that
  * makes this pack's whole reason to exist ("what did this statute say on
  * this past date") visible over the wire, not just in its own test suite.
  * Sibling to SdsApi/PkiApi.
  */
object LawApi:
  private val generic = LanguagePackApi[Statute](
    apiBase = "law",
    items = LawWorkspace.items,
    entryName = (_, s) => s.name,
    entryKind = "Statute",
    projection = LawProjection,
    judgments = List(CitationJudgment),
    entryCategory = (id, _) => LawWorkspace.categoryFor(id)
  )

  private val extra: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case GET -> Root / "api" / "law" / "asof" / itemId :? LawApi.DateQueryParam(dateStr) =>
      (LawWorkspace.baseFor(itemId), Try(Instant.parse(dateStr)).toOption) match
        case (None, _)          => NotFound(s"no such item: $itemId")
        case (_, None)           => BadRequest(s"invalid ?date= (expected an ISO-8601 instant, e.g. 2020-01-01T00:00:00Z): $dateStr")
        case (Some(base), Some(cutoff)) =>
          LawWorkspace.repo.reconstructAsOf(BranchName(itemId), base, cutoff) match
            case Left(err) => BadRequest(err)
            case Right(reconstructed) =>
              val findings = CitationJudgment.check(reconstructed).map(f => ValidationFindingDto(f.path, f.severity.toString, f.message))
              val sections = reconstructed.sections.values.toList.sortBy(_.number).map(s => StatuteSectionDto(s.number, s.heading, s.text))
              Ok(LawAsOfDto(itemId, reconstructed.name, cutoff.toString, sections, findings))
  }

  val routes: HttpRoutes[IO] = generic.routes <+> extra

  private object DateQueryParam extends org.http4s.dsl.io.QueryParamDecoderMatcher[String]("date")

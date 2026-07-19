package granite.studio.backend

import cats.effect.IO
import org.http4s.HttpRoutes
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*
import granite.kernel.projections.Projection
import granite.kernel.judgments.Judgment
import granite.studio.protocol.*

/** Generic Studio API dispatch (PROMPT.md SS10): the workspace/inspect/
  * validate routes are identical in shape for every language pack -- the
  * "ask the language" doctrine only needs a map of items, a Projection,
  * and a list of Judgments. This is that one dispatcher, parameterized by
  * `apiBase` ("sds", "pki", ...), instantiated once per language pack
  * instead of hand-duplicated (see the old Api.scala/PkiApi.scala, before
  * this existed, which repeated this exact routing logic twice).
  *
  * Render and tutorial-run endpoints stay bespoke per language pack (they
  * aren't part of the generic "ask the language" contract every pack
  * shares) and are appended by each pack's own thin wrapper object.
  */
final class LanguagePackApi[L](
  apiBase: String,
  items: Map[String, L],
  entryName: (String, L) => String,
  entryKind: String,
  projection: Projection[L],
  judgments: List[Judgment[L]],
  entryCategory: (String, L) => Option[String] = (_: String, _: L) => None
):
  private def toFieldDto(f: granite.kernel.projections.FieldView): FieldViewDto =
    FieldViewDto(f.name, f.path, f.value, f.editable)

  private def toOperationDto(o: granite.kernel.projections.OperationView): OperationViewDto =
    OperationViewDto(o.name, o.description)

  private def toObjectViewDto(v: granite.kernel.projections.ObjectView): ObjectViewDto =
    ObjectViewDto(v.kind, v.label, v.children, v.fields.map(toFieldDto), v.operations.map(toOperationDto))

  val routes: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case GET -> Root / "api" / `apiBase` / "workspace" =>
      Ok(items.toList.sortBy(_._1).map { (id, item) => WorkspaceEntry(id, entryName(id, item), entryKind, entryCategory(id, item)) })

    case GET -> Root / "api" / `apiBase` / "inspect" / itemId :? LanguagePackApi.PathQueryParam(path) =>
      items.get(itemId) match
        case None => NotFound(s"no such item: $itemId")
        case Some(item) =>
          projection.view(item, path.getOrElse("/")) match
            case None      => NotFound(s"no such path: ${path.getOrElse("/")}")
            case Some(obj) => Ok(toObjectViewDto(obj))

    case GET -> Root / "api" / `apiBase` / "validate" / itemId =>
      items.get(itemId) match
        case None => NotFound(s"no such item: $itemId")
        case Some(item) =>
          val findings = Judgment.combine(judgments)(item)
          Ok(findings.map(f => ValidationFindingDto(f.path, f.severity.toString, f.message)))
  }

object LanguagePackApi:
  private object PathQueryParam extends org.http4s.dsl.io.OptionalQueryParamDecoderMatcher[String]("path")

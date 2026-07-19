package granite.studio.backend

import cats.effect.IO
import org.http4s.HttpRoutes
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*
import cats.syntax.semigroupk.*

import granite.examples.sds.languages.*
import granite.examples.sds.languages.given
import granite.examples.sds.render.SdsRenderer
import granite.examples.sds.tutorial.SdsTutorial
import granite.studio.protocol.*
import granite.repo.branches.BranchName
import granite.repo.merge.{Merge, MergeResult}
import granite.repo.rebase.Rebase

/** SDS/Core's Studio API: the workspace/inspect/validate routes are the
  * generic LanguagePackApi (shared with PkiApi); render and tutorial-run
  * are SDS-specific and stay here. Sibling to PkiApi.
  *
  * branches/history/diff/merge are also SDS-specific for now (not folded
  * into the generic LanguagePackApi): Merge/Rebase need a pack-specific
  * ChangeAlgebra/PathedChange, and the branch-name-equals-item-id seeding
  * scheme (SdsWorkspace.repo) is bespoke to this pack's demo data. A PKI
  * mirror is a natural follow-up once this shape has proven out, per
  * docs/pki.md's naming-symmetry convention.
  */
object SdsApi:
  private val generic = LanguagePackApi[Substance](
    apiBase = "sds",
    items = SdsWorkspace.items,
    entryName = (_, s) => s.name,
    entryKind = "Substance",
    projection = SdsProjection,
    judgments = List(UnitJudgment, CompositionJudgment)
  )

  // "main" is a real branch (SdsWorkspace.repo.seed) but not an `items` key
  // -- it's the same substance as "acetone-pure", just addressable under
  // the name every other branch was diffed against at seed time. Also used
  // by SdsReportsApi to resolve a filled report instance's item/base.
  def substanceForBranch(branch: String): Option[Substance] =
    if branch == "main" then SdsWorkspace.items.get("acetone-pure") else SdsWorkspace.items.get(branch)

  private val extra: HttpRoutes[IO] = HttpRoutes.of[IO] {
    case GET -> Root / "api" / "sds" / "branches" =>
      Ok(SdsWorkspace.repo.branches.all.sortBy(_.name.value).map(b => BranchDto(b.name.value, b.head.map(_.hash))))

    case GET -> Root / "api" / "sds" / "history" / branch =>
      SdsWorkspace.repo.branches.get(BranchName(branch)) match
        case None => NotFound(s"no such branch: $branch")
        case Some(_) =>
          val patches = SdsWorkspace.repo.history(BranchName(branch))
          Ok(patches.map { p =>
            PatchDto(p.id.hash, p.message, sdsPathedChange.pathsTouched(p.change).toList.sorted, p.createdAt.toString, p.provenance.trust.toString, p.provenance.author)
          })

    case GET -> Root / "api" / "sds" / "diff" :? FromQueryParam(from) +& ToQueryParam(to) =>
      (substanceForBranch(from), substanceForBranch(to)) match
        case (Some(fromDoc), Some(toDoc)) =>
          val diff = sdsChangeAlgebra.diff(fromDoc, toDoc)
          val entries = diff.changes.collect { case SetField(sec, field, value) =>
            DiffEntryDto(
              path = s"/section/$sec/$field",
              before = fromDoc.sections.get(sec).flatMap(_.fields.get(field)).map(_.toString),
              after = Some(value.toString)
            )
          }
          Ok(DiffResultDto(from, to, entries))
        case _ => NotFound("no such branch")

    case GET -> Root / "api" / "sds" / "merge" :? OursQueryParam(ours) +& TheirsQueryParam(theirs) =>
      val branches = List("main", ours, theirs).map(b => BranchName(b) -> SdsWorkspace.repo.branches.get(BranchName(b)))
      if branches.exists(_._2.isEmpty) then
        NotFound(s"no such branch among: main, $ours, $theirs")
      else
        val base = SdsWorkspace.repo.history(BranchName("main"))
        val oursPatches = SdsWorkspace.repo.history(BranchName(ours))
        val theirsPatches = SdsWorkspace.repo.history(BranchName(theirs))
        Merge.apply(base, theirsPatches, oursPatches) match
          case MergeResult.Conflicted(_, conflicts) =>
            val dtoConflicts = conflicts.map(c => DiffConflictDto(c.path, c.oursPatches.map(_.hash), c.theirsPatches.map(_.hash)))
            Ok(MergeResultDto(ours, theirs, conflicted = true, dtoConflicts, effectiveProductNameAfterMerge = None))
          case MergeResult.Merged(patches) =>
            val composed = patches.map(_.change).foldLeft(sdsChangeAlgebra.empty)(sdsChangeAlgebra.compose)
            val effectiveName = Rebase.effective(sdsChangeAlgebra)(SdsWorkspace.items("acetone-pure"), composed).toOption.map(_.name)
            Ok(MergeResultDto(ours, theirs, conflicted = false, Nil, effectiveName))

    // `?base=` is opt-in (SdsRenderer.render's default `base = None` unless
    // given): the plain render stays exactly the item's own real data, with
    // no other substance's fields silently invented into it. Passing
    // `?base=main` renders the merged, change-colored preview instead --
    // the same real ChangeKind classification SdsReportsApi's report-
    // instance view uses, not a second copy of that logic.
    case GET -> Root / "api" / "render" / itemId :? LocaleQueryParam(localeOpt) +& AudienceQueryParam(audienceOpt) +& BaseQueryParam(baseOpt) =>
      (SdsWorkspace.items.get(itemId), baseOpt.map(substanceForBranch)) match
        case (None, _)             => NotFound(s"no such item: $itemId")
        case (_, Some(None))       => NotFound(s"no such base item: ${baseOpt.get}")
        case (Some(doc), baseDocOpt) =>
          val locale = localeOpt.flatMap(s => Locale.values.find(_.toString.toLowerCase == s.toLowerCase)).getOrElse(Locale.En)
          val audience = audienceOpt.map(_.toLowerCase) match
            case Some("internal")  => Audience.Internal
            case Some("regulator") => Audience.Regulator
            case _                 => Audience.Public
          val record = SdsRenderer.render(doc, locale, audience, base = baseDocOpt.flatten)
          Ok(RenderResultDto(record.documentHash, record.phraseCorpusHash, record.templateHash, record.rendererHash, record.html))

    case GET -> Root / "api" / "tutorial" / "run" =>
      val report = SdsTutorial.run()
      Ok(SdsTutorialReportDto(
        baseHash = report.baseHash,
        renderedEnLength = report.renderedEnLength,
        industrialProductName = report.industrialProductName,
        rebasedBoilingPoint = report.rebasedBoilingPoint,
        conflictedPaths = report.conflictedPaths.toList,
        chainBranchHead = report.chainRef.branchHead,
        chainArtifactHash = report.chainRef.artifactHash,
        chainBlockIndex = report.chainRef.blockIndex,
        ledgerValid = report.ledgerValid,
        branchedBlockFound = report.branchedBlockFound,
        judgmentFindings = report.judgmentFindings.map(f => ValidationFindingDto(f.path, f.severity.toString, f.message))
      ))
  }

  val routes: HttpRoutes[IO] = generic.routes <+> extra <+> SdsReportsApi.routes

  private object LocaleQueryParam extends org.http4s.dsl.io.OptionalQueryParamDecoderMatcher[String]("locale")
  private object AudienceQueryParam extends org.http4s.dsl.io.OptionalQueryParamDecoderMatcher[String]("audience")
  private object BaseQueryParam extends org.http4s.dsl.io.OptionalQueryParamDecoderMatcher[String]("base")
  private object FromQueryParam extends org.http4s.dsl.io.QueryParamDecoderMatcher[String]("from")
  private object ToQueryParam extends org.http4s.dsl.io.QueryParamDecoderMatcher[String]("to")
  private object OursQueryParam extends org.http4s.dsl.io.QueryParamDecoderMatcher[String]("ours")
  private object TheirsQueryParam extends org.http4s.dsl.io.QueryParamDecoderMatcher[String]("theirs")

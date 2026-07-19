package granite.studio.backend

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import cats.effect.IO
import cats.effect.unsafe.implicits.global
import org.http4s.*
import org.http4s.dsl.io.*
import org.http4s.circe.CirceEntityCodec.*

import granite.studio.protocol.{BranchDto, PatchDto, DiffResultDto, MergeResultDto, RenderResultDto}

/** Route-level proof that History/Diff/Merge/AI-review's data actually comes
  * from a real, seeded, branch-addressable repo (SdsWorkspace.repo) rather
  * than the old single flat tutorial-report DTO.
  */
class SdsBranchApiSpec extends AnyFunSpec with Matchers:

  private val app = SdsApi.routes.orNotFound

  private def get[A: io.circe.Decoder](path: String): (Status, Option[A]) =
    val resp = app.run(Request[IO](Method.GET, Uri.unsafeFromString(path))).unsafeRunSync()
    val body = if resp.status == Status.Ok then Some(resp.as[A].unsafeRunSync()) else None
    (resp.status, body)

  describe("GET /api/sds/branches") {
    it("lists every seeded branch, including main and every workspace item id") {
      val (status, branches) = get[List[BranchDto]]("/api/sds/branches")
      status shouldBe Status.Ok
      val names = branches.get.map(_.name).toSet
      names should contain("main")
      SdsWorkspace.items.keySet.foreach(id => names should contain(id))
      branches.get.foreach(_.headPatchIds should not be empty)
    }
  }

  describe("GET /api/sds/history/:branch") {
    it("returns the seed patch for a real branch") {
      val (status, patches) = get[List[PatchDto]]("/api/sds/history/acetone-industrial")
      status shouldBe Status.Ok
      patches.get should not be empty
      patches.get.head.author shouldBe "seed"
    }

    it("404s for an unknown branch") {
      get[List[PatchDto]]("/api/sds/history/no-such-branch")._1 shouldBe Status.NotFound
    }
  }

  describe("GET /api/sds/diff") {
    it("finds a real changed field between main and a diverged branch") {
      val (status, diff) = get[DiffResultDto]("/api/sds/diff?from=main&to=acetone-industrial")
      status shouldBe Status.Ok
      diff.get.entries should not be empty
    }

    it("finds no entries diffing a branch against itself") {
      val (status, diff) = get[DiffResultDto]("/api/sds/diff?from=acetone-industrial&to=acetone-industrial")
      status shouldBe Status.Ok
      diff.get.entries shouldBe empty
    }

    it("404s for an unknown branch") {
      get[DiffResultDto]("/api/sds/diff?from=main&to=no-such-branch")._1 shouldBe Status.NotFound
    }
  }

  describe("GET /api/sds/merge") {
    it("reports no conflict when one side has no divergence from main at all") {
      // acetone-pure's seed patch is Acetone.diff(acetoneBase, acetoneBase)
      // -- genuinely empty, so it can never overlap with anything.
      val (status, result) = get[MergeResultDto]("/api/sds/merge?ours=acetone-pure&theirs=ethanol")
      status shouldBe Status.Ok
      result.get.conflicted shouldBe false
      result.get.effectiveProductNameAfterMerge shouldBe defined
    }

    it("reports a real typed conflict when both sides change the same section/field since diverging from main") {
      // ethanol and sodium-hydroxide are unrelated pure substances that both
      // diverge from the same acetone-based `main` on overlapping fields
      // (e.g. physical-property values in the same section) -- a genuine
      // semantic conflict (PROMPT.md SS6, SS21), not a bug in the test.
      val (status, result) = get[MergeResultDto]("/api/sds/merge?ours=ethanol&theirs=sodium-hydroxide")
      status shouldBe Status.Ok
      result.get.conflicted shouldBe true
      result.get.conflicts should not be empty
    }

    it("404s when a referenced branch doesn't exist") {
      get[MergeResultDto]("/api/sds/merge?ours=main&theirs=no-such-branch")._1 shouldBe Status.NotFound
    }
  }

  describe("GET /api/render/:itemId") {
    it("renders only the item's own data by default -- no ?base= given") {
      val (status, r) = get[RenderResultDto]("/api/render/secret-blend-degreaser?locale=en")
      status shouldBe Status.Ok
      r.get.html should include("SECTION 1:")
      r.get.html should not include "SECTION 9:"
      r.get.html should not include "field-added"
    }

    it("renders the merged, change-colored preview when ?base= is given") {
      val (status, r) = get[RenderResultDto]("/api/render/secret-blend-degreaser?locale=en&base=main")
      status shouldBe Status.Ok
      r.get.html should include("SECTION 9:")
      r.get.html should include("""class="field-deleted"""")
    }

    it("404s for an unknown base item") {
      get[RenderResultDto]("/api/render/secret-blend-degreaser?base=no-such-item")._1 shouldBe Status.NotFound
    }
  }

  describe("GET /api/sds/validate/:id (existing generic route, reused by AI review per-branch)") {
    it("still works keyed by a branch id") {
      val resp = app.run(Request[IO](Method.GET, Uri.unsafeFromString("/api/sds/validate/acetone-industrial"))).unsafeRunSync()
      resp.status shouldBe Status.Ok
    }
  }

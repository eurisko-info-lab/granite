package granite.repo.localstore

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.kernel.canonical.Canonicalizer
import granite.kernel.evidence.{Provenance, TrustLevel}
import granite.repo.branches.BranchName
import granite.repo.patches.{Patch, PatchId}
import java.nio.file.Files
import java.time.Instant

// Top-level (not nested in the Spec class): a case class nested inside a
// ScalaTest spec captures a reference to the enclosing (non-serializable)
// spec instance, which breaks Java serialization at test time even though
// it would never happen for a real, top-level domain type like Substance.
final case class Doc(text: String)
object Doc:
  given Canonicalizer[Doc] with
    def canonicalBytes(a: Doc): Array[Byte] = a.text.getBytes("UTF-8")

class LocalRepoPersistenceSpec extends AnyFunSpec with Matchers:
  import Doc.given

  describe("LocalRepo persistence") {
    it("keeps objects, branches, and patches across a fresh instance pointed at the same directory") {
      val dir = Files.createTempDirectory("granite-repo-test")

      val repo1 = new LocalRepo[Doc, String](Some(dir))
      val id = repo1.store(Doc("hello"))
      repo1.branches.create(BranchName("main"))
      val patch = Patch(PatchId("patch-1"), "some-change", Set.empty,
        Provenance(TrustLevel.HumanReviewed, "tester"), Instant.now(), "msg")
      repo1.record(patch)
      repo1.branches.update(repo1.branches.get(BranchName("main")).get.copy(head = List(patch.id)))

      // Simulate a restart: a brand-new LocalRepo instance, same directory,
      // nothing shared in memory with repo1.
      val repo2 = new LocalRepo[Doc, String](Some(dir))
      repo2.snapshot(id) shouldBe Some(Doc("hello"))
      repo2.branches.get(BranchName("main")) shouldBe defined
      repo2.history(BranchName("main")) shouldBe List(patch)
    }

    it("defaults to in-memory (no baseDir) and still works") {
      val repo = new LocalRepo[Doc, String]()
      val id = repo.store(Doc("in-memory-only"))
      repo.snapshot(id) shouldBe Some(Doc("in-memory-only"))
    }

    it("is genuinely content-addressed on disk: storing the same value twice writes one file") {
      val dir = Files.createTempDirectory("granite-repo-test-dedup")
      val repo = new LocalRepo[Doc, String](Some(dir))
      val id1 = repo.store(Doc("same"))
      val id2 = repo.store(Doc("same"))
      id1 shouldBe id2
      Files.list(dir.resolve("objects")).count() shouldBe 1L
    }
  }

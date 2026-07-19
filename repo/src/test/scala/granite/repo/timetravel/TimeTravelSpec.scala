package granite.repo.timetravel

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.kernel.changes.ChangeAlgebra
import granite.kernel.canonical.Canonicalizer
import granite.kernel.evidence.{Provenance, TrustLevel}
import granite.repo.localstore.LocalRepo
import granite.repo.branches.BranchName
import granite.repo.patches.{Patch, PatchId}
import java.time.Instant

// Top-level, not nested in the spec class -- same reasoning as
// LocalRepoPersistenceSpec's `Doc`: a case class nested inside a ScalaTest
// spec captures a non-serializable enclosing reference.
final case class Counter(value: Int)
final case class Increment(amount: Int)

object Counter:
  given Canonicalizer[Counter] with
    def canonicalBytes(a: Counter): Array[Byte] = a.value.toString.getBytes("UTF-8")

  given ChangeAlgebra[Counter, Increment] with
    def empty: Increment = Increment(0)
    def apply(l: Counter, d: Increment): Either[String, Counter] = Right(Counter(l.value + d.amount))
    def compose(a: Increment, b: Increment): Increment = Increment(a.amount + b.amount)
    def diff(before: Counter, after: Counter): Increment = Increment(after.value - before.value)
    def isIndependent(a: Increment, b: Increment): Boolean = true

/** `TimeTravel`/`LocalRepo.reconstructAsOf` proven generically, over a toy
  * object language with nothing SDS/PKI/law-specific about it -- kernel/repo
  * must stay language-agnostic (PROMPT.md SS6); the real, meaningful
  * demonstration of *why* this matters lives in `examples/law`'s own
  * acceptance spec (point-in-time statutory reconstruction).
  */
class TimeTravelSpec extends AnyFunSpec with Matchers:
  import Counter.given

  private def mkPatch(amount: Int, at: Instant): Patch[Increment] =
    Patch(PatchId(s"patch-$amount-$at"), Increment(amount), Set.empty,
      Provenance(TrustLevel.HumanReviewed, "tester"), at, s"+$amount")

  private val t1 = Instant.parse("2020-01-01T00:00:00Z")
  private val t2 = Instant.parse("2020-06-01T00:00:00Z")
  private val t3 = Instant.parse("2021-01-01T00:00:00Z")

  private val patches = List(mkPatch(1, t1), mkPatch(10, t2), mkPatch(100, t3))

  describe("TimeTravel.historyAsOf") {
    it("keeps only patches at or before the cutoff, without reordering") {
      TimeTravel.historyAsOf(patches, Instant.parse("2020-06-01T00:00:00Z")) shouldBe patches.take(2)
    }

    it("returns everything for a cutoff after the last patch") {
      TimeTravel.historyAsOf(patches, Instant.parse("2022-01-01T00:00:00Z")) shouldBe patches
    }

    it("returns nothing for a cutoff before the first patch") {
      TimeTravel.historyAsOf(patches, Instant.parse("2019-01-01T00:00:00Z")) shouldBe empty
    }
  }

  describe("TimeTravel.asOf") {
    it("reconstructs the value as it stood at each point in time, not just the current value") {
      TimeTravel.asOf(summon[ChangeAlgebra[Counter, Increment]])(Counter(0), patches, t1) shouldBe Right(Counter(1))
      TimeTravel.asOf(summon[ChangeAlgebra[Counter, Increment]])(Counter(0), patches, t2) shouldBe Right(Counter(11))
      TimeTravel.asOf(summon[ChangeAlgebra[Counter, Increment]])(Counter(0), patches, t3) shouldBe Right(Counter(111))
    }

    it("a cutoff strictly between two patches only picks up the earlier one") {
      val between = Instant.parse("2020-03-01T00:00:00Z")
      TimeTravel.asOf(summon[ChangeAlgebra[Counter, Increment]])(Counter(0), patches, between) shouldBe Right(Counter(1))
    }
  }

  describe("LocalRepo.reconstructAsOf") {
    it("reconstructs a branch's state as of an arbitrary past instant, not just its current head") {
      val repo = new LocalRepo[Counter, Increment]()
      repo.branches.create(BranchName("main"))
      patches.foreach(repo.record)
      repo.branches.update(repo.branches.get(BranchName("main")).get.copy(head = patches.map(_.id)))

      repo.reconstructAsOf(BranchName("main"), Counter(0), t1) shouldBe Right(Counter(1))
      repo.reconstructAsOf(BranchName("main"), Counter(0), t2) shouldBe Right(Counter(11))
      repo.reconstructAsOf(BranchName("main"), Counter(0), t3) shouldBe Right(Counter(111))
      // and the current/full history is untouched by any of this
      repo.history(BranchName("main")) shouldBe patches
    }

    it("historyAsOf on the repo matches the free function") {
      val repo = new LocalRepo[Counter, Increment]()
      repo.branches.create(BranchName("main"))
      patches.foreach(repo.record)
      repo.branches.update(repo.branches.get(BranchName("main")).get.copy(head = patches.map(_.id)))

      repo.historyAsOf(BranchName("main"), t2) shouldBe patches.take(2)
    }
  }

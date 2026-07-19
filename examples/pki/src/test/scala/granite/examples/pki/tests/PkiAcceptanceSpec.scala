package granite.examples.pki.tests

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import granite.kernel.changes.ChangeLaws
import granite.kernel.judgments.Severity
import granite.kernel.canonical.Hasher

import granite.repo.patches.{Patch, PatchId}
import granite.repo.merge.{Merge, MergeResult}
import granite.kernel.evidence.{Provenance, TrustLevel}

import granite.sharing.ledger.Ledger
import granite.sharing.publication.Publication

import granite.examples.pki.languages.*
import granite.examples.pki.languages.given
import granite.examples.pki.authorities.DemoPki
import granite.examples.pki.tutorial.PkiTutorial

import java.time.Instant
import java.time.temporal.ChronoUnit

/** Acceptance scenarios for the PKI language pack, mirroring the SDS
  * acceptance suite's structure (PROMPT.md SS20) but over Registry/DPKI --
  * proof that kernel/repo/sharing are language-agnostic.
  */
class PkiAcceptanceSpec extends AnyFunSpec with Matchers:

  private def hierarchy(now: Instant = Instant.now()) = DemoPki.demoHierarchy(now)

  describe("Issue certificate") {
    it("adds the certificate to the registry") {
      val root = hierarchy().root
      val registry = PkiInterpreter.applyOne(Registry(), IssueCertificate(root.certificate)).toOption.get
      registry.certificates should contain key root.certificate.serialNumber
    }

    it("rejects a duplicate serial number") {
      val root = hierarchy().root
      val registry = PkiInterpreter.applyOne(Registry(), IssueCertificate(root.certificate)).toOption.get
      PkiInterpreter.applyOne(registry, IssueCertificate(root.certificate)) shouldBe a[Left[?, ?]]
    }
  }

  describe("Chain validation") {
    it("passes for a properly issued root -> intermediate -> leaf hierarchy") {
      val now = Instant.now()
      val h = hierarchy(now); val root = h.root; val intermediate = h.intermediate; val server = h.server
      val registry = List(root, intermediate, server).map(_.certificate)
        .foldLeft(Registry())((r, c) => PkiInterpreter.applyOne(r, IssueCertificate(c)).toOption.get)

      ChainValidationJudgment.validateChain(registry, server.certificate.serialNumber, now) shouldBe empty
    }

    it("fails when an intermediate's signature is tampered with") {
      val now = Instant.now()
      val h = hierarchy(now); val root = h.root; val intermediate = h.intermediate; val server = h.server
      val tampered = intermediate.certificate.copy(signature = server.certificate.signature) // wrong signature
      val registry = List(root.certificate, tampered, server.certificate)
        .foldLeft(Registry())((r, c) => PkiInterpreter.applyOne(r, IssueCertificate(c)).toOption.get)

      val findings = ChainValidationJudgment.validateChain(registry, server.certificate.serialNumber, now)
      findings.map(_.message) should contain(s"${intermediate.certificate.serialNumber} signature does not verify against issuer ${root.certificate.serialNumber}")
    }

    it("fails for an expired certificate") {
      val now = Instant.now()
      val h = hierarchy(now); val root = h.root; val intermediate = h.intermediate; val server = h.server
      val expiredServer = server.certificate.copy(notAfter = now.minus(1, ChronoUnit.DAYS))
      // re-sign so only expiry (not signature) is the failure being tested
      val resigned = expiredServer.copy(signature =
        granite.sharing.signatures.Signatures.sign(intermediate.privateKey, Certificate.tbsBytes(expiredServer)).base64)
      val registry = List(root.certificate, intermediate.certificate, resigned)
        .foldLeft(Registry())((r, c) => PkiInterpreter.applyOne(r, IssueCertificate(c)).toOption.get)

      val findings = ChainValidationJudgment.validateChain(registry, resigned.serialNumber, now)
      findings.map(_.message) should contain(s"${resigned.serialNumber} has expired (notAfter=${resigned.notAfter})")
    }

    it("fails for a revoked certificate") {
      val now = Instant.now()
      val h = hierarchy(now); val root = h.root; val intermediate = h.intermediate; val server = h.server
      val registry = List(root, intermediate, server).map(_.certificate)
        .foldLeft(Registry())((r, c) => PkiInterpreter.applyOne(r, IssueCertificate(c)).toOption.get)
      val revoked = PkiInterpreter.applyOne(registry, RevokeCertificate(server.certificate.serialNumber, "key compromise", now)).toOption.get

      val findings = ChainValidationJudgment.validateChain(revoked, server.certificate.serialNumber, now)
      findings.map(_.message) should contain(s"${server.certificate.serialNumber} is revoked")
    }
  }

  describe("Free changes and laws") {
    it("satisfies identity, associativity, and commute-if-independent") {
      val h = hierarchy(); val root = h.root; val intermediate = h.intermediate
      val registry = Registry()
      val a = PkiChangeSet.one(IssueCertificate(root.certificate))
      val b = PkiChangeSet.one(IssueCertificate(intermediate.certificate))

      ChangeLaws.identity(pkiChangeAlgebra, registry) shouldBe true
      ChangeLaws.associativeApply(pkiChangeAlgebra, registry, a, b) shouldBe true
      ChangeLaws.commuteIfIndependent(pkiChangeAlgebra, registry, a, b) shouldBe true
    }
  }

  describe("Repository merge") {
    it("commutes two independent certificate issuances") {
      val h = hierarchy(); val root = h.root; val intermediate = h.intermediate
      val a = mkPatch(PkiChangeSet.one(IssueCertificate(root.certificate)))
      val b = mkPatch(PkiChangeSet.one(IssueCertificate(intermediate.certificate)))
      Merge(Nil, List(a), List(b)) match
        case MergeResult.Merged(_) => succeed
        case MergeResult.Conflicted(_, cs) => fail(s"expected a clean merge, got conflicts: $cs")
    }

    it("flags a conflict when two branches issue different certificates under the same serial") {
      val root = hierarchy().root
      val impostor = root.certificate.copy(subject = Subject("Impostor CA", "Evil Corp"))
      val a = mkPatch(PkiChangeSet.one(IssueCertificate(root.certificate)))
      val b = mkPatch(PkiChangeSet.one(IssueCertificate(impostor)))
      Merge(Nil, List(a), List(b)) match
        case MergeResult.Conflicted(_, conflicts) => conflicts.map(_.path) should contain(s"/certificate/${root.certificate.serialNumber}")
        case MergeResult.Merged(_) => fail("expected a conflict")
    }
  }

  describe("Chain sharing") {
    it("publishes a trust anchor announcement to the sharing ledger") {
      val root = hierarchy().root
      val ledger = new Ledger
      val ref = Publication.publish(
        ledger,
        artifactHash = Hasher.sha256(root.certificate.publicKeyBase64.getBytes("UTF-8")),
        languagePackHash = Hasher.sha256("pki-v1".getBytes("UTF-8")),
        changeHash = Hasher.sha256(root.certificate.serialNumber.getBytes("UTF-8")),
        branchHead = "trust-anchor:root-01",
        privateKey = root.privateKey,
        policyCertificate = "self-signed-root-announcement"
      )
      ledger.isValid shouldBe true
      Publication.branchFrom(ledger, ref) shouldBe defined
    }
  }

  describe("PKI tutorial") {
    it("runs end-to-end: issue, validate, revoke, tamper, and publish") {
      val report = PkiTutorial.run()
      report.issuedSerials should have size 5
      report.validationBeforeRevoke shouldBe empty
      report.validationAfterRevoke should not be empty
      report.validationAfterTamper should not be empty
      report.ledgerValid shouldBe true
    }
  }

  private def mkPatch(change: PkiChangeSet): Patch[PkiChangeSet] =
    Patch(PatchId(Hasher.sha256(change.toString.getBytes("UTF-8"))), change, Set.empty,
      Provenance(TrustLevel.HumanReviewed, "tester"), Instant.now(), "test patch")

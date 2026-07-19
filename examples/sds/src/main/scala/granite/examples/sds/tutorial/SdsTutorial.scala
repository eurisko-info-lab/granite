package granite.examples.sds.tutorial

import granite.examples.sds.chemicals.Acetone
import granite.examples.sds.products.AcetoneIndustrial
import granite.examples.sds.languages.*
import granite.examples.sds.languages.given
import granite.examples.sds.render.SdsRenderer
import granite.kernel.judgments.{Judgment, JudgmentResult}
import granite.kernel.canonical.Hasher
import granite.repo.rebase.Rebase
import granite.sharing.ledger.Ledger
import granite.sharing.publication.Publication
import granite.sharing.chainrefs.ChainRef
import granite.sharing.signatures.Signatures

final case class SdsTutorialReport(
  baseHash: String,
  renderedEnLength: Int,
  industrialProductName: String,
  rebasedBoilingPoint: String,
  conflictedPaths: Set[String],
  chainRef: ChainRef,
  ledgerValid: Boolean,
  branchedBlockFound: Boolean,
  judgmentFindings: List[JudgmentResult]
)

/** Drives the Acetone tutorial end-to-end (PROMPT.md SS12), step by step,
  * against the real kernel/repo/sharing machinery -- not a UI mockup.
  * Sibling to PkiTutorial, which drives the PKI/Core story the same way.
  */
object SdsTutorial:
  def run(): SdsTutorialReport =
    // 1-4: base substance with identity/hazards/measurements already in Acetone.pure
    val base17 = Acetone.pure.copy(revision = 17)

    // 5-6: render EN (FR text is already attached to productName/section 1)
    val renderedEn = SdsRenderer.renderHtml(base17, Locale.En)

    // 7-8: industrial shadow overrides product name + adds a revision note
    val shadow = AcetoneIndustrial.shadow
    val effectiveIndustrial = shadow.effective(base17).getOrElse(sys.error("shadow apply failed"))

    // 9-10: change the base at a path the shadow does NOT override, then rebase
    val base18 = SdsInterpreter.applyOne(
      base17, SetField(9, "boilingPoint", QuantityField(Temperature(56.2, TemperatureUnit.Celsius)))
    ).toOption.get.copy(revision = 18)
    val rebaseOutcome = Rebase.rebase(sdsChangeAlgebra)(base17, base18, shadow.overlay)
    val effectiveAfterRebase = SdsInterpreter.apply(base18, rebaseOutcome.rebased).toOption.get

    // 11: change the base at a path the shadow DOES override -> semantic conflict
    val conflictingBaseChange = SdsChangeSet.one(SetField(1, "productName", TextField(Map(Locale.En -> "Acetone (renamed)"))))
    val base19 = SdsInterpreter.apply(base18, conflictingBaseChange).toOption.get.copy(revision = 19)
    val conflictOutcome = Rebase.rebase(sdsChangeAlgebra)(base18, base19, shadow.overlay)

    // 12-13: publish the certified revision and share the reference through the chain
    val ledger = new Ledger
    val keyPair = Signatures.generateKeyPair()
    val artifactHash = Hasher.hashOf(effectiveAfterRebase)
    val ref = Publication.publish(
      ledger,
      artifactHash = artifactHash,
      languagePackHash = Hasher.sha256("sds-language-pack-v1".getBytes("UTF-8")),
      changeHash = Hasher.sha256("acetone-industrial-overlay".getBytes("UTF-8")),
      branchHead = "acetone-industrial",
      privateKey = keyPair.getPrivate,
      policyCertificate = "eu-clp-reviewed"
    )

    // 14-15: branch a local repo from the published chain reference
    val branched = Publication.branchFrom(ledger, ref)

    SdsTutorialReport(
      baseHash = Hasher.hashOf(base17),
      renderedEnLength = renderedEn.length,
      industrialProductName = fieldOf(effectiveIndustrial, 1, "productName"),
      rebasedBoilingPoint = fieldOf(effectiveAfterRebase, 9, "boilingPoint"),
      conflictedPaths = conflictOutcome.conflictedPaths,
      chainRef = ref,
      ledgerValid = ledger.isValid,
      branchedBlockFound = branched.isDefined,
      judgmentFindings = Judgment.combine(List(UnitJudgment))(base17)
    )

  private def fieldOf(doc: Substance, section: Int, field: String): String =
    doc.sections.get(section).flatMap(_.fields.get(field)).map(_.toString).getOrElse("<missing>")

package granite.studio.protocol

import io.circe.{Codec, Encoder, Decoder}
import io.circe.generic.semiauto.*

/** Wire DTOs shared between studio/backend (JVM) and studio/frontend (JS),
  * so both sides of SDS/UI agree on shape without duplicating case classes.
  * These mirror kernel.projections.ObjectView / kernel.judgments.JudgmentResult
  * / examples.sds.render.RenderRecord, translated at the backend boundary.
  */

/** `category` is an optional, pack-defined grouping shown above individual
  * entries in the Explorer (e.g. Law/Core's "Codes"/"Regulations"/"Acts") --
  * `None` for packs that don't need one (SDS, PKI), which keeps their
  * current flat listing exactly as it was.
  */
final case class WorkspaceEntry(id: String, name: String, kind: String, category: Option[String] = None)
object WorkspaceEntry:
  given Codec[WorkspaceEntry] = deriveCodec

final case class FieldViewDto(name: String, path: String, value: String, editable: Boolean)
object FieldViewDto:
  given Codec[FieldViewDto] = deriveCodec

final case class OperationViewDto(name: String, description: String)
object OperationViewDto:
  given Codec[OperationViewDto] = deriveCodec

final case class ObjectViewDto(
  kind: String,
  label: String,
  children: List[String],
  fields: List[FieldViewDto],
  operations: List[OperationViewDto]
)
object ObjectViewDto:
  given Codec[ObjectViewDto] = deriveCodec

final case class ValidationFindingDto(path: String, severity: String, message: String)
object ValidationFindingDto:
  given Codec[ValidationFindingDto] = deriveCodec

final case class RenderResultDto(
  documentHash: String,
  phraseCorpusHash: String,
  templateHash: String,
  rendererHash: String,
  html: String
)
object RenderResultDto:
  given Codec[RenderResultDto] = deriveCodec

final case class BlockDto(
  index: Long,
  hash: String,
  prevHash: String,
  branchHead: String,
  artifactHash: String,
  signature: String,
  policyCertificate: String
)
object BlockDto:
  given Codec[BlockDto] = deriveCodec

final case class LedgerStatusDto(valid: Boolean, chainLength: Int, blocks: List[BlockDto])
object LedgerStatusDto:
  given Codec[LedgerStatusDto] = deriveCodec

final case class SdsTutorialReportDto(
  baseHash: String,
  renderedEnLength: Int,
  industrialProductName: String,
  rebasedBoilingPoint: String,
  conflictedPaths: List[String],
  chainBranchHead: String,
  chainArtifactHash: String,
  chainBlockIndex: Long,
  ledgerValid: Boolean,
  branchedBlockFound: Boolean,
  judgmentFindings: List[ValidationFindingDto]
)
object SdsTutorialReportDto:
  given Codec[SdsTutorialReportDto] = deriveCodec

final case class PkiTutorialReportDto(
  registryHash: String,
  issuedSerials: List[String],
  validationBeforeRevoke: List[String],
  validationAfterRevoke: List[String],
  validationAfterTamper: List[String],
  trustAnchorBranchHead: String,
  trustAnchorArtifactHash: String,
  trustAnchorBlockIndex: Long,
  ledgerValid: Boolean
)
object PkiTutorialReportDto:
  given Codec[PkiTutorialReportDto] = deriveCodec

/** Real, branch-addressable history/diff/merge wire types (PROMPT.md SS10)
  * for the SDS History/Diff/Merge/AI-review panels -- replacing their prior
  * dependence on the single flat SdsTutorialReportDto.
  */
final case class BranchDto(name: String, headPatchIds: List[String])
object BranchDto:
  given Codec[BranchDto] = deriveCodec

final case class PatchDto(id: String, message: String, changedPaths: List[String], createdAt: String, trustLevel: String, author: String)
object PatchDto:
  given Codec[PatchDto] = deriveCodec

final case class DiffEntryDto(path: String, before: Option[String], after: Option[String])
object DiffEntryDto:
  given Codec[DiffEntryDto] = deriveCodec

final case class DiffResultDto(fromBranch: String, toBranch: String, entries: List[DiffEntryDto])
object DiffResultDto:
  given Codec[DiffResultDto] = deriveCodec

final case class DiffConflictDto(path: String, oursPatchIds: List[String], theirsPatchIds: List[String])
object DiffConflictDto:
  given Codec[DiffConflictDto] = deriveCodec

final case class MergeResultDto(
  oursBranch: String,
  theirsBranch: String,
  conflicted: Boolean,
  conflicts: List[DiffConflictDto],
  effectiveProductNameAfterMerge: Option[String]
)
object MergeResultDto:
  given Codec[MergeResultDto] = deriveCodec

/** One ingredient's disclosure state: either fully open (name+percent
  * known to everyone) or sealed (only a range band known; `recoveredName`
  * / `recoveredExactPercent` are only present when the server has just
  * decrypted it with an authorized recipient's key -- see EncryptionApi.
  * No key material is ever part of this DTO or transmitted to the client.
  */
final case class IngredientDisclosureDto(
  sealedForRecipients: Boolean,
  rangeLow: Option[Double],
  rangeHigh: Option[Double],
  recoveredName: Option[String],
  recoveredExactPercent: Option[Double]
)
object IngredientDisclosureDto:
  given Codec[IngredientDisclosureDto] = deriveCodec

final case class SealedCompositionDto(entries: List[IngredientDisclosureDto])
object SealedCompositionDto:
  given Codec[SealedCompositionDto] = deriveCodec

/** Auth wire types (studio/backend/auth): login is username+password, the
  * server responds with the authenticated user's role over a session
  * cookie the client never inspects or forwards manually -- the browser
  * handles that. See docs/pki.md's authentication section.
  */
final case class LoginRequestDto(username: String, password: String)
object LoginRequestDto:
  given Codec[LoginRequestDto] = deriveCodec

final case class SessionInfoDto(username: String, role: String)
object SessionInfoDto:
  given Codec[SessionInfoDto] = deriveCodec

/** `/api/auth/login` response. `status` is `"ok"` (session cookie set,
  * `username`/`role` populated) or `"mfa_required"` (no cookie yet;
  * `pendingToken` must be redeemed via `/api/auth/mfa/verify`).
  */
final case class LoginResponseDto(
  status: String,
  username: Option[String] = None,
  role: Option[String] = None,
  pendingToken: Option[String] = None
)
object LoginResponseDto:
  given Codec[LoginResponseDto] = deriveCodec

final case class MfaEnrollResponseDto(secretBase32: String, otpauthUri: String)
object MfaEnrollResponseDto:
  given Codec[MfaEnrollResponseDto] = deriveCodec

final case class MfaConfirmRequestDto(code: String)
object MfaConfirmRequestDto:
  given Codec[MfaConfirmRequestDto] = deriveCodec

final case class MfaVerifyRequestDto(pendingToken: String, code: String)
object MfaVerifyRequestDto:
  given Codec[MfaVerifyRequestDto] = deriveCodec

final case class PasswordResetRequestDto(username: String)
object PasswordResetRequestDto:
  given Codec[PasswordResetRequestDto] = deriveCodec

final case class PasswordResetRequestedDto(token: String, expiresInSeconds: Long)
object PasswordResetRequestedDto:
  given Codec[PasswordResetRequestedDto] = deriveCodec

final case class PasswordResetConfirmDto(username: String, token: String, newPassword: String)
object PasswordResetConfirmDto:
  given Codec[PasswordResetConfirmDto] = deriveCodec

/** A report definition's *shape* (granite.kernel.reports.ReportDefinition),
  * not any one chemical's filled-in data: `sourceKind` is `"tree"` (with
  * `sourcePath` set, e.g. "/section/1/productName") or `"own"` (with
  * `reportOwnValue` set) -- mirrors `ReportFieldSource.FromTree`/`ReportOwn`.
  */
final case class ReportFieldDto(name: String, label: String, sourceKind: String, sourcePath: Option[String], reportOwnValue: Option[String])
object ReportFieldDto:
  given Codec[ReportFieldDto] = deriveCodec

final case class ReportSectionDto(number: Int, title: String, fields: List[ReportFieldDto])
object ReportSectionDto:
  given Codec[ReportSectionDto] = deriveCodec

final case class ReportDefinitionShapeDto(id: String, name: String, version: String, sections: List[ReportSectionDto])
object ReportDefinitionShapeDto:
  given Codec[ReportDefinitionShapeDto] = deriveCodec

/** A report *filled* for one specific item (e.g. "Acetone Cleaning Solvent
  * PRO"), instead of just its abstract shape: `value` is the item's own
  * value if it has one, falling back to `baseItemId`'s value otherwise --
  * so every section is always fully populated, not just the fields the
  * item happens to override. `changeKind` classifies the field against the
  * base: `"added"` (item has a value the base doesn't), `"replaced"` (both
  * have one, but different), `"inherited"` (base has one, the item's own
  * tree doesn't, but the item's tree *does* carry the containing section --
  * a present-but-partial section falling back for this one field) or
  * `"deleted"` (base has one but the item's tree doesn't carry the
  * containing section at all -- the whole topic is absent from this
  * item's own data), or `"unchanged"`, letting the UI color each kind
  * distinctly.
  */
final case class ReportFieldValueDto(name: String, label: String, sourceKind: String, sourcePath: Option[String], value: Option[String], changeKind: String)
object ReportFieldValueDto:
  given Codec[ReportFieldValueDto] = deriveCodec

final case class ReportSectionValueDto(number: Int, title: String, fields: List[ReportFieldValueDto])
object ReportSectionValueDto:
  given Codec[ReportSectionValueDto] = deriveCodec

final case class ReportInstanceDto(id: String, name: String, version: String, itemId: String, baseItemId: String, sections: List[ReportSectionValueDto])
object ReportInstanceDto:
  given Codec[ReportInstanceDto] = deriveCodec

/** Law/Core's flagship capability, over the wire: a statute reconstructed
  * as it stood on `asOfDate` (an ISO instant), via `repo.reconstructAsOf`
  * -- real point-in-time legal reconstruction, not a diff-only view.
  * `findings` are that reconstructed state's own validation results (e.g.
  * `CitationJudgment`), so a dangling cross-reference that only exists
  * *after* a later repeal shows up exactly when it would in reality.
  */
final case class StatuteSectionDto(number: String, heading: String, text: String)
object StatuteSectionDto:
  given Codec[StatuteSectionDto] = deriveCodec

final case class LawAsOfDto(itemId: String, name: String, asOfDate: String, sections: List[StatuteSectionDto], findings: List[ValidationFindingDto])
object LawAsOfDto:
  given Codec[LawAsOfDto] = deriveCodec

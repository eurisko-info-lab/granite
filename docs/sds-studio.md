# SDS Studio (this implementation)

GRANITE Studio (PROMPT.md SS10) is realized here as `studio/backend` (the
generic "ask the language" API over the SDS/Core language pack) plus
`studio/frontend` (the SDS/UI panels).

## Primary target mapping

Per PROMPT.md SS18:

```
SDS/Core -> Scala   (studio/backend, examples/sds, repo, sharing, kernel)
SDS/UI   -> WebAssembly, realized today as Scala.js (studio/frontend)
```

Scala.js does not yet have a production-ready WebAssembly backend, so
`studio/frontend` compiles to JS via `sbt studioFrontend/fastLinkJS` and runs
in the browser that way. See `targets/wasm/README.md`.

## Panels implemented

| PROMPT.md SS10 panel | Module | Notes |
|---|---|---|
| workspace browser / artifact explorer | `explorer/Explorer.scala` | lists chemicals + shadow/mixture products from `GET /api/sds/workspace` (generic `LanguagePackApi`, shared with PKI's `/api/pki/workspace`) |
| tree projection | `treeview/TreeView.scala` | children of the current `ObjectView` |
| form inspector | `formview/FormView.scala` | fields + valid operations of the current `ObjectView` |
| validation panel | `validationpanel/ValidationPanel.scala` | runs `UnitJudgment` + `CompositionJudgment` via `GET /api/sds/validate/:id` |
| render preview | `renderpreview/RenderPreview.scala` | EN/FR HTML render + hash record via `GET /api/render/:id` (SDS-specific, stays outside `LanguagePackApi`); also an Audience toggle (Public/Regulator/Internal) demonstrating confidential-composition redaction -- see below |
| confidentiality (real encryption + login) | `encryptionpanel/EncryptionPanel.scala` | a real login form + `POST /api/encryption/decrypt`, gated by session auth -- see below |
| history browser | `historypanel/HistoryPanel.scala` | real per-branch patch history via `GET /api/sds/history/:branch`, branch chosen from a `BranchPicker` |
| semantic diff viewer | `diffview/DiffView.scala` | real per-path diff between any two branches via `GET /api/sds/diff?from=&to=` (`sdsChangeAlgebra.diff`) |
| semantic merge viewer | `mergeview/MergeView.scala` | real 3-way merge against the shared `main` ancestor via `GET /api/sds/merge?ours=&theirs=` (`repo/merge.Merge`), showing typed conflicts or the post-merge effective value |
| AI proposal review | `aireview/AiReview.scala` | reuses the existing generic `GET /api/sds/validate/:id` route per selected branch -- no new backend endpoint needed |
| chain/share panel | `sharingpanel/SharingPanel.scala` | runs `GET /api/tutorial/run`, owns its own report `Var` -- unchanged, independent of the four panels above |

**Resolved:** the four panels above used to all read one shared
`SdsTutorialReportDto` populated by Sharing's "run tutorial" button. They
now each query `SdsWorkspace.repo` -- a real, persistent
`LocalRepo[Substance, SdsChangeSet]` seeded so every workspace item (plus
`"main"`) is a genuine addressable branch -- via dedicated `SdsApi` routes
backed by the existing generic `repo/branches`, `repo/localstore`,
`repo/merge`, `repo/rebase` machinery. Sharing's tutorial-run flow is
untouched and still demonstrates the full 15-step scenario end-to-end; it's
no longer a dependency for the other four panels. **Still open:** PKI has no
equivalent branches/history/diff/merge endpoints yet (deliberately deferred
-- `Merge`/`Rebase` need pack-specific `ChangeAlgebra`/`PathedChange`
givens, and the branch-seeding scheme is bespoke to SDS's demo data), and
`LocalRepo.history` only resolves a branch's direct head patch, not a full
transitive ancestor walk.

## Confidential composition (`secret-blend-degreaser`)

The workspace includes `Acetone Cleaning Solvent PRO`
(`examples/sds/products/SecretBlendDegreaser.scala`), a mixture composed via
`MixtureCompositor.compose` from Acetone (92%, disclosed), Ethanol (5%,
disclosed), and a proprietary corrosion inhibitor (3%, confidential,
identity undisclosed). Its H315 hazard statement still contributes to the
mixture's classification even though the ingredient itself is secret. Open
it in Render preview and flip the Audience toggle:

- **Public**: section 3 shows `Proprietary ingredient: 1.0 - 3.0 %` (a GHS
  concentration range band) instead of the real name/percentage.
- **Regulator** / **Internal**: section 3 shows the real ingredient name and
  exact percentage, since regulators (and internal authoring tooling) are
  legally/operationally entitled to the true composition.

The document hash is identical across all three audiences -- redaction is
strictly a rendering-surface concern; the canonical `Substance` (and
`/api/inspect`, which is an internal-authoring-audience endpoint by
construction) always carries the true recipe. See `CompositionSpec.scala`
for the acceptance tests, and `examples/sds/languages/Composition.scala` /
`CompositionJudgment.scala` for the model and the "shares must sum to ~100%"
validator.

That `Audience` toggle is a UI preview only -- it doesn't gate anything.
The **Confidentiality** tab is the real mechanism: the corrosion inhibitor
is sealed server-side with real X25519 envelope encryption for the PKI
regulator's actual encryption certificate
(`studio/backend/EncryptionWorkspace.scala`), and decryption requires
actually logging in as that user (demo credentials: `regulator` /
`correct-horse-battery-staple`, shown in the panel; also try `guest` /
`guest` to see it stay sealed). No password or key ever appears in a
network response; the browser's session cookie is all that crosses the
wire after login. See `docs/pki.md`'s "Relationship to SDS confidentiality"
for the full design (`sharing/encryption`, `CompositionSealing`,
`studio/backend/auth`) and `AuthEnforcementSpec` for the route-level proof
that an unauthenticated, wrong-role, or forged session all fail to
decrypt.

`inspector/Inspector.scala` composes the tree and form panels and is the one
panel with live, per-click navigation (selecting an explorer item or a tree
child re-queries `GET /api/sds/inspect/:id?path=...`).

`Acetone Nail Polish Remover` (`examples/sds/products/Shadows.scala`,
`AcetoneNailRemover`) is a second worked mixture example, alongside
`SecretBlendDegreaser` -- composed from Acetone (97%) and a denatonium
benzoate bittering agent (3%), with no confidential ingredients. It used to
be a plain shadow overriding a text field; it's now a real
`MixtureCompositor` product, so its workspace label ("Acetone Nail Polish
Remover") and classification are genuinely derived rather than hand-typed.

The UI never mutates artifacts directly (SS10, SS21#3): every panel reads
projections and judgment results; there is no "save" button that writes a
raw field, only the (not yet wired) path of emitting a `DSDS` term back to
the server, which `formview/FormView.scala`'s doc comment flags as the
natural next step.

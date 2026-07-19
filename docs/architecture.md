# GRANITE architecture (this implementation)

This repo implements PROMPT.md as a Scala/sbt multi-module build. It is a
pragmatic first pass, not the full self-hosted platform the prompt
describes -- see "Known simplifications" below for exactly where it
diverges and why.

## Modules

```
kernel/    granite-kernel      meta, grammar, changes, surfaces, canonical,
                               judgments, evidence, traces, projections,
                               queries, migrations, language-pack
repo/      granite-repo        objects, patches, branches, merge, rebase,
                               conflicts, local-store
sharing/   granite-sharing     ledger, signatures, publication, sync,
                               chain-refs, encryption (X25519/HKDF/AES-GCM
                               envelope encryption)
examples/pki/  granite-examples-pki
                               the FIRST application built on GRANITE:
                               languages (Certificate/Registry object
                               language + DPKI, chain-validation judgment),
                               authorities (demo CA hierarchy), tutorial,
                               acceptance tests
examples/sds/  granite-examples-sds
                               the SECOND application (the user-facing
                               flagship), depends on examples/pki:
                               languages (SDS/Core object language + DSDS),
                               corpora, chemicals, products (shadows),
                               composition (mixture derivation + real
                               envelope-encryption sealing), render,
                               tutorial, acceptance tests
studio/protocol  granite-studio-protocol
                               JVM+JS shared wire DTOs (circe codecs)
studio/backend   granite-studio-backend
                               http4s server: Studio API for both language
                               packs + auth/ (real login/session) + static
                               frontend
studio/frontend  granite-studio-frontend
                               Scala.js + Laminar Studio UI (both workspaces)
```

Each of the 24 sub-concerns named in PROMPT.md SS19 (`kernel/meta`,
`kernel/grammar`, ... `sharing/chain-refs`) is a real Scala package with
working code, generically parameterized over an object language `L` and its
free changes language `D` wherever the doctrine calls for genericity (e.g.
`ChangeAlgebra[L, D]`, `PathedChange[D]`, `Projection[L]`). They are grouped
into 7 sbt modules along dependency boundaries rather than 24 separately
published artifacts -- that grouping is a build-file simplification, not a
code simplification.

`examples/pki` exists specifically to test that claim: it depends on
`kernel`/`repo`/`sharing` and nothing else, yet gets a full local-first
patch repository, semantic merge/conflict detection, and ledger publication
for its own object language (a certificate registry) with zero SDS-specific
code anywhere beneath it. `examples/sds` came second and depends on
`examples/pki` for the recipient certificates its confidential-composition
encryption seals data to -- the dependency runs PKI-to-SDS, not the other
way round. See `docs/pki.md`, including its naming-symmetry note: every
`Pki...`-prefixed class (`PkiWorkspace`, `PkiApi`, `PkiTutorial`,
`PkiAcceptanceSpec`, `PkiTutorialReportDto`, ...) has an `Sds...` sibling.

## Data flow

```
PKI/Core language pack (examples/pki/languages) -- built first
  -> repo (patches, branches, merge, rebase over DPKI)
  -> sharing (ledger publication, chain refs)

SDS/Core language pack (examples/sds/languages) -- built second, depends on PKI
  -> repo (same generic code, over DSDS)
  -> sharing (same generic code)
  -> examples/pki (recipient certificates for confidential-composition encryption)

studio/backend -- JSON API over both language packs + repo + sharing,
                  auth/ (real login/session) guarding the encryption demo
  -> studio/frontend (Scala.js/Laminar panels; Explorer/Inspector/ValidationPanel
                       are shared components parameterized by `apiBase`, switchable
                       via the PKI/SDS workspace toggle in the shell)
```

## Resolved simplifications

Everything below was previously listed as a known gap and has since been
closed for real (not just documented as "future work") -- what follows is
what actually changed and where the honest remaining edges are.

- **Real SDS textual surface.** `kernel/grammar/engine` is a genuine
  grammar-as-data engine (Token/Lexer/Cst/Elem/CategorySpec/Parser/
  PrintSeg/Printer -- one generic lexer/parser/printer, no per-construct
  hand-written functions), reused by both `examples/sds/surfaces`
  (`SdsGrammar`/`SdsElaborator`/`SdsReifier`/`SdsTextSurface`) and
  `kernel/meta` (see the bootstrap item below). `SdsTextSurface` is a real
  `Surface[Substance]` that parses PROMPT.md SS14's canonical syntax from
  bytes and round-trips `Acetone.pure` losslessly (`SdsTextSurfaceSpec`).
  Shadow overlays round-trip too, for the subset of shapes modeled
  (`override`/`add section(N).field = <textBlock>`). **Still open:**
  JSON/XML/XLSX/PDF surfaces, and the shadow grammar's composition-literal
  ("mixture { ... }") shape.
- **Real repository persistence.** `repo/persistence.FilePersistence` +
  `repo/objects.FileObjectStore` + a persistent `BranchStore` + a
  persistent patch log make `LocalRepo` genuinely disk-backed when
  constructed with a `baseDir` (`Path`) -- a fresh `LocalRepo` pointed at
  the same directory picks up exactly where the last one left off
  (`LocalRepoPersistenceSpec`). In-memory remains the default
  (`baseDir = None`), so existing call sites are unaffected.
- **Mixture-ness is now a first-class, top-level `Substance.composition:
  Option[Composition]` field** (not buried inside a section's opaque field
  map), and `AcetoneNailRemover` was migrated off a plain shadow onto
  `MixtureCompositor`, alongside `SecretBlendDegreaser`. There is still no
  separate `Mixture` ADT -- deliberately: duplicating SDS/Core's kernel
  machinery (`ChangeAlgebra`, `Canonicalizer`, `Projection`, judgments) for
  a sort that's otherwise identical to `Substance` isn't worth the
  duplication tax.
- **Unified Studio API dispatch.** `studio/backend/LanguagePackApi[L]` is
  one generic `workspace`/`inspect`/`validate` dispatcher, parameterized by
  a language pack's item map, `Projection`, and judgments; `SdsApi` and
  `PkiApi` are now thin wrappers combining it with their own bespoke
  render/tutorial-run routes. This changed SDS's own route prefix from
  bare `/api/...` to `/api/sds/...` (matching PKI's `/api/pki/...`) --
  a real, deliberate symmetry fix, not just an internal refactor.
- **Confidential composition is cryptographically enforced AND
  access-controlled, not just redacted.** `sharing/encryption` (X25519 +
  HKDF + AES-GCM envelope encryption) plus
  `examples/sds/composition.CompositionSealing` seal a confidential
  ingredient's true name and percentage so only a holder of the matching
  private key -- issued as a PKI `KeyEncipherment` certificate -- can
  recover it. `studio/backend/auth` (real PBKDF2 password hashing,
  server-side sessions, HttpOnly/SameSite=Strict cookies, and
  `LoginRateLimiter` lockout after repeated failures) gates *who* gets to
  trigger that recovery: the decrypt route reads the caller's role from
  their authenticated session, never from client input. See `docs/pki.md`.
- **Scoped self-hosted bootstrap.** `kernel/meta.MetaSelfDescription.m1` is
  a real `LanguageDef` that describes the meta-language's own four sorts;
  `kernel/meta.MetaTextSurface` is a real `Surface[LanguageDef]` (G1),
  built from the same generic engine as SDS's textual surface, that
  round-trips M1 (and any other `LanguageDef`) losslessly; G1's grammar
  categories correspond one-for-one to the sorts M1 names
  (`MetaBootstrapSpec`). **Still open:** this is self-*description*, not a
  self-hosting *mechanism* -- nothing executes M1 as a program to derive
  new capability at runtime. See `docs/bootstrap.md` for the precise
  boundary.

## Resolved: production path (auth hardening, real UI, deploy)

Both items previously listed here as "remaining known simplifications" have
since been closed:

- **Studio frontend's History/Diff/Merge/AI-review panels are now real,
  branch-addressable views**, not four readers of one shared
  `SdsTutorialReportDto` from a single "run tutorial" button.
  `SdsWorkspace.repo` is a genuine, persistent `LocalRepo[Substance,
  SdsChangeSet]` seeded so every workspace item (plus `"main"`) is an
  addressable branch; `SdsApi` exposes `/branches`, `/history/:branch`,
  `/diff`, `/merge` over the existing generic `repo/branches`,
  `repo/localstore`, `repo/merge`, `repo/rebase` machinery, and AI review
  reuses the existing generic `/validate/:id` route keyed by branch id. See
  `docs/sds-studio.md`. **Still open:** PKI mirroring (branches/history/
  diff/merge for the PKI pack) and wiring FormView's "commit" path to
  actually emit DSDS terms back to the server -- both explicitly deferred,
  not attempted here.
- **Auth is now a durable, file-backed identity system**, not a hardcoded
  in-memory map. `studio/backend/auth/UserStore` persists users as JSON
  under `GRANITE_STUDIO_DATA_DIR` (circe, not `FilePersistence`'s Java
  serialization -- auth data should be human-inspectable). Login rate
  limiting now tracks both per-username and per-source-IP dimensions
  (`LoginRateLimiter`). TOTP-based MFA (RFC 6238, hand-rolled from JDK
  primitives, `auth/Totp.scala`) is available as an optional per-user
  second factor, gating the session cookie via a short-lived pending-session
  token (`PendingMfaSessions`). Password reset is token-based
  (`auth/PasswordReset.scala`), returned directly in the API response since
  this repo has no email infra -- documented as a dev-mode convention, not
  production secrecy. **Still open:** the user store remains
  self-admin-only (no password-reset delivery, no admin console) -- a real
  deployment would still want a proper IdP.
- **A deploy path exists**: a multi-stage `Dockerfile` (sbt-assembly fat jar
  + `fullLinkJS` production frontend build) produces one runnable image, and
  `.github/workflows/ci.yml` runs the full per-module test matrix below plus
  a Docker build/smoke-test/optional-GHCR-push job. No specific cloud target
  is wired -- the image just needs to be runnable via `docker run`.

## Running it

```
sbt kernel/test               # engine + meta bootstrap closure tests
sbt examplesPki/test          # 11 acceptance scenarios for the PKI language pack
sbt examplesSds/test          # SS20 + composition/confidentiality/sealing + textual surface round-trips
sbt repo/test                 # merge/rebase + disk persistence
sbt sharing/test              # X25519/AES-GCM envelope encryption primitive
sbt studioBackend/test        # password hashing, sessions, rate limiting, MFA, password reset, branch API, route-level auth enforcement
sbt studioFrontend/fastLinkJS # or fullLinkJS for the production bundle
sbt studioBackend/run         # http://localhost:8088 -- PKI and SDS workspaces
docker build -t granite-studio . && docker run -p 8088:8088 granite-studio
```

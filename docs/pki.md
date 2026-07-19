# PKI: the first application built on GRANITE

`examples/pki` is the **first** application built on GRANITE -- not a
follow-on to SDS. Its object language, changes, and judgment are built
directly on `kernel`/`repo`/`sharing` with zero SDS-specific code anywhere
beneath it, proving those layers are genuinely language-agnostic. SDS/Core
(`examples/sds`) is the **second** application, and the flagship
user-facing one; it depends on `examples/pki` for the recipient
certificates its confidential-composition encryption seals data to. The two
packs are real siblings: wherever a class is named `Pki...`, its SDS
counterpart is named `Sds...` (`PkiWorkspace`/`SdsWorkspace`,
`PkiApi`/`SdsApi`, `PkiTutorial`/`SdsTutorial`,
`PkiAcceptanceSpec`/`SdsAcceptanceSpec`,
`PkiTutorialReportDto`/`SdsTutorialReportDto`, `PkiInterpreter`/
`SdsInterpreter`, `PkiProjection`/`SdsProjection`, and so on).

## Object language and DPKI

- `Subject`, `Certificate` (serial, subject, public key + its
  `keyAlgorithm`, issuer reference -- `None` means self-signed trust
  anchor, validity window, key usage, signature), `RevocationEntry`, and the
  aggregate artifact `Registry` (`languages/Pki.scala`).
- `PkiChange`: `IssueCertificate`, `RevokeCertificate` (`languages/PkiChanges.scala`),
  interpreted by `PkiInterpreter.apply` the same way `SdsInterpreter.apply`
  interprets `SdsChangeSet`.
- `given` instances wire `Registry`/`PkiChangeSet` into the generic kernel
  machinery: `ChangeAlgebra`, `PathedChange` (so `repo/merge` and
  `repo/rebase` work unmodified), and `Canonicalizer` (so `repo/objects`
  content-addressing and `sharing/ledger` publication work unmodified).

## Chain validation -- real cryptography, not a toy

`languages/ChainValidation.scala`'s `ChainValidationJudgment` walks a
certificate's issuer chain up to a self-signed trust anchor and checks, at
every hop:

- the certificate is not expired and not yet-valid (`notBefore`/`notAfter`)
- the certificate is not revoked
- the certificate's signature actually verifies against its issuer's public
  key -- using `sharing/signatures.Signatures.verify`, the exact same
  Ed25519 verification code the sharing ledger uses to check publication
  signatures
- every non-root issuer has `CertSign` key usage
- the chain terminates within a bounded number of hops (guards against
  issuer cycles)

This is exercised by `PkiAcceptanceSpec`: a tampered intermediate signature,
an expired leaf, and a revoked leaf are each independently caught.

## Demo hierarchy and tutorial

`authorities/DemoPki.scala` issues a real root -> intermediate -> leaves
hierarchy with real generated keys: Ed25519 for the signing certificates,
and a real X25519 `KeyEncipherment` certificate
(`issueEncryptionCert`/`regulatorEncryption`) for the regulator's
encryption key. `tutorial/PkiTutorial.scala` drives the signing side
end-to-end: issue all certificates, validate the whole registry (clean),
revoke a leaf and re-validate (now flagged), tamper with the intermediate's
signature and re-validate (now flagged differently), then publish the
root's public key as a trust-anchor announcement to `sharing/ledger` -- the
PKI analogue of SDS publishing a certified revision.

## In GRANITE Studio

The same generic `Explorer`/`Inspector`/`ValidationPanel` frontend
components used for SDS are reused for PKI, parameterized by `apiBase =
"/api/pki"` instead of `"/api/sds"` -- no SDS-specific code in those
components. A workspace toggle (SDS / PKI) in the shell switches between
them; a dedicated `PkiTutorialPanel` runs the tutorial above.

Backend routing is unified: `studio/backend/LanguagePackApi[L]` is one
generic `workspace`/`inspect`/`validate` dispatcher, parameterized by a
language pack's item map, `Projection`, and judgments. `SdsApi` and
`PkiApi` are now thin wrappers that combine `LanguagePackApi` with their
own bespoke render/tutorial-run routes -- the duplication a prior version
of this doc flagged as a "known simplification" is gone. `PkiWorkspace` /
`SdsWorkspace` remain separate (each pack's demo data is genuinely
different), but the routing logic over them is shared.

## Relationship to SDS confidentiality -- the encryption wiring

SDS's `Audience`-based composition redaction was originally not
cryptographically enforced -- `audience=internal` was just an
unauthenticated query parameter. That gap is closed in two layers:

### Layer 1: real cryptography (not a flag)

- **`sharing/encryption.Encryption`**: real hybrid/envelope encryption --
  X25519 ECDH per recipient, HKDF-SHA256 to derive a wrapping key, AES-256-
  GCM for both the wrapped content key and the payload. One ephemeral
  keypair per `seal` call; each recipient gets their own wrapped copy of a
  single random content key. `open` fails closed (returns `None`, not an
  exception) for an unknown recipient id, a wrong private key, or tampered
  ciphertext -- proven in `EncryptionSpec`.
- **PKI certificates carry a `keyAlgorithm` field** (`"Ed25519"` for
  signing, `"X25519"` for encryption -- different algorithms, both
  Curve25519-based). `DemoPki.issueEncryptionCert` issues a real X25519
  encryption certificate (`KeyUsage.KeyEncipherment`), still signed by its
  issuer's Ed25519 signing key -- subject and issuer key algorithms are
  independent, exactly as in real X.509.
- **`examples/sds/composition.CompositionSealing`**: seals a confidential
  ingredient's true name+percentage to a list of `(recipientId, PublicKey)`
  pairs; non-confidential ingredients need no protection and stay in the
  clear. `unseal` recovers the plaintext only for a matching recipient id
  *and* private key. Proven end-to-end in `CompositionSealingSpec` against
  a real PKI-issued X25519 certificate.

### Layer 2: real authentication (not a client-supplied role)

The cryptography alone wasn't the whole gap: the original demo endpoint
accepted `?as=regulator` from **any** caller and used it directly to pick
which server-held key to try -- so "authorization" was just whatever the
client claimed. `studio/backend/auth` closes that:

- **`Passwords`**: PBKDF2-HMAC-SHA256 (210,000 iterations, OWASP's 2023
  floor), salted per-password, verified in constant time. No plaintext
  password is stored.
- **`Users`**: a demo-only credential store (`regulator` /
  `correct-horse-battery-staple`, `guest` / `guest`) mapping a verified
  username+password to a `role`. A real deployment would back this with a
  durable identity provider, and would likely federate to PKI certificates
  rather than passwords -- what matters here is that `role` is looked up
  server-side from a verified credential, never taken from client input.
- **`Sessions`**: server-side session store keyed by a random,
  unguessable 256-bit token; sessions expire (30 min TTL) and can be
  explicitly invalidated (logout).
- **`LoginRateLimiter`**: after 5 consecutive failures for a username, further
  attempts are rejected (`429 Too Many Requests`) for 60 seconds, even with
  the correct password, until a success or the window elapses
  (`LoginRateLimiterSpec`, plus a route-level lockout test in
  `AuthEnforcementSpec`).
- **`AuthApi`**: `POST /api/auth/login` checks the rate limiter, then
  verifies credentials and sets an HttpOnly, `SameSite=Strict` session
  cookie; `POST /api/auth/logout` invalidates it; `GET /api/auth/me`
  reports the current session.
- **`EncryptionApi`'s decrypt route** no longer takes a `?as=` parameter at
  all -- it reads `AuthApi.currentSession(req).map(_.role)` and defaults to
  `"anonymous"` (which fails closed) if there is no valid session. It's a
  `POST`, not a `GET`, so a `SameSite=Strict` cookie (not sent on
  cross-site requests, including cross-site fetches) is the primary
  defense against a forged cross-site call.

`AuthEnforcementSpec` proves this at the HTTP route level, not just in
isolated unit tests: an unauthenticated request, a `guest`-role session,
and a forged/unknown cookie all leave the ingredient sealed; only a real,
freshly-authenticated `regulator` session recovers it; logging out re-seals
it immediately. GRANITE Studio's Confidentiality tab exposes a real login
form wired to these routes -- verified live in a browser (log in as
`regulator`, decrypt succeeds; log out, decrypt reseals).

**Still open:** this is a session-cookie web app, not a hardened identity
system -- there's no password reset, no MFA, the rate limiter is per-
username rather than also per-IP, and the demo user store is a hardcoded
in-memory map. Those are standard web-app hardening concerns orthogonal to
what this wiring set out to prove: that decryption authorization comes from
a verified credential, not from a value the caller gets to state.

## Known simplification: SDS and PKI both get hand-written demo data

There is no SDS-textual-surface equivalent for PKI certificates yet --
`examples/pki/authorities/DemoPki` builds its root/intermediate/leaf
hierarchy directly as Scala values, the way `examples/sds/chemicals` used
to before `SdsTextSurface` existed (see `docs/architecture.md`). A textual
or JSON certificate-request surface is a natural next step, following the
same grammar-as-data engine (`kernel/grammar/engine`) SDS and the meta-
language bootstrap (`kernel/meta`) both already use.

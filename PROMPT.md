Here is a master build prompt for GRANITE, with SDS as the flagship and the sharing/repository layer baked in from the start.

You are building **GRANITE**, a language-oriented semantic artifact platform.

GRANITE is not a traditional model-driven code generator. It is a self-describing system for defining languages, their byte surfaces, their free changes languages, their interpreters, their projections, their validators, their repositories, and their sharing protocol.

The flagship example is **SDS Studio**, a complete Safety Data Sheet authoring environment for multilingual chemical documents, with Acetone as the main tutorial chemical.

Build the product as a coherent whole, not as isolated demos.

# 1. Core Vision

GRANITE starts with two predefined seed languages:

1. **Meta-language**
   The language used to define languages.

2. **Grammar-language**
   The language used to define byte surfaces for languages: text, binary, JSON, XML, XLSX, PDF-like surfaces, UI event surfaces, and canonical binary surfaces.

From those two seeds, GRANITE can define every other language.

The system must support the principle:

```text
For every language L, there is a free changes language ΔL.
```

A language defines what can exist.

Its free changes language defines how artifacts of that language can change.

The UI never mutates artifacts directly. The UI emits terms in the corresponding free changes language.

```text
user action
  -> ΔL term
  -> checked application
  -> new artifact revision
```

GRANITE must be a platform where language definitions produce:

```text
object models
free changes languages
byte surfaces
parsers
printers
canonical forms
hashes
interpreters
validators
projections
editors
diffs
merges
rebases
traces
queries
migrations
renderers
AI proposal schemas
repository behavior
sharing behavior
```

# 2. Foundational Doctrine

Do not build a Talend-style or late-2000s model-driven code generator.

Avoid:

```text
model -> generated code -> generated code becomes source of truth
```

Instead build:

```text
typed semantic artifact
  -> byte surfaces
  -> projections
  -> interpreters
  -> validators
  -> renderers
  -> target-language implementations
```

Generated code may exist, but it is not authoritative.

The semantic artifact remains the source of truth.

A “format” is not foreign if it serializes the same AST. It is a **surface** of the language.

Everything persisted is bytes.

```text
Text is bytes plus an encoding.
JSON is bytes plus text encoding plus JSON grammar.
XML is bytes plus text encoding plus XML grammar.
XLSX is bytes plus ZIP/container grammar plus XML subgrammars.
PDF is bytes plus PDF object grammar plus rendering semantics.
```

Therefore define:

```text
Surface(L) =
  byte-level serialization
  decoding/framing rules
  grammar
  AST mapping
  parse/print laws
```

Different surfaces of the same language are lossless or normalized serializations of the same semantic artifacts.

Different languages are connected by translations.

```text
same language:
  parseσ : Bytes -> AST(L)
  printσ : AST(L) -> Bytes

different languages:
  translate : AST(A) -> Candidate AST(B)
```

# 3. Bootstrap Architecture

Implement a small trusted bootstrap:

```text
M₀: minimal seed meta-language
G₀: minimal seed grammar-language
```

Use them to define:

```text
M₁: full self-hosted meta-language
G₁: full self-hosted grammar-language
```

After bootstrap:

```text
M₁ describes languages.
G₁ describes byte surfaces.
M₁ defines G₁.
G₁ gives M₁ its own byte surfaces.
```

The meta-language itself must have:

```text
Meta
ΔMeta
Meta byte surfaces
Meta judgments
Meta projections
Meta migrations
Meta tests
Meta laws
```

There must be no hidden imperial language outside the system.

# 4. Language Pack Model

Every GRANITE language must be represented as a complete language pack.

Define a core record similar to:

```text
LanguagePack {
  name
  version

  objectLanguage
  freeChangesLanguage

  surfaces
  canonicalizer
  hasher

  nameResolution
  judgments
  evidenceLanguage
  traceLanguage

  interpreters
  projections
  queries

  migrations

  laws
  tests

  provenancePolicy
  trustPolicy
  effects
  workflow
}
```

For every language `L`, derive or define:

```text
L        object language
ΔL       free changes language
ΣL       byte surfaces
Γ(L,σ)   grammar for each surface σ
J(L)     judgments and validators
Π(L)     proof/evidence language
T(L)     trace language
Q(L)     query/index language
M(L)     migration language
V(L)     projections/views/editors
```

# 5. Free Changes Language

For every language `L`, derive a free changes language `ΔL`.

Example:

```text
SDS
  Document
  Section
  Field
  Sentence
  Measurement

SDS-Changes
  SetField
  AddSection
  RemoveSection
  ReplaceSentence
  MoveBlock
  OverridePath
  AcceptBaseChange
  RebaseShadow
  PublishRevision
```

For the meta-language:

```text
Meta-Changes
  AddSort
  RemoveSort
  AddConstructor
  RenameField
  AddJudgment
  AddGrammarRule
  ReplaceProjection
  DeprecateConstructor
```

Implement:

```text
applyL : L -> ΔL -> Result L
composeΔ : ΔL -> ΔL -> ΔL
emptyΔ : ΔL
diffL : L -> L -> Candidate ΔL
```

Laws:

```text
apply(x, emptyΔ) = x

apply(apply(x, a), b)
  =
apply(x, composeΔ(a, b))

if independent(a, b):
  composeΔ(a, b) = composeΔ(b, a)
```

The free changes language is the foundation for:

```text
undo
redo
semantic diff
semantic merge
rebase
audit
workflow
review
AI proposals
collaboration
sharing
repository synchronization
```

# 6. Repository Model

Build a local semantic repository inspired by Pijul, not Git.

The repository stores typed semantic artifacts and typed changes, not opaque line diffs.

It must support:

```text
immutable artifacts
content-addressed objects
semantic changes
commuting independent changes
patch dependencies
branch-local names
semantic merge
semantic conflicts
rollback
rebase
audit trail
local-first work
sharing/sync
```

Core concepts:

```text
Repo
Branch
Artifact
LanguagePack
Object
ChangeSet
Patch
PatchDependency
Conflict
Name
Ref
Commit
Snapshot
Workspace
```

Unlike Git, the fundamental unit is not a file diff.

The fundamental unit is:

```text
typed change in ΔL
```

A repository revision is a graph of semantic changes.

A branch is a named view over a set of accepted changes.

A merge is the attempt to compose typed changes.

Independent changes commute.

Conflicts are semantic objects, not text markers.

Example:

```text
Change A:
  SetField(/section/9/boilingPoint, 56.1 °C)

Change B:
  SetField(/section/4/firstAid/fr, "...")

Result:
  commute, merge automatically

Change C:
  SetField(/section/9/boilingPoint, 57 °C)

Result:
  semantic conflict at /section/9/boilingPoint
```

# 7. Sharing and Blockchain Layer

Build a sharing layer where local repositories can branch from, publish to, and synchronize through a shared ledger.

The ledger is blockchain-like, but it should not store every artifact body directly.

It stores:

```text
published artifact hashes
language pack hashes
change hashes
branch heads
approval signatures
policy certificates
provenance attestations
publication events
dependency references
```

Local repositories keep full artifact data.

The blockchain or shared ledger provides:

```text
global publication identity
tamper-evident history
shared branch discovery
signed release references
cross-organization synchronization
audit-grade publication records
optional decentralized trust
```

Design the flow:

```text
1. User creates local repo from shared chain reference.
2. Repo fetches required language packs and artifact roots.
3. User creates local branch.
4. User edits artifacts through ΔL changes.
5. Local semantic repository records patches.
6. User validates, reviews, and signs.
7. User publishes selected branch head or release to chain.
8. Other users can branch from that published reference.
9. Repos synchronize by exchanging semantic patches and resolving typed conflicts.
```

This creates a local-first, Pijul-like semantic patch repository with blockchain-backed publication and sharing.

Do not make the blockchain the runtime database.

The blockchain is the publication and trust spine.

The local repository is the working body.

# 8. Trust and Evidence

Every artifact and change must carry provenance and trust.

Trust levels should include:

```text
kernelChecked
ruleValidated
tested
humanReviewed
external
aiSuggested
aiExtracted
aiTranslatedDraft
unsafeTrust
rejected
```

AI output must never be committed as authoritative automatically.

AI may produce candidate changes.

```text
AI output
  -> Candidate ΔL
  -> validation
  -> diff preview
  -> human review
  -> commit
```

For regulated domains, publication requires explicit validation and approval.

# 9. AI Integration

AI fits at the boundary between messy human artifacts and typed semantic artifacts.

AI must be used for:

```text
candidate patch generation
legacy document extraction
semantic linking
translation drafts
validation explanation
refactoring proposals
language-definition drafting
search and navigation
workflow assistance
```

AI must not be:

```text
the kernel
the validator
the final approver
the storage format
the legal source
the unit checker
the merge algorithm
the audit trail
```

Core doctrine:

```text
AI proposes.
GRANITE disposes.
```

AI emits candidate `ΔL` terms, never silent mutations.

# 10. GRANITE Studio

Build a generic workbench UI called **GRANITE Studio**.

SDS Studio must be implemented as:

```text
GRANITE Studio + SDS language pack
```

Do not build a one-off SDS UI.

The generic Studio must support:

```text
workspace browser
artifact explorer
tree projection
form inspector
table editor
graph projection
multilingual editor
quantity/unit editor
phrase/corpus picker
validation panel
history browser
semantic diff viewer
semantic merge viewer
overlay/inheritance lens
AI proposal review
render preview
publication panel
chain/share panel
```

The UI asks the active language:

```text
What is this object?
What children does it expose?
What fields are editable?
What operations are valid here?
What judgments apply?
What projections are available?
What render targets exist?
What changes would this edit produce?
```

The UI must never mutate artifacts directly.

Every edit produces a `ΔL` term.

```text
projection edit
  -> candidate ChangeSet
  -> check
  -> preview
  -> commit
```

# 11. SDS Studio Flagship

The main example is **SDS Studio**, a Safety Data Sheet authoring system.

It must demonstrate that GRANITE can model real professional object languages used by non-programmers.

An SDS is not a document.

It is a compiled view of typed regulatory objects.

SDS concepts:

```text
Substance
Mixture
Product
SdsDocument
Section
Block
Paragraph
Sentence
FreeText
RegulatedPhraseRef
TemplatePhrase
Measurement
Quantity
Unit
Classification
Regulation
PhraseCorpus
Overlay
ShadowDocument
ValidationReport
RenderedSds
Approval
Publication
```

SDS must support:

```text
16-section SDS structure
multilingual text
official regulated phrases
free text
phrase templates
typed measurements
unit validation
chemical identity
product families
base documents
shadow documents
overrides
inheritance
semantic rebase
semantic diff
translation staleness
PDF rendering
publication with hashes
```

# 12. Acetone Tutorial

Use Acetone as the main tutorial chemical.

Create:

```text
Acetone Pure
  base substance SDS

Acetone Industrial Grade
  shadow of Acetone Pure

Acetone HPLC Grade
  shadow of Acetone Pure

Acetone Cleaning Solvent
  shadow of Acetone Pure

Acetone Nail Remover
  mixture derived from Acetone Pure
```

Also include a few secondary chemicals:

```text
Ethanol
Propan-2-ol
Sodium hydroxide
```

But keep Acetone as the spine of the tutorial.

The tutorial flow:

```text
1. Define Acetone as a substance object.
2. Attach identity fields: CAS, EC, formula, IUPAC.
3. Add hazard phrase references.
4. Add physical measurements with units.
5. Render English SDS.
6. Add French text.
7. Create Industrial Acetone as a shadow.
8. Override product name and composition.
9. Change base Acetone.
10. Rebase the shadow.
11. Resolve a semantic conflict.
12. Publish certified SDS revision.
13. Share publication reference through the chain.
14. Branch a local repo from the published chain reference.
15. Apply local changes and sync semantic patches.
```

# 13. SDS Shadow Semantics

Implement:

```text
ShadowDocument = base revision + overlay ChangeSet
```

Effective document:

```text
effective(base, overlay) = document
```

Rebase:

```text
rebase(oldBase, newBase, overlay) = RebaseResult
```

Required laws:

```text
effective(base, emptyOverlay) = base

if path not overridden:
  effective(base, overlay)[path] = base[path]

if path overridden:
  effective(base, overlay)[path] = overlay[path]

if path not overridden:
  effective(newBase, rebase(oldBase, newBase, overlay))[path]
    =
  newBase[path]
```

UI states:

```text
inherited
overridden
base changed underneath
semantic conflict
validated
generated
stale translation
```

# 14. SDS Example Syntax

Provide a canonical textual surface for SDS.

Example:

```text
module examples.sds.acetone

substance Acetone {
  identity {
    cas = "67-64-1"
    ec = "200-662-2"
    formula = "C3H6O"
    iupac = "propan-2-one"
  }

  classification EU_CLP {
    signalWord = Danger
    pictograms = [GHS02, GHS07]
    hazards = [
      H225,
      H319,
      H336
    ]
  }

  section 1 Identification {
    productName = text {
      en = "Acetone"
      fr = "Acétone"
    }
  }

  section 2 Hazards {
    sentence phrase H225
    sentence phrase H319
    sentence phrase H336
    sentence phrase P210
  }

  section 9 PhysicalProperties {
    field boilingPoint =
      temperature(56.05, Celsius)
        at pressure(1013, hPa)

    field flashPoint =
      temperature(-20, Celsius)
        method "closed cup"
  }
}
```

Shadow example:

```text
module examples.sds.acetone_industrial

shadow AcetoneIndustrial
  basedOn examples.sds.acetone.Acetone@17
{
  override section(1).productName = text {
    en = "Acetone 99.5%, Industrial Grade"
    fr = "Acétone 99,5 %, qualité industrielle"
  }

  override section(3).composition = mixture {
    component Acetone concentration range(99.0 %, 99.8 %)
  }

  add section(16).revisionNote = text {
    en = "Adapted from pure acetone SDS for industrial grade product."
    fr = "Adapté de la FDS acétone pure pour le produit de qualité industrielle."
  }
}
```

# 14b. SDS/Core Scala Target Example

The canonical SDS surface above is the source of truth. `SDS/Core` targets Scala: the object language, judgments, and `ΔL` (SDS-Changes) are projected into Scala sealed traits, case classes, and pure functions. This generated Scala is a projection, not the artifact itself.

```scala
package granite.targets.scala.sds.core

// SDS object language, projected from the Meta-language definition
sealed trait SdsField
final case class TemperatureField(value: Double, unit: TemperatureUnit, atPressure: Option[Pressure]) extends SdsField
final case class TextField(byLocale: Map[Locale, PhraseRef]) extends SdsField

final case class Identity(cas: String, ec: String, formula: String, iupac: String)

final case class Classification(
  regime: Regulation,
  signalWord: SignalWord,
  pictograms: List[Pictogram],
  hazards: List[HazardPhrase]
)

final case class Substance(
  name: String,
  identity: Identity,
  classification: Classification,
  sections: Map[SectionNumber, Section]
)

// SDS-Changes (ΔSDS), projected as an ADT with a total interpreter
sealed trait SdsChange
final case class SetField(path: Path, value: SdsField) extends SdsChange
final case class AddSection(number: SectionNumber, section: Section) extends SdsChange
final case class RemoveSection(number: SectionNumber) extends SdsChange
final case class ReplaceSentence(path: Path, sentence: Sentence) extends SdsChange
final case class OverridePath(path: Path, value: SdsField) extends SdsChange

object SdsInterpreter {
  // applyL : L -> ΔL -> Result L
  def apply(doc: Substance, change: SdsChange): Either[SdsError, Substance] = change match {
    case SetField(path, value)      => setField(doc, path, value)
    case AddSection(number, sec)    => addSection(doc, number, sec)
    case RemoveSection(number)      => removeSection(doc, number)
    case ReplaceSentence(path, s)   => replaceSentence(doc, path, s)
    case OverridePath(path, value)  => setField(doc, path, value) // recorded as an overlay entry upstream
  }

  // J(L): judgments/validators, e.g. unit-checking a quantity before it becomes a change
  def validateQuantity(field: SdsField): Either[SdsError, Unit] = field match {
    case TemperatureField(_, unit, _) if !unit.isTemperature =>
      Left(SdsError.UnitMismatch(expected = "temperature", got = unit))
    case _ => Right(())
  }
}
```

Because Scala is the reference target for `SDS/Core`, GRANITE's kernel emits this projection directly from the language pack (object language, `ΔL`, judgments) rather than hand-writing it — the same way `SDS/UI` emits a WebAssembly module from the projection/view layer so identical validation logic runs client-side in GRANITE Studio's browser UI.

# 15. Multilingual Model

Represent translations as structured objects.

Translation states:

```text
officialCorpus
humanReviewed
aiDraft
staleBecauseSourceChanged
rejected
```

Regulated phrases must resolve from official or demo corpora.

AI may draft free text translations, but must mark them as untrusted until reviewed.

When source free text changes, dependent translations become stale unless they are official phrase references.

# 16. Units and Measurements

Implement typed quantities.

Examples:

```text
Quantity[temperature]
Quantity[pressure]
Quantity[mass_per_body_mass]
Quantity[percentage]
```

The system must reject invalid unit usage.

Example:

```text
LD50 = 56 °C
```

must fail because LD50 requires mass per body mass, not temperature.

# 17. Byte Surfaces

For SDS, implement at least:

```text
SDS_Text_UTF8
SDS_Canonical_Binary
SDS_JSON
SDS_UI_Surface
SDS_Rendered_PDF
```

Text, JSON, XML, XLSX, PDF, and binary forms are all byte surfaces.

Classify surfaces as:

```text
authoring surface
serialization surface
rendering surface
```

Lossless surfaces must satisfy:

```text
parseσ(printσ(x)) = x
```

Normalized surfaces must satisfy:

```text
printσ(parseσ(bytes)) = normalizeσ(bytes)
```

Rendered surfaces may be lossy unless they embed semantic payloads.

# 18. Derived Tooling Targets

GRANITE may emit tooling in target languages such as:

```text
Rust
TypeScript
Kotlin
Scala
SQL
WebAssembly
Lean
Coq
HTML/CSS
PDF
```

GRANITE's own kernel and language packs are polyglot-capable, but SDS has a designated primary target per layer:

```text
SDS/Core -> Scala
SDS/UI   -> WebAssembly
```

`SDS/Core` is the semantic layer: object language, ΔL, judgments, validators, interpreters, and canonicalizers. Scala is its primary target because its algebraic data types, pattern matching, and typeclass-based judgments map directly onto GRANITE's sorts, constructors, and judgments, without inventing a parallel type system.

`SDS/UI` is the projectional layer: tree/form/table/graph projections, the diff/merge viewer, and render preview. WebAssembly is its primary target so the same projection and validation logic that runs in GRANITE Studio's backend can run client-side in a browser, with no re-implementation in JavaScript and no drift between server-checked and client-checked judgments.

Other target languages (Rust, TypeScript, Kotlin, SQL, Lean, Coq) remain available as secondary or experimental targets for specific concerns (systems integration, query indexes, formal proofs), but Scala and WebAssembly are the reference targets that the acceptance scenarios and tutorial must build against.

But generated target artifacts are not source of truth.

Source of truth remains:

```text
GRANITE language artifacts
GRANITE semantic objects
GRANITE changes
GRANITE repository history
```

Target-language outputs are projections or implementations.

# 19. Suggested Product Structure

Build a monorepo:

```text
granite/
  README.md

  kernel/
    meta/
    grammar/
    language-pack/
    changes/
    surfaces/
    canonical/
    judgments/
    evidence/
    traces/
    projections/
    queries/
    migrations/

  repo/
    objects/
    patches/
    branches/
    merge/
    rebase/
    conflicts/
    local-store/

  sharing/
    ledger/
    signatures/
    publication/
    sync/
    chain-refs/

  studio/
    shell/
    explorer/
    inspector/
    tree-view/
    form-view/
    diff-view/
    merge-view/
    validation-panel/
    history-panel/
    ai-review/
    render-preview/
    sharing-panel/

  examples/
    sds/
      languages/
      corpora/
      chemicals/
      products/
      render/
      tests/
      tutorial/

  targets/
    scala/       # primary target for SDS/Core
    wasm/        # primary target for SDS/UI
    rust/
    typescript/
    sql/
    lean/

  docs/
    architecture.md
    bootstrap.md
    repository.md
    sharing-ledger.md
    sds-studio.md
    ai-in-granite.md
```

# 20. Acceptance Scenarios

Implement acceptance tests for the whole system.

## Bootstrap

```text
Given M₀ and G₀
When GRANITE loads M₁ and G₁
Then M₁ describes itself
And G₁ defines at least one byte surface for M₁
```

## Free changes

```text
Given a language L
When GRANITE derives ΔL
Then editor operations produce ΔL terms
And applyL applies them to L artifacts
```

## SDS shadow

```text
Given AcetonePure@17
When AcetoneIndustrial is created as a shadow
Then non-overridden fields are inherited
And overridden fields are local
```

## Rebase

```text
Given AcetoneIndustrial based on AcetonePure@17
When AcetonePure@18 changes a non-overridden phrase
Then AcetoneIndustrial inherits the change
```

## Conflict

```text
Given AcetoneIndustrial overrides boilingPoint
When AcetonePure changes boilingPoint
Then the local value remains
And GRANITE creates a review warning
```

## Units

```text
When a user enters LD50 = 56 °C
Then validation fails
Because LD50 requires mass per body mass
```

## Multilingual staleness

```text
Given a French free-text translation
When the English source text changes
Then the French translation becomes stale
```

## Repository merge

```text
Given two independent SDS changes
When branches are merged
Then the changes commute
And no conflict is produced
```

## Repository conflict

```text
Given two branches edit the same semantic path differently
When branches are merged
Then a typed semantic conflict is produced
```

## Chain sharing

```text
Given a local SDS repository
When a signed publication is pushed to the sharing ledger
Then the ledger records artifact hashes, change hashes, branch head, signatures, and policy certificates
```

## Branch from chain

```text
Given a published SDS reference on the ledger
When a new local repository branches from it
Then the local repo fetches required artifacts
And can apply local semantic patches
```

## SDS rendering

```text
Given AcetoneIndustrial@3
When rendering EU French PDF
Then the rendered artifact records:
  document hash
  overlay hash
  phrase corpus hash
  template hash
  renderer hash
```

## AI proposal

```text
Given an AI-suggested SDS edit
When GRANITE receives it
Then it is stored as Candidate ΔSDS
And requires validation and human review before commit
```

# 21. Non-Negotiable Design Rules

1. The semantic artifact is the source of truth.
2. The UI is a projection.
3. The UI emits changes, not mutations.
4. Every language has a free changes language.
5. Every persisted format is a byte surface.
6. Text is a byte surface with an encoding.
7. JSON, XML, XLSX, PDF, and binary formats are surfaces or translations, not special cases.
8. Generated code is disposable unless promoted to a first-class artifact.
9. The repository stores typed changes, not line diffs.
10. Independent semantic changes commute.
11. Conflicts are typed semantic objects.
12. Blockchain is for publication, trust, sharing, and branch discovery, not for local editing.
13. AI proposes candidate changes only.
14. Validation, evidence, provenance, and workflow are first-class.
15. SDS Studio is the flagship, but GRANITE Studio must remain generic.

# 22. Final Product Goal

Deliver a working GRANITE prototype that demonstrates:

```text
self-hosted language definition
grammar-defined byte surfaces
free changes language derivation
semantic repository
local Pijul-like patch workflow
blockchain-backed publication and sharing
generic projectional UI
SDS Studio as flagship
Acetone shadow/rebase tutorial
multilingual SDS rendering
semantic diff/merge/conflict handling
AI candidate patch workflow
```

The product should make this statement true:

```text
GRANITE is a projectional workbench and semantic repository for typed object languages.

SDS Studio is its flagship example.

A Safety Data Sheet is not a document.
It is a compiled, validated, multilingual projection of typed regulatory artifacts.

A local repository is not a folder of files.
It is a graph of semantic changes.

A shared chain is not the database.
It is the tamper-evident publication spine.
```

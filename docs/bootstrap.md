# Bootstrap (this implementation)

PROMPT.md SS3 calls for a trusted M0/G0 seed that defines a full self-hosted
M1/G1, such that "M1 describes languages," "M1 defines G1," and "G1 gives
M1 its own byte surfaces."

## What's actually closed

- **M0**: `kernel/meta.{LanguageDef, SortDef, ConstructorDef, FieldDef}` --
  a small, fixed, hand-written meta-language shape. Any `LanguageDef` value
  can describe a language's sorts and constructors; `describesItself` is
  true once it names at least one sort.
- **M1** (`kernel/meta/MetaSelfDescription.m1`): a real `LanguageDef` value
  that names the meta-language's own four sorts -- `FieldDef`,
  `ConstructorDef`, `SortDef`, `LanguageDef` -- with each sort's single
  constructor listing exactly the real Scala case class's own fields. This
  is M1 describing itself, not just describing some other language (SDS's
  `LanguageDef`, built by hand in `SdsAcceptanceSpec`'s "Bootstrap" test,
  remains the "M1 describes languages [other than itself]" half).
- **G1** (`kernel/meta.{MetaGrammar, MetaElaborator, MetaReifier,
  MetaTextSurface}`): a real `Surface[LanguageDef]` -- an actual textual
  grammar, described as data over the exact same generic engine
  (`kernel/grammar/engine`) that gives SDS its textual surface, not a
  separate one-off parser. It parses and prints any `LanguageDef` value
  losslessly (`MetaBootstrapSpec` checks this against both M1 and an
  unrelated hand-written SDS `LanguageDef`), which is "G1 gives M1 its own
  byte surface."
- **"M1 defines G1"**: checked structurally, not just asserted in a
  comment. `MetaGrammar`'s four grammar categories
  (`languageDef`/`sortDef`/`constructorDef`/`fieldDef`) correspond one-for-
  one to the four sorts M1 itself names -- `MetaBootstrapSpec` asserts this
  set equality directly. G1's shape isn't independently invented; it's
  built from the same four constructs M1 describes.

## What's still open

This is **not** a self-hosting *mechanism*. M1 here is a static,
hand-written value -- nothing executes it as a program to *derive* new
capability at runtime. A fuller closure would have M0 be a tiny interpreter
that takes a `LanguageDef`-shaped term and produces something that behaves
like `LanguageDef` itself (checking, generating, or otherwise treating it
as executable), such that M1 could be *evaluated* by M0 rather than merely
*equal to* what M0's own case classes already are. That's a genuinely
research-scale undertaking (it's most of what a self-hosting compiler
bootstrap requires) and remains out of scope here -- what's built is the
honest, checkable *shape* of the doctrine (self-description + a real byte
surface derived from the same shape), not the self-hosting mechanism.

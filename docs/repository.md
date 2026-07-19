# Repository (this implementation)

`repo/` implements PROMPT.md SS6's Pijul-inspired semantic repository,
generically over any object language `L` and free changes language `D`.

- **Objects** (`repo/objects`): content-addressed. `ObjectId` is the
  SHA-256 of a value's `Canonicalizer`-produced canonical bytes
  (`kernel/canonical`), so equal artifacts always share an id.
  `InMemoryObjectStore` is the default; `FileObjectStore` is a real,
  disk-backed alternative -- one file per object, named by its hash, under
  a given directory -- using plain Java serialization
  (`repo/persistence.FilePersistence`) rather than requiring every
  language pack to define its own byte surface just to persist.
- **Patches** (`repo/patches`): a `Patch[D]` wraps a `D` term with
  dependencies, `Provenance` (trust level + author), and a timestamp -- the
  fundamental repository unit is the typed change, not a line diff.
- **Branches** (`repo/branches`): a named, mutable pointer to a list of
  accepted `PatchId`s. `BranchStore` persists its whole branch map to a
  snapshot file when given a directory, otherwise stays in-memory.
- **Merge** (`repo/merge`): generic over `PathedChange[D]`. Two patch sets
  merge cleanly when the paths they touch are disjoint; otherwise every
  overlapping path becomes a `Conflict` (`repo/conflicts`) -- a typed value,
  not a text marker.
- **Rebase** (`repo/rebase`): implements the SS13 shadow-document laws.
  Because a shadow's overlay only ever contains the paths it explicitly
  overrides, replaying it verbatim against a new base already satisfies both
  laws (non-overridden paths inherit from the new base; overridden paths
  keep the shadow's value). `Rebase.rebase` additionally diffs old vs. new
  base and intersects that with the overlay's own paths to flag the "base
  changed underneath an override" conflict from SS13/SS20.
- **Local store** (`repo/local-store`): `LocalRepo[L, D]` composes objects +
  branches + a patch log into one workspace handle. In-memory by default
  (`baseDir = None`); pass a `baseDir` and every part -- objects, branches,
  and the patch log -- becomes durable across restarts. `LocalRepoPersistenceSpec`
  proves this directly: store data in one `LocalRepo` instance, construct a
  brand-new instance pointed at the same directory (simulating a restart),
  and confirm everything is still there.

All of this is exercised end-to-end by the SDS acceptance tests
(`examples/sds/src/test`) and the Acetone tutorial
(`examples/sds/.../tutorial/SdsTutorial.scala`), not just unit-tested in
isolation.

**Not implemented:** the Studio backend itself still constructs its
`SdsWorkspace`/`PkiWorkspace` demo data in-memory each process start rather
than pointing a `LocalRepo` at a persistent directory -- the persistence
layer is real and tested, but not yet wired into the running Studio app.

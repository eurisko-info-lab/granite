# Sharing ledger (this implementation)

`sharing/` implements PROMPT.md SS7's publication/sharing spine.

- **Ledger** (`sharing/ledger`): an in-memory hash chain. Each `Block` commits
  to its index, its predecessor's hash, and a `PublicationEvent` --
  artifact hash, language-pack hash, change hash, branch head, signature,
  and policy certificate. It never stores artifact bodies. `Ledger.isValid`
  recomputes every block's hash and checks the `prevHash` links, giving
  tamper-evidence.
- **Signatures** (`sharing/signatures`): real Ed25519 signing/verification
  via the JDK's built-in provider (`java.security.Signature`, Java 15+) --
  not a stub.
- **Publication** (`sharing/publication`): `Publication.publish` signs a
  payload and appends a block; `Publication.branchFrom` looks up the block a
  `ChainRef` points to.
- **Sync** (`sharing/sync`): patch exchange between two patch lists, reusing
  `repo/merge` to resolve overlaps -- "repos synchronize by exchanging
  semantic patches and resolving typed conflicts" (SS7 step 9) is literally
  `Merge` applied to the non-common patches on each side.
- **Chain refs** (`sharing/chain-refs`): the `ChainRef` value a new local
  repo branches from.

The "Chain sharing" and "Branch from chain" acceptance tests exercise this
against a real `Ledger` and real Ed25519 keys, and the Acetone tutorial
publishes a real signed block and branches from it.

**Not implemented:** any actual multi-party network protocol. This is a
single-process model of the ledger's data structure and API shape, not a
distributed system.

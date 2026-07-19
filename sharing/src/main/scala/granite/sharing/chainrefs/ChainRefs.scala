package granite.sharing.chainrefs

/** A published, addressable reference other users can branch from
  * (PROMPT.md SS7 step 8).
  */
final case class ChainRef(branchHead: String, artifactHash: String, languagePackHash: String, blockIndex: Long)

package granite.sharing.publication

import granite.sharing.ledger.{Ledger, PublicationEvent, Block}
import granite.sharing.signatures.Signatures
import granite.sharing.chainrefs.ChainRef
import java.security.PrivateKey

/** Publishing a branch head or release to the chain, and branching a new
  * local repo from a published reference (PROMPT.md SS7 steps 6-8).
  */
object Publication:
  def publish(
    ledger: Ledger,
    artifactHash: String,
    languagePackHash: String,
    changeHash: String,
    branchHead: String,
    privateKey: PrivateKey,
    policyCertificate: String
  ): ChainRef =
    val payload = s"$artifactHash|$languagePackHash|$changeHash|$branchHead".getBytes("UTF-8")
    val sig = Signatures.sign(privateKey, payload)
    val event = PublicationEvent(artifactHash, languagePackHash, changeHash, branchHead, sig.base64, policyCertificate)
    val block = ledger.append(event)
    ChainRef(branchHead, artifactHash, languagePackHash, block.index)

  def branchFrom(ledger: Ledger, ref: ChainRef): Option[Block] =
    ledger.chain.find(_.index == ref.blockIndex)

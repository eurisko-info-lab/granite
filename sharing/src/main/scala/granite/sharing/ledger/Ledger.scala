package granite.sharing.ledger

import granite.kernel.canonical.Hasher
import java.time.Instant

/** The ledger does not store artifact bodies -- only publication events:
  * hashes, signatures, and policy certificates (PROMPT.md SS7). It is
  * blockchain-like: a hash chain where each block commits to its
  * predecessor, giving tamper-evident publication history.
  */
final case class PublicationEvent(
  artifactHash: String,
  languagePackHash: String,
  changeHash: String,
  branchHead: String,
  signature: String,
  policyCertificate: String,
  dependsOn: List[String] = Nil
)

final case class Block(index: Long, prevHash: String, event: PublicationEvent, at: Instant):
  def hash: String = Hasher.sha256(
    s"$index|$prevHash|${event.artifactHash}|${event.languagePackHash}|${event.changeHash}|${event.branchHead}|${event.signature}|$at"
      .getBytes("UTF-8")
  )

final class Ledger:
  private var blocks: Vector[Block] = Vector.empty

  def genesisHash: String = "0" * 64

  def append(event: PublicationEvent): Block =
    val prev = blocks.lastOption.map(_.hash).getOrElse(genesisHash)
    val block = Block(blocks.length.toLong, prev, event, Instant.now())
    blocks = blocks :+ block
    block

  def chain: Vector[Block] = blocks

  /** Tamper-evident: recomputing every block's hash must reproduce the
    * recorded chain of prevHash links. */
  def isValid: Boolean =
    blocks.indices.forall { i =>
      val expectedPrev = if i == 0 then genesisHash else blocks(i - 1).hash
      blocks(i).prevHash == expectedPrev
    }

  def branchHeads: Map[String, Block] =
    blocks.groupBy(_.event.branchHead).view.mapValues(_.last).toMap

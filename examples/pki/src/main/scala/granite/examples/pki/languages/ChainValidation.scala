package granite.examples.pki.languages

import granite.kernel.judgments.{Judgment, JudgmentResult, Severity}
import granite.sharing.signatures.{Signatures, SignatureBytes}
import java.time.Instant

/** J(PKI): validates every certificate's full chain of trust up to a
  * self-signed root, using real Ed25519 signature verification (reusing
  * sharing/signatures -- the same code that signs sharing-ledger
  * publications). A certificate is valid only if:
  *
  *   - it is not expired (notBefore <= now <= notAfter)
  *   - it is not revoked
  *   - its signature actually verifies against its issuer's public key
  *     (or its own key, if self-signed)
  *   - every non-root issuer in the chain has CertSign key usage
  *   - the chain terminates at a known self-signed trust anchor within a
  *     bounded number of hops (protects against issuer cycles)
  */
object ChainValidationJudgment extends Judgment[Registry]:
  val name = "chain-validation"
  private val maxChainDepth = 16

  def check(registry: Registry): List[JudgmentResult] =
    check(registry, Instant.now())

  def check(registry: Registry, now: Instant): List[JudgmentResult] =
    registry.certificates.keys.toList.sorted.flatMap(serial => validateChain(registry, serial, now))

  def validateChain(registry: Registry, serial: String, now: Instant): List[JudgmentResult] =
    val path = s"/certificate/$serial"

    def fail(msg: String): List[JudgmentResult] = List(JudgmentResult(path, Severity.Error, msg))

    def loop(currentSerial: String, requireCertSign: Boolean, visited: Set[String], depth: Int): List[JudgmentResult] =
      if depth > maxChainDepth then fail(s"issuer chain exceeds $maxChainDepth hops (likely a cycle) at $currentSerial")
      else if visited.contains(currentSerial) then fail(s"issuer cycle detected at $currentSerial")
      else registry.certificates.get(currentSerial) match
        case None => fail(s"issuer certificate not found: $currentSerial")
        case Some(cert) =>
          val expiry =
            if now.isBefore(cert.notBefore) then fail(s"$currentSerial is not yet valid (notBefore=${cert.notBefore})")
            else if now.isAfter(cert.notAfter) then fail(s"$currentSerial has expired (notAfter=${cert.notAfter})")
            else Nil
          val revocation =
            if registry.revocations.contains(currentSerial) then fail(s"$currentSerial is revoked") else Nil
          val usage =
            if requireCertSign && !cert.keyUsage.contains(KeyUsage.CertSign) then
              fail(s"$currentSerial signed a certificate but lacks CertSign key usage")
            else Nil

          cert.issuerSerial match
            case None =>
              // Self-signed trust anchor: verify it signed itself.
              val signatureOk = verify(cert, cert)
              expiry ++ revocation ++ usage ++ (if signatureOk then Nil else fail(s"$currentSerial self-signature does not verify"))
            case Some(issuerSerial) =>
              registry.certificates.get(issuerSerial) match
                case None => expiry ++ revocation ++ usage ++ fail(s"issuer not found: $issuerSerial")
                case Some(issuer) =>
                  val signatureOk = verify(cert, issuer)
                  val sigResult = if signatureOk then Nil else fail(s"$currentSerial signature does not verify against issuer $issuerSerial")
                  expiry ++ revocation ++ usage ++ sigResult ++ loop(issuerSerial, requireCertSign = true, visited + currentSerial, depth + 1)

    loop(serial, requireCertSign = false, Set.empty, 0)

  private def verify(cert: Certificate, signer: Certificate): Boolean =
    try
      val pub = Certificate.decodePublicKey(signer)
      Signatures.verify(pub, Certificate.tbsBytes(cert), SignatureBytes(cert.signature))
    catch case _: Exception => false

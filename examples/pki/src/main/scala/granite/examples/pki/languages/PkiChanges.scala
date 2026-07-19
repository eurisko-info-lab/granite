package granite.examples.pki.languages

import java.time.Instant

/** PKI-Changes: the free changes language DPKI. */
sealed trait PkiChange
final case class IssueCertificate(cert: Certificate) extends PkiChange
final case class RevokeCertificate(serial: String, reason: String, at: Instant) extends PkiChange

final case class PkiChangeSet(changes: List[PkiChange]):
  def :+(c: PkiChange): PkiChangeSet = PkiChangeSet(changes :+ c)

object PkiChangeSet:
  def empty: PkiChangeSet = PkiChangeSet(Nil)
  def one(c: PkiChange): PkiChangeSet = PkiChangeSet(List(c))

object PkiInterpreter:
  def applyOne(registry: Registry, change: PkiChange): Either[PkiError, Registry] = change match
    case IssueCertificate(cert) =>
      if registry.certificates.contains(cert.serialNumber) then Left(PkiError.DuplicateSerial(cert.serialNumber))
      else Right(registry.copy(certificates = registry.certificates + (cert.serialNumber -> cert)))

    case RevokeCertificate(serial, reason, at) =>
      if !registry.certificates.contains(serial) then Left(PkiError.NoSuchCertificate(serial))
      else Right(registry.copy(revocations = registry.revocations + (serial -> RevocationEntry(serial, at, reason))))

  def apply(registry: Registry, changes: PkiChangeSet): Either[PkiError, Registry] =
    changes.changes.foldLeft[Either[PkiError, Registry]](Right(registry))((acc, c) => acc.flatMap(applyOne(_, c)))

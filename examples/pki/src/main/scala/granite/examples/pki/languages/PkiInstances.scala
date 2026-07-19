package granite.examples.pki.languages

import granite.kernel.changes.{ChangeAlgebra, PathedChange}
import granite.kernel.canonical.Canonicalizer
import java.nio.charset.StandardCharsets

private def pathOf(c: PkiChange): String = c match
  case IssueCertificate(cert)      => s"/certificate/${cert.serialNumber}"
  case RevokeCertificate(serial, _, _) => s"/certificate/$serial/revocation"

private def pathsOf(cs: PkiChangeSet): Set[String] = cs.changes.map(pathOf).toSet

given pkiChangeAlgebra: ChangeAlgebra[Registry, PkiChangeSet] with
  def empty: PkiChangeSet = PkiChangeSet.empty

  def apply(l: Registry, d: PkiChangeSet): Either[String, Registry] =
    PkiInterpreter.apply(l, d).left.map(_.toString)

  def compose(a: PkiChangeSet, b: PkiChangeSet): PkiChangeSet = PkiChangeSet(a.changes ++ b.changes)

  def diff(before: Registry, after: Registry): PkiChangeSet =
    val issued = after.certificates.toList.collect {
      case (serial, cert) if !before.certificates.contains(serial) => IssueCertificate(cert)
    }
    val revoked = after.revocations.toList.collect {
      case (serial, rev) if !before.revocations.contains(serial) => RevokeCertificate(serial, rev.reason, rev.revokedAt)
    }
    PkiChangeSet(issued ++ revoked)

  def isIndependent(a: PkiChangeSet, b: PkiChangeSet): Boolean =
    pathsOf(a).intersect(pathsOf(b)).isEmpty

given pkiPathedChange: PathedChange[PkiChangeSet] with
  def pathsTouched(d: PkiChangeSet): Set[String] = pathsOf(d)

given pkiCanonicalizer: Canonicalizer[Registry] with
  def canonicalBytes(a: Registry): Array[Byte] =
    val sb = new StringBuilder
    for (serial, cert) <- a.certificates.toList.sortBy(_._1) do
      sb.append(s"[$serial]").append(cert).append(';')
    for (serial, rev) <- a.revocations.toList.sortBy(_._1) do
      sb.append(s"[revoked:$serial]").append(rev).append(';')
    sb.toString.getBytes(StandardCharsets.UTF_8)

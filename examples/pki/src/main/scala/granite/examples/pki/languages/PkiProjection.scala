package granite.examples.pki.languages

import granite.kernel.projections.{Projection, ObjectView, FieldView, OperationView}

/** V(PKI): the same "ask the language" doctrine as SdsProjection, over the
  * PKI Registry instead of an SDS Substance -- proof that GRANITE Studio's
  * generic panels aren't SDS-specific.
  */
object PkiProjection extends Projection[Registry]:
  private val certPath = """^/certificate/(.+)$""".r

  def view(registry: Registry, path: String): Option[ObjectView] =
    path match
      case "" | "/" =>
        Some(ObjectView(
          kind = "Registry",
          label = s"PKI Registry (${registry.certificates.size} certificates)",
          children = registry.certificates.keys.toList.sorted.map(s => s"/certificate/$s"),
          fields = List(FieldView("certificateCount", "/certificateCount", registry.certificates.size.toString, editable = false)),
          operations = List(OperationView("IssueCertificate", "Issue a new certificate"))
        ))
      case certPath(serial) =>
        registry.certificates.get(serial).map { cert =>
          val revoked = registry.revocations.get(serial)
          ObjectView(
            kind = "Certificate",
            label = s"${cert.subject.commonName} (#$serial)",
            children = Nil,
            fields = List(
              FieldView("commonName", s"$path/commonName", cert.subject.commonName, editable = false),
              FieldView("organization", s"$path/organization", cert.subject.organization, editable = false),
              FieldView("issuer", s"$path/issuer", cert.issuerSerial.getOrElse("self-signed (trust anchor)"), editable = false),
              FieldView("notBefore", s"$path/notBefore", cert.notBefore.toString, editable = false),
              FieldView("notAfter", s"$path/notAfter", cert.notAfter.toString, editable = false),
              FieldView("keyUsage", s"$path/keyUsage", cert.keyUsage.mkString(", "), editable = false),
              FieldView("revoked", s"$path/revoked", revoked.map(r => s"yes (${r.reason})").getOrElse("no"), editable = false)
            ),
            operations = List(OperationView("RevokeCertificate", "Revoke this certificate"))
          )
        }
      case _ => None

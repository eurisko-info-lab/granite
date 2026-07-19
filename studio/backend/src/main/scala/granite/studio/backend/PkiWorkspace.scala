package granite.studio.backend

import granite.examples.pki.languages.*
import granite.examples.pki.authorities.DemoPki
import java.time.Instant

/** The PKI workspace GRANITE Studio's explorer shows: a single Registry
  * artifact (analogous to Workspace.scala for SDS), pre-populated with a
  * demo root -> intermediate -> leaf hierarchy. Unlike SDS's several
  * independent substances, a PKI registry's "children" are its
  * certificates, navigated the same way SDS navigates into sections.
  */
object PkiWorkspace:
  private val now = Instant.now()
  val hierarchy: DemoPki.Hierarchy = DemoPki.demoHierarchy(now)

  val registry: Registry = List(hierarchy.root, hierarchy.intermediate, hierarchy.server, hierarchy.regulatorPortal, hierarchy.regulatorEncryption)
    .map(_.certificate)
    .foldLeft(Registry())((reg, cert) => PkiInterpreter.applyOne(reg, IssueCertificate(cert)).toOption.get)

  val items: Map[String, Registry] = Map("registry" -> registry)

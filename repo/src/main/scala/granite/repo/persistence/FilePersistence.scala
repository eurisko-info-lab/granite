package granite.repo.persistence

import java.io.{ByteArrayInputStream, ByteArrayOutputStream, ObjectInputStream, ObjectOutputStream}

/** Generic Java-serialization-based disk persistence, shared by
  * repo/objects (FileObjectStore), repo/branches (BranchStore), and
  * repo/local-store's patch log. Scala case classes and enum cases
  * composed of standard serializable types (String, List, Map, Instant,
  * ...) are already java.io.Serializable with no extra code required --
  * this is a deliberately generic, language-pack-agnostic mechanism, not
  * something each language pack has to opt into.
  */
object FilePersistence:
  def serialize[A](a: A): Array[Byte] =
    val baos = new ByteArrayOutputStream()
    val oos = new ObjectOutputStream(baos)
    try oos.writeObject(a)
    finally oos.close()
    baos.toByteArray

  def deserialize[A](bytes: Array[Byte]): A =
    // Resolve classes via the current thread's context classloader rather
    // than ObjectInputStream's default lookup: under some layered
    // classloader setups (e.g. sbt's per-test-run class loader), the
    // default lookup can fail to find perfectly ordinary project classes
    // even though they're on the classpath.
    val ois = new ObjectInputStream(new ByteArrayInputStream(bytes)):
      override protected def resolveClass(desc: java.io.ObjectStreamClass): Class[?] =
        try Class.forName(desc.getName, false, Thread.currentThread().getContextClassLoader)
        catch case _: ClassNotFoundException => super.resolveClass(desc)
    try ois.readObject().asInstanceOf[A]
    finally ois.close()

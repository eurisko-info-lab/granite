package granite.repo.objects

import granite.kernel.canonical.{Canonicalizer, Hasher}
import granite.repo.persistence.FilePersistence
import java.nio.file.{Files, Path}

/** Immutable, content-addressed objects (PROMPT.md SS6): the id of an object
  * is the hash of its canonical bytes, so equal artifacts always share
  * storage and unequal ones never collide.
  */
final case class ObjectId(hash: String) extends AnyVal

trait ObjectStore[A]:
  def put(a: A)(using Canonicalizer[A]): ObjectId
  def get(id: ObjectId): Option[A]

final class InMemoryObjectStore[A] extends ObjectStore[A]:
  private val store = scala.collection.mutable.Map.empty[ObjectId, A]

  def put(a: A)(using c: Canonicalizer[A]): ObjectId =
    val id = ObjectId(Hasher.hashOf(a))
    store.update(id, a)
    id

  def get(id: ObjectId): Option[A] = store.get(id)

  def all: List[(ObjectId, A)] = store.toList

/** A durable, content-addressed object store: one file per object, named by
  * its hash, under `baseDir`. Objects are immutable and content-addressed,
  * so a write is a no-op if the file already exists. Uses plain Java
  * serialization (FilePersistence) rather than requiring every language
  * pack to define its own byte surface just to persist -- that stays a
  * separate, opt-in concern (see examples/sds/surfaces for a real one).
  */
final class FileObjectStore[A](baseDir: Path) extends ObjectStore[A]:
  Files.createDirectories(baseDir)

  def put(a: A)(using c: Canonicalizer[A]): ObjectId =
    val id = ObjectId(Hasher.hashOf(a))
    val path = fileFor(id)
    if !Files.exists(path) then Files.write(path, FilePersistence.serialize(a))
    id

  def get(id: ObjectId): Option[A] =
    val path = fileFor(id)
    if Files.exists(path) then Some(FilePersistence.deserialize[A](Files.readAllBytes(path))) else None

  def all: List[(ObjectId, A)] =
    import scala.jdk.CollectionConverters.*
    if !Files.exists(baseDir) then Nil
    else
      val stream = Files.list(baseDir)
      try
        stream.iterator().asScala.toList
          .filter(Files.isRegularFile(_))
          .map(p => ObjectId(p.getFileName.toString) -> FilePersistence.deserialize[A](Files.readAllBytes(p)))
      finally stream.close()

  private def fileFor(id: ObjectId): Path = baseDir.resolve(id.hash)

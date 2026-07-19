package granite.kernel.meta

import granite.kernel.grammar.{Surface, SurfaceKind}
import granite.kernel.grammar.engine.{Parser as EngineParser, Printer as EnginePrinter}
import java.nio.charset.StandardCharsets

/** G1 itself: a real Surface[LanguageDef], parsing and printing any
  * LanguageDef value -- M1 (MetaSelfDescription.m1) included, but not
  * limited to it (see MetaBootstrapSpec, which round-trips an unrelated
  * hand-written SDS LanguageDef through this same surface).
  */
object MetaTextSurface extends Surface[LanguageDef]:
  val kind: SurfaceKind = SurfaceKind.Authoring

  def parse(bytes: Array[Byte]): Either[String, LanguageDef] =
    val text = new String(bytes, StandardCharsets.UTF_8)
    EngineParser.parse(MetaGrammar.grammar, text).flatMap(MetaElaborator.elaborateLanguageDef)

  def print(a: LanguageDef): Array[Byte] =
    EnginePrinter.print(MetaGrammar.printTable, MetaReifier.reifyLanguageDef(a)).getBytes(StandardCharsets.UTF_8)

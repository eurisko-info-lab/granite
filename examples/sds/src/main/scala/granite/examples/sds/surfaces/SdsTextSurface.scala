package granite.examples.sds.surfaces

import granite.kernel.grammar.{Surface, SurfaceKind}
import granite.kernel.grammar.engine.{Parser as EngineParser, Printer as EnginePrinter}
import granite.examples.sds.languages.Substance
import java.nio.charset.StandardCharsets

/** SDS_Text_UTF8 (PROMPT.md SS17): the real canonical SDS textual surface,
  * an authoring surface that actually parses bytes into a Substance and
  * prints a Substance back to bytes -- not just a Scala value construction.
  * The grammar itself lives in SdsGrammar (data); the generic engine
  * (kernel/grammar/engine) does the parsing/printing; SdsElaborator/
  * SdsReifier translate to/from the typed domain.
  */
object SdsTextSurface extends Surface[Substance]:
  val kind: SurfaceKind = SurfaceKind.Authoring

  def parse(bytes: Array[Byte]): Either[String, Substance] =
    val text = new String(bytes, StandardCharsets.UTF_8)
    EngineParser.parse(SdsGrammar.substanceGrammar, text).flatMap(SdsElaborator.elaborateSubstance)

  def print(a: Substance): Array[Byte] =
    EnginePrinter.print(SdsGrammar.printTable, SdsReifier.reifySubstance(a)).getBytes(StandardCharsets.UTF_8)

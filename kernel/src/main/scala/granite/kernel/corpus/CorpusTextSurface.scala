package granite.kernel.corpus

import granite.kernel.grammar.{Surface, SurfaceKind}
import granite.kernel.grammar.engine.{Parser as EngineParser, Printer as EnginePrinter}
import java.nio.charset.StandardCharsets

/** The G(corpus) surface: parses/prints `.corpus` resource files through
  * the shared generic grammar engine, exactly mirroring how
  * `MetaTextSurface`/`SdsTextSurface` wire their own grammars together.
  * Callers like `PhraseCorpus`/`FieldLabels` go through this instead of
  * hand-rolled `line.split("\t")` parsing.
  */
object CorpusTextSurface extends Surface[CorpusTable]:
  val kind: SurfaceKind = SurfaceKind.Authoring

  def parse(bytes: Array[Byte]): Either[String, CorpusTable] =
    val text = new String(bytes, StandardCharsets.UTF_8)
    EngineParser.parse(CorpusGrammar.grammar, text).flatMap(CorpusElaborator.elaborate)

  def print(a: CorpusTable): Array[Byte] =
    EnginePrinter.print(CorpusGrammar.printTable, CorpusReifier.reify(a)).getBytes(StandardCharsets.UTF_8)

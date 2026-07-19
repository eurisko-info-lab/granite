package granite.examples.law.languages

/** Law/Core object language (PROMPT.md SS11-style: a third, independent
  * application of the same generic kernel/repo/sharing layers PKI and SDS
  * already prove out). A statute is not a document -- it is a set of
  * numbered sections, each with its own text, exactly the granularity real
  * amendments/repeals operate at.
  *
  * `text` is deliberately a single string, not SDS's `TextField`/locale map
  * -- multi-language translated content is already proven out by SDS's
  * `PhraseCorpus`/`FieldLabels`; this pack's whole reason to exist is the
  * *temporal* dimension (point-in-time reconstruction), so it stays as
  * narrow as PKI's `Registry` rather than re-demonstrating translation.
  */
final case class StatuteSection(number: String, heading: String, text: String)

final case class Statute(name: String, sections: Map[String, StatuteSection] = Map.empty)

enum LawError:
  case NoSuchSection(number: String)
  case SectionAlreadyExists(number: String)

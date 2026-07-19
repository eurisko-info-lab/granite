package granite.kernel.corpus

/** A translation-corpus row: some key (a phrase code, a field name, ...)
  * translated into one locale. `locale` is a raw string here -- this
  * package is generic over whatever locale-code convention a caller uses,
  * not tied to any one language pack's `Locale` enum.
  */
final case class CorpusRow(key: String, locale: String, text: String)

/** A whole translation corpus: a version tag (so a caller can trace which
  * revision of the data produced a given render/label, exactly like
  * `PhraseCorpus.corpusVersion` already did) plus its rows.
  */
final case class CorpusTable(version: String, rows: List[CorpusRow])

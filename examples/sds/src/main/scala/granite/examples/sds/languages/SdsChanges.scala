package granite.examples.sds.languages

/** SDS-Changes: the free changes language DSDS (PROMPT.md SS5, SS14b). */
sealed trait SdsChange
final case class SetField(section: Int, field: String, value: SdsField) extends SdsChange
final case class AddSection(section: Section) extends SdsChange
final case class RemoveSection(number: Int) extends SdsChange
final case class AddSentence(section: Int, phraseCode: String) extends SdsChange
final case class OverridePath(section: Int, field: String, value: SdsField) extends SdsChange

final case class SdsChangeSet(changes: List[SdsChange]):
  def :+(c: SdsChange): SdsChangeSet = SdsChangeSet(changes :+ c)

object SdsChangeSet:
  def empty: SdsChangeSet = SdsChangeSet(Nil)
  def one(c: SdsChange): SdsChangeSet = SdsChangeSet(List(c))

object SdsInterpreter:
  def applyOne(doc: Substance, change: SdsChange): Either[SdsError, Substance] = change match
    case SetField(sec, field, value)     => setField(doc, sec, field, value)
    case OverridePath(sec, field, value) => setField(doc, sec, field, value)
    case AddSection(section)             => Right(doc.copy(sections = doc.sections + (section.number -> section)))
    case RemoveSection(number) =>
      if !doc.sections.contains(number) then Left(SdsError.NoSuchSection(number))
      else Right(doc.copy(sections = doc.sections - number))
    case AddSentence(sec, phrase) =>
      doc.sections.get(sec) match
        case None => Left(SdsError.NoSuchSection(sec))
        case Some(s) => Right(doc.copy(sections = doc.sections + (sec -> s.copy(sentences = s.sentences :+ phrase))))

  private def setField(doc: Substance, sec: Int, field: String, value: SdsField): Either[SdsError, Substance] =
    doc.sections.get(sec) match
      case None => Left(SdsError.NoSuchSection(sec))
      case Some(s) => Right(doc.copy(sections = doc.sections + (sec -> s.copy(fields = s.fields + (field -> value)))))

  // applyL : L -> DL -> Result L
  def apply(doc: Substance, changes: SdsChangeSet): Either[SdsError, Substance] =
    changes.changes.foldLeft[Either[SdsError, Substance]](Right(doc))((acc, c) => acc.flatMap(applyOne(_, c)))

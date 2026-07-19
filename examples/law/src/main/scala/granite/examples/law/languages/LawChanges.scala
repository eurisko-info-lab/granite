package granite.examples.law.languages

/** Law-Changes: the free changes language DLaw -- the three things a real
  * legislative amendment does to a statute: enact a brand-new section,
  * amend an existing one's text, or repeal one outright. No "edit the
  * heading" or other finer-grained op: real amending acts operate at
  * exactly this section granularity ("Section 5 is amended to read...").
  */
sealed trait LawChange
final case class EnactSection(section: StatuteSection) extends LawChange
final case class AmendSection(number: String, newText: String) extends LawChange
final case class RepealSection(number: String) extends LawChange

final case class LawChangeSet(changes: List[LawChange]):
  def :+(c: LawChange): LawChangeSet = LawChangeSet(changes :+ c)

object LawChangeSet:
  def empty: LawChangeSet = LawChangeSet(Nil)
  def one(c: LawChange): LawChangeSet = LawChangeSet(List(c))

object LawInterpreter:
  def applyOne(statute: Statute, change: LawChange): Either[LawError, Statute] = change match
    case EnactSection(section) =>
      if statute.sections.contains(section.number) then Left(LawError.SectionAlreadyExists(section.number))
      else Right(statute.copy(sections = statute.sections + (section.number -> section)))

    case AmendSection(number, newText) =>
      statute.sections.get(number) match
        case None    => Left(LawError.NoSuchSection(number))
        case Some(s) => Right(statute.copy(sections = statute.sections + (number -> s.copy(text = newText))))

    case RepealSection(number) =>
      if !statute.sections.contains(number) then Left(LawError.NoSuchSection(number))
      else Right(statute.copy(sections = statute.sections - number))

  def apply(statute: Statute, changes: LawChangeSet): Either[LawError, Statute] =
    changes.changes.foldLeft[Either[LawError, Statute]](Right(statute))((acc, c) => acc.flatMap(applyOne(_, c)))

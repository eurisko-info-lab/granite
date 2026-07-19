package granite.examples.sds.composition

import granite.examples.sds.languages.*

/** Derives a mixture's SDS from the SDS data of its own ingredients --
  * "composing the SDS of the parts of a composition." Classification and
  * hazard sentences are always computed from the real, exact composition
  * (the kernel-checked semantic truth), even when individual ingredients
  * are marked confidential for public disclosure -- redaction happens only
  * at render time (see render.SdsRenderer and languages.Audience).
  */
object MixtureCompositor:
  /** Generic concentration cutoff below which an ingredient's own hazards
    * are not carried into the mixture's classification -- a simplified
    * stand-in for GHS's per-hazard-class cutoff/concentration-limit tables.
    */
  val hazardCutoffPercent: Double = 1.0

  def compose(
    name: String,
    identity: Identity,
    regime: String,
    composition: Composition,
    extraSections: Map[Int, Section] = Map.empty
  ): Substance =
    val contributing = composition.ingredients.filter(_.share.exactPercent >= hazardCutoffPercent)

    val hazards    = contributing.flatMap(_.substance.classification.hazards).distinct
    val pictograms = contributing.flatMap(_.substance.classification.pictograms).distinct
    val signalWord =
      if contributing.exists(_.substance.classification.signalWord == SignalWord.Danger) then SignalWord.Danger
      else SignalWord.Warning

    val section1 = Section(1, "Identification", Map(
      "productName" -> TextField(Map(Locale.En -> name))
    ))
    val section2 = Section(2, "Hazards", Map.empty, sentences = hazards)
    val section3 = Section(3, "Composition", Map(
      "ingredients" -> CompositionField(composition)
    ))

    Substance(
      name = name,
      identity = identity,
      classification = Classification(regime, signalWord, pictograms, hazards),
      sections = Map(1 -> section1, 2 -> section2, 3 -> section3) ++ extraSections,
      composition = Some(composition)
    )

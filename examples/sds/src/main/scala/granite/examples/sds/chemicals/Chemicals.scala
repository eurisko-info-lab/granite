package granite.examples.sds.chemicals

import granite.examples.sds.languages.*

/** Acetone is the spine of the tutorial (PROMPT.md SS12); a few secondary
  * chemicals round out the corpus.
  */
object Acetone:
  private def tf(en: String, fr: String): TextField = TextField(Map(Locale.En -> en, Locale.Fr -> fr))

  /** All 16 mandatory SDS sections (REACH Annex II / GHS), genuinely
    * populated -- Acetone is the tutorial's spine (PROMPT.md SS12), so it's
    * the one substance brought to full real-document depth; the other
    * example chemicals stay the lighter secondary substances they're
    * documented to be. Section 16 explicitly flags this as demo/example
    * data, not real regulatory content, since Acetone is a real substance
    * and this document's shape otherwise reads like a genuine SDS.
    */
  def pure: Substance = Substance(
    name = "Acetone",
    identity = Identity(cas = "67-64-1", ec = "200-662-2", formula = "C3H6O", iupac = "propan-2-one"),
    classification = Classification(
      regime = "EU_CLP",
      signalWord = SignalWord.Danger,
      pictograms = List("GHS02", "GHS07"),
      hazards = List("H225", "H319", "H336")
    ),
    sections = Map(
      1 -> Section(1, "Identification", Map(
        "productName"     -> tf("Acetone", "Acetone"),
        "synonyms"        -> tf("2-Propanone", "2-Propanone"),
        "recommendedUse"  -> tf(
          "Laboratory reagent; solvent for coatings, adhesives, and cleaning.",
          "Reactif de laboratoire ; solvant pour peintures, adhesifs et nettoyage."
        ),
        "usesAdvisedAgainst" -> tf(
          "Food, drug, pesticide, or biocidal product use.",
          "Usage alimentaire, pharmaceutique, pesticide ou biocide."
        ),
        "supplierName"    -> tf(
          "GRANITE Chemicals Demo Ltd. (fictional, for demonstration only)",
          "GRANITE Chemicals Demo Ltd. (fictif, a des fins de demonstration uniquement)"
        ),
        "emergencyPhone"  -> tf("+32 000 000 000 (demo number)", "+32 000 000 000 (numero fictif)")
      )),
      2 -> Section(2, "Hazards", Map(
        "classificationSummary" -> tf(
          "Flammable liquid Category 2; Serious eye damage/eye irritation Category 2; Specific target organ toxicity, single exposure (STOT SE), Category 3 (central nervous system) -- Regulation (EC) No 1272/2008",
          "Liquide inflammable categorie 2 ; Lesions oculaires graves/irritation oculaire categorie 2 ; Toxicite specifique pour certains organes cibles, exposition unique (STOT SE), categorie 3 (systeme nerveux central) -- Reglement (CE) n. 1272/2008"
        ),
        "hazardsNotOtherwiseClassified" -> tf(
          "Repeated exposure may cause skin dryness or cracking.",
          "Une exposition repetee peut provoquer une secheresse ou des gercures cutanees."
        )
      ), sentences = List("H225", "H319", "H336", "P210")),
      3 -> Section(3, "Composition", Map(
        "componentName" -> tf("Acetone", "Acetone"),
        "concentration" -> QuantityField(Percentage(99.5))
      )),
      4 -> Section(4, "FirstAid", Map(
        "generalAdvice" -> tf("If symptoms persist, call a physician.", "Si les symptomes persistent, contacter un medecin."),
        "inhalation" -> tf(
          "Remove to fresh air. If breathing is difficult, give oxygen. Get medical attention if symptoms persist.",
          "Transporter la victime a l'air libre. En cas de difficulte respiratoire, administrer de l'oxygene. Consulter un medecin si les symptomes persistent."
        ),
        "skinContact" -> tf(
          "Wash off with soap and plenty of water. Remove contaminated clothing.",
          "Laver a l'eau et au savon en abondance. Enlever les vetements contamines."
        ),
        "eyeContact" -> tf(
          "Rinse cautiously with water for several minutes. Remove contact lenses if present. Get medical attention if irritation persists.",
          "Rincer avec precaution a l'eau pendant plusieurs minutes. Enlever les lentilles de contact si la victime en porte. Consulter un medecin si l'irritation persiste."
        ),
        "ingestion" -> tf(
          "Rinse mouth. Do NOT induce vomiting. Get medical attention if symptoms occur.",
          "Rincer la bouche. NE PAS faire vomir. Consulter un medecin en cas de malaise."
        ),
        "symptomsAndEffects" -> tf(
          "Symptoms of overexposure may include headache, dizziness, tiredness, nausea, and vomiting; high vapor concentrations may cause pulmonary edema.",
          "Les symptomes d'une surexposition peuvent inclure maux de tete, vertiges, fatigue, nausees et vomissements ; de fortes concentrations de vapeur peuvent provoquer un oedeme pulmonaire."
        ),
        "notesToPhysician" -> tf("Treat symptomatically.", "Traiter de maniere symptomatique.")
      )),
      5 -> Section(5, "FirefightingMeasures", Map(
        "extinguishingMedia" -> tf(
          "Water spray, alcohol-resistant foam, dry chemical, or carbon dioxide.",
          "Pulverisation d'eau, mousse resistant a l'alcool, poudre chimique ou dioxyde de carbone."
        ),
        "unsuitableExtinguishingMedia" -> tf(
          "Water may be ineffective as the primary extinguishing agent.",
          "L'eau peut etre inefficace comme agent extincteur principal."
        ),
        "specialHazards" -> tf(
          "Vapours may form explosive mixtures with air and can travel to an ignition source and flash back. Containers may rupture when heated.",
          "Les vapeurs peuvent former des melanges explosifs avec l'air et atteindre une source d'inflammation. Les recipients peuvent eclater sous l'effet de la chaleur."
        ),
        "hazardousCombustionProducts" -> tf(
          "Carbon monoxide, carbon dioxide, formaldehyde, methanol.",
          "Monoxyde de carbone, dioxyde de carbone, formaldehyde, methanol."
        ),
        "firefighterProtection" -> tf(
          "As in any fire, wear self-contained breathing apparatus (SCBA) and full protective gear.",
          "Comme pour tout incendie, porter un appareil respiratoire autonome (ARI) et un equipement de protection complet."
        ),
        "nfpaRating" -> tf("NFPA 704: Health 2, Flammability 3, Instability 0.", "NFPA 704 : Sante 2, Inflammabilite 3, Instabilite 0.")
      )),
      6 -> Section(6, "AccidentalRelease", Map(
        "personalPrecautions" -> tf(
          "Remove all sources of ignition. Ventilate the area. Wear appropriate personal protective equipment.",
          "Eliminer toute source d'inflammation. Ventiler la zone. Porter un equipement de protection individuelle approprie."
        ),
        "environmentalPrecautions" -> tf(
          "Should not be released into the environment; prevent entry into drains and waterways.",
          "Ne doit pas etre rejete dans l'environnement ; empecher toute penetration dans les egouts et les cours d'eau."
        ),
        "cleanupMethods" -> tf(
          "Contain the spill, soak up with inert absorbent material, and dispose of as hazardous waste.",
          "Contenir le deversement, absorber avec un materiau inerte et eliminer comme dechet dangereux."
        )
      )),
      7 -> Section(7, "HandlingAndStorage", Map(
        "handling" -> tf(
          "Avoid contact with skin and eyes. Use only in well-ventilated areas. Keep away from heat and open flames.",
          "Eviter le contact avec la peau et les yeux. Utiliser uniquement dans des zones bien ventilees. Tenir a l'ecart de la chaleur et des flammes nues."
        ),
        "storage" -> tf(
          "Store in a cool, well-ventilated place away from ignition sources. Keep container tightly closed.",
          "Stocker dans un endroit frais et bien ventile, a l'ecart des sources d'inflammation. Maintenir le recipient bien ferme."
        ),
        "storageIncompatibilities" -> tf(
          "Incompatible with strong oxidizing agents, strong reducing agents, strong bases, peroxides, halogenated compounds, alkali metals, and amines.",
          "Incompatible avec les oxydants forts, les reducteurs forts, les bases fortes, les peroxydes, les composes halogenes, les metaux alcalins et les amines."
        )
      )),
      8 -> Section(8, "ExposureControls", Map(
        "occupationalExposureLimit" -> tf(
          "ACGIH TWA 250 ppm / STEL 500 ppm; OSHA PEL TWA 1000 ppm; NIOSH IDLH 2500 ppm; EU indicative OELV 500 ppm (1210 mg/m3), 8-hour TWA.",
          "ACGIH VME 250 ppm / VLCT 500 ppm ; OSHA PEL VME 1000 ppm ; NIOSH IDLH 2500 ppm ; VLEP indicative UE 500 ppm (1210 mg/m3), 8 heures."
        ),
        "engineeringControls" -> tf(
          "Ensure adequate ventilation, especially in confined areas; use explosion-proof electrical/ventilating/lighting equipment; keep eyewash stations and safety showers nearby.",
          "Assurer une ventilation adequate, en particulier dans les espaces confines ; utiliser un materiel electrique/de ventilation/d'eclairage antideflagrant ; prevoir des douches oculaires et de securite a proximite."
        ),
        "eyeProtection" -> tf(
          "Wear chemical safety goggles or protective eyeglasses (e.g. EN166).",
          "Porter des lunettes de securite chimique ou des lunettes de protection (par ex. EN166)."
        ),
        "skinProtection" -> tf(
          "Wear appropriate protective gloves and clothing to prevent skin exposure.",
          "Porter des gants et des vetements de protection appropries pour prevenir l'exposition cutanee."
        ),
        "respiratoryProtection" -> tf(
          "Use a NIOSH/MSHA- or EN 149-approved respirator (organic vapor, type AX) if exposure limits are exceeded.",
          "Utiliser un appareil respiratoire homologue NIOSH/MSHA ou EN 149 (vapeurs organiques, type AX) si les limites d'exposition sont depassees."
        ),
        "personalProtectiveEquipment" -> tf(
          "Wear protective gloves, eye protection, and use explosion-proof ventilation. Chemical safety goggles recommended.",
          "Porter des gants de protection, une protection oculaire et utiliser une ventilation antideflagrante. Lunettes de securite chimique recommandees."
        )
      )),
      9 -> Section(9, "PhysicalProperties", Map(
        "appearance"      -> tf("Colourless liquid.", "Liquide incolore."),
        "odor"            -> tf("Characteristic, sweetish (mint-like).", "Odeur caracteristique, douceatre (rappelant la menthe)."),
        "odorThreshold"   -> tf("19.8 ppm", "19,8 ppm"),
        "pH"              -> tf("7 (neutral)", "7 (neutre)"),
        "molecularWeight" -> tf("58.08 g/mol", "58,08 g/mol"),
        "meltingPoint"  -> QuantityField(Temperature(-94.7, TemperatureUnit.Celsius)),
        "boilingPoint"  -> QuantityField(Temperature(56.05, TemperatureUnit.Celsius, Some(Pressure(1013, PressureUnit.HPa)))),
        "flashPoint"    -> QuantityField(Temperature(-20, TemperatureUnit.Celsius), method = Some("closed cup")),
        "autoIgnitionTemperature" -> QuantityField(Temperature(465, TemperatureUnit.Celsius)),
        "density"       -> tf("0.79 g/cm3 at 20 degC", "0,79 g/cm3 a 20 degC"),
        "vaporDensity"  -> tf("2.0 (air = 1.0)", "2,0 (air = 1,0)"),
        "vaporPressure" -> tf("24 kPa at 20 degC", "24 kPa a 20 degC"),
        "viscosity"     -> tf("0.32 mPa*s at 20 degC", "0,32 mPa*s a 20 degC"),
        "evaporationRate" -> tf("5.6 (butyl acetate = 1.0)", "5,6 (acetate de butyle = 1,0)"),
        "partitionCoefficient" -> tf("log Pow = -0.24 (n-octanol/water)", "log Pow = -0,24 (n-octanol/eau)"),
        "refractiveIndex" -> tf("1.358 - 1.359", "1,358 - 1,359"),
        "oxidizingProperties" -> tf("Not oxidizing.", "Non comburant."),
        "solubility"    -> tf("Miscible with water in all proportions.", "Miscible a l'eau en toutes proportions."),
        "explosiveLimits" -> tf("Lower: 2.5% / Upper: 13% (v/v in air)", "Inferieure : 2,5 % / Superieure : 13 % (v/v dans l'air)")
      )),
      10 -> Section(10, "StabilityAndReactivity", Map(
        "reactivityHazard" -> tf("None known, based on available information.", "Aucun connu, sur la base des informations disponibles."),
        "stability" -> tf("Stable under recommended storage conditions.", "Stable dans les conditions de stockage recommandees."),
        "conditionsToAvoid" -> tf(
          "Heat, flames, and sparks. Keep away from open flames and hot surfaces.",
          "Chaleur, flammes et etincelles. Tenir a l'ecart des flammes nues et des surfaces chaudes."
        ),
        "incompatibleMaterials" -> tf(
          "Strong oxidizing agents, strong reducing agents, strong bases, peroxides, halogenated compounds, alkali metals, amines.",
          "Oxydants forts, reducteurs forts, bases fortes, peroxydes, composes halogenes, metaux alcalins, amines."
        ),
        "hazardousDecomposition" -> tf(
          "Carbon monoxide, carbon dioxide, formaldehyde, methanol -- under fire conditions; none under normal use and storage.",
          "Monoxyde de carbone, dioxyde de carbone, formaldehyde, methanol -- en cas d'incendie ; aucune dans des conditions normales d'utilisation et de stockage."
        ),
        "hazardousPolymerization" -> tf("Hazardous polymerization does not occur.", "Une polymerisation dangereuse ne se produit pas.")
      )),
      11 -> Section(11, "Toxicology", Map(
        "LD50" -> QuantityField(MassPerBodyMass(5800, MassPerBodyMassUnit.MgPerKg), method = Some("rat, oral")),
        "LD50Dermal" -> QuantityField(MassPerBodyMass(15800, MassPerBodyMassUnit.MgPerKg), method = Some("rabbit, dermal, greater than")),
        "LC50Inhalation" -> tf("76 mg/L, 4 h (rat)", "76 mg/L, 4 h (rat)"),
        "irritation" -> tf(
          "Causes serious eye irritation. Prolonged or repeated skin contact may cause dryness or cracking.",
          "Provoque une severe irritation des yeux. Un contact cutane prolonge ou repete peut provoquer secheresse ou gercures."
        ),
        "skinCorrosionIrritation" -> tf(
          "Based on available data, the classification criteria are not met.",
          "Sur la base des donnees disponibles, les criteres de classification ne sont pas remplis."
        ),
        "respiratorySkinSensitization" -> tf(
          "Not sensitising (Guinea Pig Maximisation Test); classification criteria not met.",
          "Non sensibilisant (test de maximisation sur cobaye) ; criteres de classification non remplis."
        ),
        "germCellMutagenicity" -> tf(
          "Negative in vitro and in vivo gene mutation studies (OECD 471/476); classification criteria not met.",
          "Negatif dans les etudes de mutation genique in vitro et in vivo (OCDE 471/476) ; criteres de classification non remplis."
        ),
        "carcinogenicity" -> tf(
          "Not listed as a carcinogen by IARC, NTP, ACGIH, or OSHA.",
          "Non repertorie comme cancerogene par le CIRC, le NTP, l'ACGIH ou l'OSHA."
        ),
        "reproductiveToxicity" -> tf(
          "Based on available data, the classification criteria are not met.",
          "Sur la base des donnees disponibles, les criteres de classification ne sont pas remplis."
        ),
        "stotRepeatedExposure" -> tf(
          "NOAEL = 900 mg/kg (rat, oral, 90 days, OECD 408); classification criteria not met.",
          "NOAEL = 900 mg/kg (rat, voie orale, 90 jours, OCDE 408) ; criteres de classification non remplis."
        ),
        "aspirationHazard" -> tf(
          "Based on available data, the classification criteria are not met.",
          "Sur la base des donnees disponibles, les criteres de classification ne sont pas remplis."
        ),
        "inhalationEffects" -> tf("Vapours may cause drowsiness and dizziness.", "Les vapeurs peuvent provoquer somnolence et vertiges.")
      )),
      12 -> Section(12, "EcologicalInformation", Map(
        "ecotoxicity" -> tf(
          "Freshwater algae NOEC = 430 mg/L (96h); freshwater fish LC50 = 5540 mg/L (96h, rainbow trout); water flea EC50 = 8800 mg/L (48h); Microtox EC50 = 14500 mg/L (15 min).",
          "Algues d'eau douce CSEO = 430 mg/L (96 h) ; poisson d'eau douce CL50 = 5540 mg/L (96 h, truite arc-en-ciel) ; daphnie CE50 = 8800 mg/L (48 h) ; Microtox CE50 = 14500 mg/L (15 min)."
        ),
        "persistence" -> tf("Readily biodegradable; persistence is unlikely.", "Facilement biodegradable ; la persistance est improbable."),
        "bioaccumulation" -> tf("Low bioaccumulation potential (log Pow = -0.24).", "Faible potentiel de bioaccumulation (log Pow = -0,24)."),
        "mobility" -> tf(
          "Likely to be mobile in the environment due to its volatility.",
          "Susceptible d'etre mobile dans l'environnement en raison de sa volatilite."
        )
      )),
      13 -> Section(13, "DisposalConsiderations", Map(
        "disposalMethods" -> tf(
          "Dispose of in accordance with local, regional, and national regulations. Do not discharge into drains or waterways.",
          "Eliminer conformement a la reglementation locale, regionale et nationale. Ne pas rejeter dans les egouts ni les cours d'eau."
        ),
        "wasteClassification" -> tf(
          "Listed as RCRA U-series hazardous waste U002 (US); consult local/regional/national regulations to confirm classification.",
          "Classe comme dechet dangereux serie U du RCRA (U002, Etats-Unis) ; consulter la reglementation locale/regionale/nationale pour confirmer la classification."
        )
      )),
      14 -> Section(14, "TransportInformation", Map(
        "unNumber"              -> tf("UN1090", "UN1090"),
        "properShippingName"    -> tf("ACETONE", "ACETONE"),
        "transportHazardClass"  -> tf("Class 3 (Flammable liquid)", "Classe 3 (Liquide inflammable)"),
        "packingGroup"          -> tf("II", "II"),
        "environmentalHazards"  -> tf("Not classified as an environmental hazard for transport.", "Non classe comme dangereux pour l'environnement lors du transport."),
        "stccCode"              -> tf("STCC 4917190 (demo)", "STCC 4917190 (demo)")
      )),
      15 -> Section(15, "RegulatoryInformation", Map(
        "regulatoryInfo" -> tf(
          "Classified and labelled in accordance with Regulation (EC) No 1272/2008 (CLP) as amended.",
          "Classe et etiquete conformement au reglement (CE) n. 1272/2008 (CLP), tel que modifie."
        ),
        "usInventory" -> tf("Listed on the US TSCA Inventory (active).", "Inscrit a l'inventaire TSCA americain (actif)."),
        "reachStatus" -> tf(
          "Subject to a use restriction under EU REACH Regulation (EC) No 1907/2006, Annex XVII, entry 75.",
          "Soumis a une restriction d'usage au titre du reglement REACH (CE) n. 1907/2006, annexe XVII, entree 75."
        ),
        "proposition65" -> tf(
          "Does not contain any California Proposition 65 listed chemicals.",
          "Ne contient aucune substance inscrite sur la liste de la Proposition 65 de Californie."
        )
      )),
      16 -> Section(16, "OtherInformation", Map(
        "revisionDate" -> tf("2024-01-15", "2024-01-15"),
        "otherInformation" -> tf(
          "This safety data sheet is example/demonstration data for the GRANITE platform and does not constitute regulatory or safety advice for real use.",
          "Cette fiche de donnees de securite est une donnee d'exemple/de demonstration pour la plateforme GRANITE et ne constitue pas un conseil reglementaire ou de securite pour un usage reel."
        )
      ))
    ),
    revision = 1
  )

object Ethanol:
  def pure: Substance = Substance(
    name = "Ethanol",
    identity = Identity(cas = "64-17-5", ec = "200-578-6", formula = "C2H6O", iupac = "ethanol"),
    classification = Classification("EU_CLP", SignalWord.Danger, List("GHS02", "GHS07"), List("H225", "H319")),
    sections = Map(
      1 -> Section(1, "Identification", Map("productName" -> TextField(Map(Locale.En -> "Ethanol", Locale.Fr -> "Ethanol")))),
      2 -> Section(2, "Hazards", Map.empty, sentences = List("H225", "H319"))
    )
  )

object Propan2ol:
  def pure: Substance = Substance(
    name = "Propan-2-ol",
    identity = Identity(cas = "67-63-0", ec = "200-661-7", formula = "C3H8O", iupac = "propan-2-ol"),
    classification = Classification("EU_CLP", SignalWord.Danger, List("GHS02", "GHS07"), List("H225", "H319", "H336")),
    sections = Map(
      1 -> Section(1, "Identification", Map("productName" -> TextField(Map(Locale.En -> "Propan-2-ol", Locale.Fr -> "Propan-2-ol"))))
    )
  )

object SodiumHydroxide:
  def pure: Substance = Substance(
    name = "Sodium hydroxide",
    identity = Identity(cas = "1310-73-2", ec = "215-185-5", formula = "NaOH", iupac = "sodium hydroxide"),
    classification = Classification("EU_CLP", SignalWord.Danger, List("GHS05"), List("H314")),
    sections = Map(
      1 -> Section(1, "Identification", Map("productName" -> TextField(Map(Locale.En -> "Sodium hydroxide", Locale.Fr -> "Hydroxyde de sodium"))))
    )
  )

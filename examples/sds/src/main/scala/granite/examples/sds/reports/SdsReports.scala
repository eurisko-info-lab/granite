package granite.examples.sds.reports

import granite.examples.sds.languages.Substance
import granite.kernel.reports.{ReportDefinition, ReportSectionDef, ReportFieldDef, ReportFieldSource}
import granite.kernel.reports.ReportFieldSource.{FromTree, ReportOwn}

/** Report definitions over `Substance` (PROMPT.md SS11): SDS is one report
  * shape drawn from the same tree of chemical data every panel already
  * inspects (`SdsProjection`) -- not a special case. `eucClp` is that shape,
  * hand-authored rather than reflected off any one chemical, since the
  * *official* 16-section shape (REACH Annex II) exists independent of which
  * chemical you look at, and most example chemicals only populate 1-2
  * sections by design (see `chemicals/Chemicals.scala`). `hazmatDataSheet`
  * is a second, differently-shaped report over the same tree, modeled on
  * DOE/TEPP's "Hazardous Materials Incident Response Procedure" Attachment
  * B ("Hazardous Material Data Sheet") -- proof the split between tree data
  * and report shape is real, not just a one-report abstraction. It mixes
  * fields genuinely sourced from the chemical tree with fields that are the
  * *report's own* (shipper, persons notified, incident date) -- data no
  * chemical definition would ever carry. Since Studio never lets the UI
  * mutate artifacts (SS21#3, see `formview/FormView.scala`), those
  * report-own values are fixed, clearly-fictional demo data, not live input.
  */
object SdsReports:
  def all: List[ReportDefinition[Substance]] = List(eucClp, hazmatDataSheet)

  val eucClp: ReportDefinition[Substance] = ReportDefinition(
    id = "sds-eu-clp",
    name = "Safety Data Sheet (EU CLP)",
    version = "1.0",
    sections = List(
      ReportSectionDef(1, "Identification", List(
        ReportFieldDef("productName", FromTree("/section/1/productName")),
        ReportFieldDef("synonyms", FromTree("/section/1/synonyms")),
        ReportFieldDef("recommendedUse", FromTree("/section/1/recommendedUse")),
        ReportFieldDef("usesAdvisedAgainst", FromTree("/section/1/usesAdvisedAgainst")),
        ReportFieldDef("supplierName", FromTree("/section/1/supplierName")),
        ReportFieldDef("emergencyPhone", FromTree("/section/1/emergencyPhone"))
      )),
      ReportSectionDef(2, "Hazards identification", List(
        ReportFieldDef("classificationSummary", FromTree("/section/2/classificationSummary")),
        ReportFieldDef("hazardsNotOtherwiseClassified", FromTree("/section/2/hazardsNotOtherwiseClassified"))
      )),
      ReportSectionDef(3, "Composition/information on ingredients", List(
        ReportFieldDef("componentName", FromTree("/section/3/componentName")),
        ReportFieldDef("concentration", FromTree("/section/3/concentration"))
      )),
      ReportSectionDef(4, "First-aid measures", List(
        ReportFieldDef("generalAdvice", FromTree("/section/4/generalAdvice")),
        ReportFieldDef("inhalation", FromTree("/section/4/inhalation")),
        ReportFieldDef("skinContact", FromTree("/section/4/skinContact")),
        ReportFieldDef("eyeContact", FromTree("/section/4/eyeContact")),
        ReportFieldDef("ingestion", FromTree("/section/4/ingestion")),
        ReportFieldDef("symptomsAndEffects", FromTree("/section/4/symptomsAndEffects")),
        ReportFieldDef("notesToPhysician", FromTree("/section/4/notesToPhysician"))
      )),
      ReportSectionDef(5, "Firefighting measures", List(
        ReportFieldDef("extinguishingMedia", FromTree("/section/5/extinguishingMedia")),
        ReportFieldDef("unsuitableExtinguishingMedia", FromTree("/section/5/unsuitableExtinguishingMedia")),
        ReportFieldDef("specialHazards", FromTree("/section/5/specialHazards")),
        ReportFieldDef("hazardousCombustionProducts", FromTree("/section/5/hazardousCombustionProducts")),
        ReportFieldDef("firefighterProtection", FromTree("/section/5/firefighterProtection")),
        ReportFieldDef("nfpaRating", FromTree("/section/5/nfpaRating"))
      )),
      ReportSectionDef(6, "Accidental release measures", List(
        ReportFieldDef("personalPrecautions", FromTree("/section/6/personalPrecautions")),
        ReportFieldDef("environmentalPrecautions", FromTree("/section/6/environmentalPrecautions")),
        ReportFieldDef("cleanupMethods", FromTree("/section/6/cleanupMethods"))
      )),
      ReportSectionDef(7, "Handling and storage", List(
        ReportFieldDef("handling", FromTree("/section/7/handling")),
        ReportFieldDef("storage", FromTree("/section/7/storage")),
        ReportFieldDef("storageIncompatibilities", FromTree("/section/7/storageIncompatibilities"))
      )),
      ReportSectionDef(8, "Exposure controls/personal protection", List(
        ReportFieldDef("occupationalExposureLimit", FromTree("/section/8/occupationalExposureLimit")),
        ReportFieldDef("engineeringControls", FromTree("/section/8/engineeringControls")),
        ReportFieldDef("eyeProtection", FromTree("/section/8/eyeProtection")),
        ReportFieldDef("skinProtection", FromTree("/section/8/skinProtection")),
        ReportFieldDef("respiratoryProtection", FromTree("/section/8/respiratoryProtection")),
        ReportFieldDef("personalProtectiveEquipment", FromTree("/section/8/personalProtectiveEquipment"))
      )),
      ReportSectionDef(9, "Physical and chemical properties", List(
        ReportFieldDef("appearance", FromTree("/section/9/appearance")),
        ReportFieldDef("odor", FromTree("/section/9/odor")),
        ReportFieldDef("odorThreshold", FromTree("/section/9/odorThreshold")),
        ReportFieldDef("pH", FromTree("/section/9/pH")),
        ReportFieldDef("molecularWeight", FromTree("/section/9/molecularWeight")),
        ReportFieldDef("meltingPoint", FromTree("/section/9/meltingPoint")),
        ReportFieldDef("boilingPoint", FromTree("/section/9/boilingPoint")),
        ReportFieldDef("flashPoint", FromTree("/section/9/flashPoint")),
        ReportFieldDef("autoIgnitionTemperature", FromTree("/section/9/autoIgnitionTemperature")),
        ReportFieldDef("density", FromTree("/section/9/density")),
        ReportFieldDef("vaporDensity", FromTree("/section/9/vaporDensity")),
        ReportFieldDef("vaporPressure", FromTree("/section/9/vaporPressure")),
        ReportFieldDef("viscosity", FromTree("/section/9/viscosity")),
        ReportFieldDef("evaporationRate", FromTree("/section/9/evaporationRate")),
        ReportFieldDef("partitionCoefficient", FromTree("/section/9/partitionCoefficient")),
        ReportFieldDef("refractiveIndex", FromTree("/section/9/refractiveIndex")),
        ReportFieldDef("oxidizingProperties", FromTree("/section/9/oxidizingProperties")),
        ReportFieldDef("solubility", FromTree("/section/9/solubility")),
        ReportFieldDef("explosiveLimits", FromTree("/section/9/explosiveLimits"))
      )),
      ReportSectionDef(10, "Stability and reactivity", List(
        ReportFieldDef("reactivityHazard", FromTree("/section/10/reactivityHazard")),
        ReportFieldDef("stability", FromTree("/section/10/stability")),
        ReportFieldDef("conditionsToAvoid", FromTree("/section/10/conditionsToAvoid")),
        ReportFieldDef("incompatibleMaterials", FromTree("/section/10/incompatibleMaterials")),
        ReportFieldDef("hazardousDecomposition", FromTree("/section/10/hazardousDecomposition")),
        ReportFieldDef("hazardousPolymerization", FromTree("/section/10/hazardousPolymerization"))
      )),
      ReportSectionDef(11, "Toxicological information", List(
        ReportFieldDef("LD50", FromTree("/section/11/LD50")),
        ReportFieldDef("LD50Dermal", FromTree("/section/11/LD50Dermal")),
        ReportFieldDef("LC50Inhalation", FromTree("/section/11/LC50Inhalation")),
        ReportFieldDef("irritation", FromTree("/section/11/irritation")),
        ReportFieldDef("skinCorrosionIrritation", FromTree("/section/11/skinCorrosionIrritation")),
        ReportFieldDef("respiratorySkinSensitization", FromTree("/section/11/respiratorySkinSensitization")),
        ReportFieldDef("germCellMutagenicity", FromTree("/section/11/germCellMutagenicity")),
        ReportFieldDef("carcinogenicity", FromTree("/section/11/carcinogenicity")),
        ReportFieldDef("reproductiveToxicity", FromTree("/section/11/reproductiveToxicity")),
        ReportFieldDef("stotRepeatedExposure", FromTree("/section/11/stotRepeatedExposure")),
        ReportFieldDef("aspirationHazard", FromTree("/section/11/aspirationHazard")),
        ReportFieldDef("inhalationEffects", FromTree("/section/11/inhalationEffects"))
      )),
      ReportSectionDef(12, "Ecological information", List(
        ReportFieldDef("ecotoxicity", FromTree("/section/12/ecotoxicity")),
        ReportFieldDef("persistence", FromTree("/section/12/persistence")),
        ReportFieldDef("bioaccumulation", FromTree("/section/12/bioaccumulation")),
        ReportFieldDef("mobility", FromTree("/section/12/mobility"))
      )),
      ReportSectionDef(13, "Disposal considerations", List(
        ReportFieldDef("disposalMethods", FromTree("/section/13/disposalMethods")),
        ReportFieldDef("wasteClassification", FromTree("/section/13/wasteClassification"))
      )),
      ReportSectionDef(14, "Transport information", List(
        ReportFieldDef("unNumber", FromTree("/section/14/unNumber")),
        ReportFieldDef("properShippingName", FromTree("/section/14/properShippingName")),
        ReportFieldDef("transportHazardClass", FromTree("/section/14/transportHazardClass")),
        ReportFieldDef("packingGroup", FromTree("/section/14/packingGroup")),
        ReportFieldDef("environmentalHazards", FromTree("/section/14/environmentalHazards")),
        ReportFieldDef("stccCode", FromTree("/section/14/stccCode"))
      )),
      ReportSectionDef(15, "Regulatory information", List(
        ReportFieldDef("regulatoryInfo", FromTree("/section/15/regulatoryInfo")),
        ReportFieldDef("usInventory", FromTree("/section/15/usInventory")),
        ReportFieldDef("reachStatus", FromTree("/section/15/reachStatus")),
        ReportFieldDef("proposition65", FromTree("/section/15/proposition65"))
      )),
      ReportSectionDef(16, "Other information", List(
        ReportFieldDef("revisionDate", FromTree("/section/16/revisionDate")),
        ReportFieldDef("otherInformation", FromTree("/section/16/otherInformation")),
        // Real EU-CLP SS16 sub-item: "indication of changes from the
        // previous version" -- present in the *shape* even though a
        // pristine, never-revised base substance (Acetone.pure) has no
        // prior revision to note changes from, so this field is expected
        // to be genuinely absent there (see ReportsSpec's documented
        // exemption). AcetoneIndustrial's shadow overlay is the one item
        // that actually sets it (Shadows.scala).
        ReportFieldDef("revisionNote", FromTree("/section/16/revisionNote"))
      ))
    )
  )

  val hazmatDataSheet: ReportDefinition[Substance] = ReportDefinition(
    id = "doe-hazmat-attachment-b",
    name = "Hazardous Material Data Sheet",
    version = "TEPP REV 6 - 01/2007, Attachment B",
    sections = List(
      ReportSectionDef(1, "Material identification", List(
        ReportFieldDef("shippingName", FromTree("/section/14/properShippingName")),
        ReportFieldDef("chemicalName", FromTree("/section/1/productName")),
        ReportFieldDef("dotHazardClass", FromTree("/section/14/transportHazardClass")),
        ReportFieldDef("idNumber", FromTree("/section/14/unNumber")),
        ReportFieldDef("stccNumber", FromTree("/section/14/stccCode")),
        ReportFieldDef("physicalForm", FromTree("/section/9/appearance")),
        ReportFieldDef("molecularWeight", FromTree("/section/9/molecularWeight")),
        ReportFieldDef("color", FromTree("/section/9/appearance")),
        ReportFieldDef("odor", FromTree("/section/9/odor"))
      )),
      ReportSectionDef(2, "Shipment/incident information", List(
        ReportFieldDef("carrierName", ReportOwn("Demo Rail Carrier Co. (fictional, for demonstration only)")),
        ReportFieldDef("railCarNo", ReportOwn("DEMO-RC-00042")),
        ReportFieldDef("consignee", ReportOwn("GRANITE Chemicals Demo Ltd., 1 Demo Plant Way (fictional)")),
        ReportFieldDef("incidentDate", ReportOwn("2026-03-04 (demo incident date)"))
      )),
      ReportSectionDef(3, "Persons notified", List(
        ReportFieldDef("personNotifiedName", ReportOwn("J. Demo Responder (fictional)")),
        ReportFieldDef("personNotifiedTime", ReportOwn("14:32 (demo)")),
        ReportFieldDef("personNotifiedPhone", ReportOwn("+1 000-000-0000 (demo number)")),
        ReportFieldDef("personNotifiedAgency", ReportOwn("Demo Regional Emergency Management Agency (fictional)"))
      )),
      ReportSectionDef(4, "Radiological information", List(
        ReportFieldDef("radiationReadings", ReportOwn("Not applicable (demo: no radiological materials involved)"))
      ))
    )
  )

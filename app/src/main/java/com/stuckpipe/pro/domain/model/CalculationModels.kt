package com.stuckpipe.pro.domain.model

import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.core.i18n.ReportLanguageMode
import kotlinx.serialization.Serializable

@Serializable
data class StretchReading(
    val id: String,
    val hookloadKlb: Double,
    val stretchIn: Double
)

@Serializable
data class FreePointInput(
    val readings: List<StretchReading> = listOf(
        StretchReading("r1", 210.0, 0.0),
        StretchReading("r2", 260.0, 14.5),
        StretchReading("r3", 310.0, 29.2),
        StretchReading("r4", 360.0, 44.0)
    ),
    val appliedSurfaceTorqueFtLbs: Double = 8_000.0,
    val warningMopPercent: Double = 85.0,
    val maxMopPercent: Double = 90.0,
    val activeSafetyWearClass: WearClass = WearClass.PREMIUM_80
)

@Serializable
data class FreePointResult(
    val slopeInPerKlb: Double,
    val interceptIn: Double,
    val rSquared: Double,
    val deltaFKlb: Double,
    val deltaLIn: Double,
    val dragOffsetWarning: Boolean,
    val freePointNewFt: Double,
    val freePointAverageUsedFt: Double,
    val freePointPremiumFt: Double,
    val freePointActiveFt: Double,
    val aboveJar: Boolean?,
    val jarDepthRangeFt: Pair<Double, Double>?,
    val aboveCasingShoe: Boolean,
    val aboveKopWindow: Boolean,
    val stuckSectionName: String,
    val equationSheet: LiveSubstitutionSheet
)

@Serializable
data class EnvelopePoint(
    val torqueFtLbs: Double,
    val tensionKlb: Double
)

@Serializable
data class SafetyLimitResult(
    val maxHookloadKlb: Double,
    val actualTopTensionKlb: Double,
    val premiumTensileYieldKlb: Double,
    val percentOfYield: Double,
    val maxSafeHookload85Klb: Double,
    val maxSafeHookload90Klb: Double,
    val pureTensionLimit80Klb: Double = 0.0,
    val pureTensionLimit85Klb: Double = 0.0,
    val pureTensionLimit90Klb: Double = 0.0,
    val pureTorqueLimitKlb: Double,
    val purePipeBodyTorqueFtLbs: Double = 0.0,
    val toolJointMutFtLbs: Double = 0.0,
    val governingPureTorqueFtLbs: Double = 0.0,
    val maxAllowableTorqueAtTension100FtLbs: Double = 0.0,
    val maxAllowableTorqueAtTension90FtLbs: Double = 0.0,
    val maxAllowableTorqueAtTension85FtLbs: Double = 0.0,
    val maxAllowableTorqueAtTension80FtLbs: Double = 0.0,
    val combinedTensionLimitAtTorqueKlb: Double,
    val combinedTensionLimit90Klb: Double = 0.0,
    val combinedTensionLimit85Klb: Double = 0.0,
    val combinedTensionLimit80Klb: Double = 0.0,
    val combinedMaxHookloadAtTorqueKlb: Double,
    val combinedUtilizationPercent: Double,
    val torqueUtilizationPercent: Double = 0.0,
    val status: SafetyStatus,
    val warnings: List<BiText>,
    val curve100: List<EnvelopePoint>,
    val curve90: List<EnvelopePoint>,
    val curve85: List<EnvelopePoint>,
    val curve80: List<EnvelopePoint>,
    val equationSheet: LiveSubstitutionSheet
)

@Serializable
enum class SafetyStatus {
    SAFE,
    CAUTION,
    CRITICAL
}

@Serializable
enum class PillChemicalType(val labelEn: String, val labelAr: String) {
    OBM_SURFACTANT_PILL("OBM-Compatible Surfactant / Base-Oil Pill", "سائل تحرير زيتي متوافق مع OBM"),
    WBM_OIL_SPOTTING_PILL("WBM Mineral/Ester Spotting Pill", "سائل تحرير نفطي/إستري لـ WBM"),
    WATER_OR_ACID_PILL("Water / HCl Acid Pill (Carbonate/Salt)", "سائل مائي / حمض HCl (كربونات/ملح)"),
    WEIGHTED_PILL("Weighted Barite Spotting Pill", "سائل تحرير مثقّل بالباريت")
}

@Serializable
data class PillAndJarInput(
    val pillDensityPpg: Double = 10.5,
    val pillType: PillChemicalType = PillChemicalType.OBM_SURFACTANT_PILL,
    val coverAboveStuckOrBhaFt: Double = 300.0,
    val casingSafetyMarginFt: Double = 200.0,
    val washoutExcessPercent: Double = 25.0,
    val pipeReserveBbl: Double = 15.0,
    val pumpOutputBblPerStroke: Double = 0.118,
    val surfaceLineVolumeBbl: Double = 4.0,
    val coverToFreePoint: Boolean = true,
    // Jar inputs
    val jarDirectionUp: Boolean = true
)

@Serializable
data class PressureProfilePoint(
    val tvdFt: Double,
    val originalHydrostaticPsi: Double,
    val pillHydrostaticPsi: Double,
    val porePressurePsi: Double
)

@Serializable
data class PillResult(
    val pillTopMdFt: Double,
    val pillBottomMdFt: Double,
    val pillTopTvdFt: Double,
    val pillBottomTvdFt: Double,
    val annularBhaVolumeBbl: Double,
    val annularOpenHoleVolumeBbl: Double,
    val annularCasingMarginVolumeBbl: Double,
    val totalAnnularWithWashoutBbl: Double,
    val totalPillVolumeBbl: Double,
    val stringInternalVolumeBbl: Double,
    val displacementVolumeBbl: Double,
    val pillPumpStrokes: Int,
    val displacementStrokes: Int,
    val originalBhpPsi: Double,
    val pillBhpPsi: Double,
    val deltaHydrostaticPsi: Double,
    val porePressureAtTdPsi: Double,
    val overbalanceAfterPillPsi: Double,
    val wellControlRisk: SafetyStatus,
    val mudCompatibilityWarning: BiText?,
    val pressureProfile: List<PressureProfilePoint>,
    val equationSheet: LiveSubstitutionSheet
)

@Serializable
data class JarResult(
    val jarFound: Boolean,
    val jarTopMdFt: Double,
    val jarBottomMdFt: Double,
    val buoyedWeightAboveJarKlb: Double,
    val buoyedWeightBelowJarKlb: Double,
    val estimatedDragKlb: Double,
    val upTripForceKlb: Double,
    val downTripForceKlb: Double,
    val resetForceKlb: Double,
    val surfaceHookloadToFireUpKlb: Double,
    val surfaceHookloadToCockUpKlb: Double,
    val surfaceHookloadToFireDownKlb: Double,
    val surfaceHookloadToCockDownKlb: Double,
    val exceedsMopWarning: Boolean,
    val equationSheet: LiveSubstitutionSheet
)

@Serializable
data class BackOffInput(
    val targetBackOffMdFt: Double = 9_800.0,
    val desiredLeftHandTorqueFtLbs: Double = 14_000.0,
    val dragAllowanceKlb: Double = 15.0,
    val useAutoDragFromWellbore: Boolean = true,
    val useNeutralPlusDrag: Boolean = false,
    val checklistStates: Map<String, Boolean> = emptyMap()
)

@Serializable
data class StringWeightSummary(
    val totalLengthFt: Double,
    val bhaAirWeightKlb: Double,
    val dpAirWeightKlb: Double,
    val totalAirWeightKlb: Double,
    val totalBuoyedVerticalKlb: Double,
    val totalBuoyedAxialKlb: Double,
    val travelingBlockKlb: Double,
    val estimatedFullDragKlb: Double,
    val expectedStaticHookloadKlb: Double,
    val expectedPickupHookloadKlb: Double,
    val expectedSlackOffHookloadKlb: Double,
    val observedRotatingHookloadKlb: Double? = null,
    val indicatorErrorKlb: Double? = null,
    val indicatorErrorPercent: Double? = null,
    val indicatorStatus: SafetyStatus = SafetyStatus.SAFE,
    val indicatorMessage: BiText = BiText("", ""),
    val equationSheet: LiveSubstitutionSheet
)

@Serializable
data class BackOffResult(
    val targetMdFt: Double,
    val targetSectionName: String,
    val buoyedWeightAboveTargetKlb: Double,
    val neutralPointHookloadKlb: Double,
    val neutralHookloadLowDragKlb: Double,
    val neutralHookloadHighDragKlb: Double,
    val weakestMakeUpTorqueAboveFtLbs: Double,
    val weakestJointName: String,
    val conservativeLht50FtLbs: Double = 0.0,
    val recommendedLht65FtLbs: Double = 0.0,
    val maxSafeLeftHandTorqueFtLbs: Double,
    val appliedLhtFtLbs: Double,
    val exceedsSafeLht: Boolean,
    val twistRadians: Double,
    val twistDegrees: Double,
    val twistTurns: Double,
    val alternativeCuttingAdvice: BiText,
    val equationSheet: LiveSubstitutionSheet
)

@Serializable
enum class CirculationStatus(val labelEn: String, val labelAr: String) {
    FREE("Full / Free Circulation", "دوران كامل ومفتوح"),
    RESTRICTED("Restricted / High SPP", "دوران مقيد / ضغط مرتفع"),
    IMPOSSIBLE("No Circulation (Plugged)", "لا يوجد دوران (مسدود)")
}

@Serializable
enum class RotationStatus(val labelEn: String, val labelAr: String) {
    FREE("Free Rotation", "دوران حر"),
    RESTRICTED("Restricted / Erratic Torque", "عزم مرتفع / متذبذب"),
    IMPOSSIBLE("No Rotation (Locked)", "لا يوجد دوران (مقفل)")
}

@Serializable
enum class LastOperation(val labelEn: String, val labelAr: String) {
    STATIC("Static (Survey / Connection / Slip-Cut)", "توقف ثابت (مسح / ربط)"),
    POOH("POOH (Pulling Out of Hole)", "سحب لأعلى POOH"),
    RIH("RIH (Running In Hole)", "إنزال لأسفل RIH"),
    DRILLING("Rotary Drilling / Reaming", "حفر دوار / توسيع")
}

@Serializable
enum class FormationType(val labelEn: String, val labelAr: String) {
    SANDSTONE("Permeable Sandstone", "حجر رملي نفاذ"),
    CARBONATE("Carbonate / Limestone / Dolomite", "كربونات / حجر جيري"),
    SALT("Mobile Salt / Evaporite", "ملح متحرك / متبخرات"),
    SHALE("Reactive / Pressured Shale", "طفل صخري متفاعل / مضغوط")
}

@Serializable
data class DiagnosticInput(
    val circulation: CirculationStatus = CirculationStatus.FREE,
    val rotation: RotationStatus = RotationStatus.IMPOSSIBLE,
    val lastOperation: LastOperation = LastOperation.STATIC,
    val formation: FormationType = FormationType.SANDSTONE,
    val highOverbalance: Boolean = true,
    val highDoglegPresent: Boolean = false,
    val cuttingsIncreaseObserved: Boolean = false
)

@Serializable
data class MechanismScore(
    val mechanismKey: String,
    val title: BiText,
    val probabilityPercent: Int,
    val rationale: BiText,
    val immediateActions: List<BiText>,
    val doNotDo: List<BiText>
)

@Serializable
data class DiagnosticResult(
    val rankedMechanisms: List<MechanismScore>,
    val summary: BiText
)

@Serializable
data class ReportMetadata(
    val companyName: String = "DeepHorizon Drilling Co.",
    val rigName: String = "Rig #42 (2000 HP)",
    val wellName: String = "NWD-14H SideTrack",
    val fieldName: String = "Western Desert Block-4",
    val reportTitle: String = "Stuck Pipe, Free Point & Back-Off Engineering Report",
    val drillerName: String = "",
    val toolpusherName: String = "",
    val drillingEngineerName: String = "",
    val companyManName: String = "",
    val languageMode: ReportLanguageMode = ReportLanguageMode.BILINGUAL
)

@Serializable
enum class IncidentEventType(val labelEn: String, val labelAr: String) {
    STUCK_OCCURRED("Pipe Stuck", "بداية الاستعصاء"),
    STRETCH_TEST("Stretch Test", "اختبار استطالة"),
    JAR_UP("Jar Fired UP", "ضرب Jar لأعلى"),
    JAR_DOWN("Jar Fired DOWN", "ضرب Jar لأسفل"),
    PILL_SPOTTED("Pill Spotted", "ضخ السائل المحرر"),
    WIRELINE_FPIT("Wireline FPIT", "قياس FPIT بالسلك"),
    BACK_OFF("Back-Off Attempt", "محاولة فك عكسي"),
    GENERAL_NOTE("Shift / Rig Note", "ملاحظة وردية")
}

@Serializable
data class IncidentEvent(
    val id: String,
    val timestampMillis: Long,
    val type: IncidentEventType,
    val note: String
)

@Serializable
data class WellCaseState(
    val id: String,
    val name: String,
    val description: String = "",
    val lastModifiedMillis: Long = System.currentTimeMillis(),
    val metadata: ReportMetadata = ReportMetadata(),
    val wellbore: WellboreGeometry = WellboreGeometry(),
    val surveys: List<SurveyStation> = emptyList(),
    val drillString: List<DrillStringSection> = emptyList(),
    val freePointInput: FreePointInput = FreePointInput(),
    val pillAndJarInput: PillAndJarInput = PillAndJarInput(),
    val backOffInput: BackOffInput = BackOffInput(),
    val diagnosticInput: DiagnosticInput = DiagnosticInput(),
    // v1.1.0 Field Operations & Incident Tracking (defaulted for seamless v1.0.0 backward compatibility)
    val wirelineFpitMdFt: Double? = null,
    val observedRotatingHookloadKlb: Double? = null,
    val avgJointLengthFt: Double = 31.0,
    val jarBlowsUp: Int = 0,
    val jarBlowsDown: Int = 0,
    val stuckStartTimeMillis: Long? = null,
    val pillSpottedTimeMillis: Long? = null,
    val incidentLog: List<IncidentEvent> = emptyList()
)

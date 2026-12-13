package com.stuckpipe.pro.domain.model

import kotlinx.serialization.Serializable
import kotlin.math.PI

@Serializable
enum class PipeCategory(val labelEn: String, val labelAr: String) {
    DRILL_PIPE("Drill Pipe (DP)", "أنابيب الحفر DP"),
    HWDP("Heavy Weight DP (HWDP)", "أنابيب ثقيلة HWDP"),
    DRILL_COLLAR("Drill Collar (DC)", "أعمدة الحفر DC"),
    DRILLING_JAR("Drilling Jar", "مطرقة التحرير Jar"),
    CASING("Casing", "التغليف Casing"),
    BIT_HOLE("Bit / Open Hole", "الدقاق / الحفرة المفتوحة"),
    BHA_SUB("BHA Tool / Stabilizer", "أدوات القاع BHA")
}

@Serializable
enum class WearClass(
    val factor: Double,
    val labelEn: String,
    val labelAr: String
) {
    NEW_100(1.00, "New (100%)", "جديد 100%"),
    AVERAGE_USED_90(0.90, "Average Used (~90%)", "مستعمل متوسط 90%"),
    PREMIUM_80(0.80, "Premium (80% Wall)", "بريميوم 80%"),
    CLASS_2_70(0.70, "Class 2 (70% Wall)", "فئة ثانية 70%")
}

@Serializable
enum class MudType(val labelEn: String, val labelAr: String) {
    WBM("Water-Based Mud (WBM)", "طين مائي WBM"),
    OBM("Oil-Based Mud (OBM)", "طين زيتي OBM"),
    SBM("Synthetic-Based Mud (SBM)", "طين صناعي SBM")
}

@Serializable
enum class PipeGrade(val yieldPsi: Double, val label: String) {
    E75(75_000.0, "E-75"),
    X95(95_000.0, "X-95"),
    G105(105_000.0, "G-105"),
    S135(135_000.0, "S-135"),
    AISI_4145(110_000.0, "AISI-4145H"),
    J55(55_000.0, "J-55"),
    N80(80_000.0, "N-80"),
    L80(80_000.0, "L-80"),
    P110(110_000.0, "P-110")
}

@Serializable
data class TubularSpec(
    val id: String,
    val category: PipeCategory,
    val name: String,
    val sizeLabel: String,
    val nominalWeightPpf: Double,
    val grade: String,
    val minYieldPsi: Double,
    val odIn: Double,
    val idIn: Double,
    val wallThicknessIn: Double,
    val areaNewSqIn: Double,
    val areaPremiumSqIn: Double,
    val areaClass2SqIn: Double,
    val tensileNewLbs: Double,
    val tensilePremiumLbs: Double,
    val tensileClass2Lbs: Double,
    val torsionalNewFtLbs: Double,
    val torsionalPremiumFtLbs: Double,
    val internalCapBblPerFt: Double,
    val closedEndDispBblPerFt: Double,
    val openEndDispBblPerFt: Double,
    val toolJointType: String = "",
    val toolJointOdIn: Double = 0.0,
    val toolJointIdIn: Double = 0.0,
    val makeUpTorqueFtLbs: Double = 0.0,
    val driftIdIn: Double = 0.0,
    // Jar specific specs (when category == DRILLING_JAR)
    val jarUpTripKlb: Double = 0.0,
    val jarDownTripKlb: Double = 0.0,
    val jarResetLoadKlb: Double = 0.0,
    val jarType: String = "",
    val isCustom: Boolean = false
) {
    fun areaFor(wearClass: WearClass): Double = when (wearClass) {
        WearClass.NEW_100 -> areaNewSqIn
        WearClass.AVERAGE_USED_90 -> (areaNewSqIn + areaPremiumSqIn) / 2.0
        WearClass.PREMIUM_80 -> areaPremiumSqIn
        WearClass.CLASS_2_70 -> areaClass2SqIn
    }

    fun tensileFor(wearClass: WearClass): Double = when (wearClass) {
        WearClass.NEW_100 -> tensileNewLbs
        WearClass.AVERAGE_USED_90 -> (tensileNewLbs + tensilePremiumLbs) / 2.0
        WearClass.PREMIUM_80 -> tensilePremiumLbs
        WearClass.CLASS_2_70 -> tensileClass2Lbs
    }

    fun torsionalFor(wearClass: WearClass): Double = when (wearClass) {
        WearClass.NEW_100 -> torsionalNewFtLbs
        WearClass.AVERAGE_USED_90 -> (torsionalNewFtLbs + torsionalPremiumFtLbs) / 2.0
        WearClass.PREMIUM_80 -> torsionalPremiumFtLbs
        WearClass.CLASS_2_70 -> torsionalPremiumFtLbs * 0.875
    }

    fun polarMomentJ(wearClass: WearClass): Double {
        // Approximate effective OD from remaining wall thickness for worn pipe
        val wornWall = wallThicknessIn * wearClass.factor
        val effOd = idIn + 2.0 * wornWall
        val od4 = effOd * effOd * effOd * effOd
        val id4 = idIn * idIn * idIn * idIn
        return (PI / 32.0) * (od4 - id4).coerceAtLeast(0.01)
    }

    fun effectiveOd(wearClass: WearClass): Double =
        idIn + 2.0 * (wallThicknessIn * wearClass.factor)
}

@Serializable
data class DrillStringSection(
    val id: String,
    val orderFromBit: Int, // 0 = Bit / bottom-most, increasing towards surface
    val name: String,
    val category: PipeCategory,
    val lengthFt: Double,
    val odIn: Double,
    val idIn: Double,
    val nominalWeightPpf: Double,
    val grade: String,
    val minYieldPsi: Double,
    val wearClass: WearClass = WearClass.PREMIUM_80,
    val areaNewSqIn: Double,
    val areaPremiumSqIn: Double,
    val areaClass2SqIn: Double,
    val tensilePremiumLbs: Double,
    val torsionalPremiumFtLbs: Double,
    val makeUpTorqueFtLbs: Double,
    val toolJointType: String = "",
    val jarUpTripKlb: Double = 0.0,
    val jarDownTripKlb: Double = 0.0,
    val jarResetLoadKlb: Double = 0.0
) {
    fun areaFor(wc: WearClass = wearClass): Double = when (wc) {
        WearClass.NEW_100 -> areaNewSqIn
        WearClass.AVERAGE_USED_90 -> (areaNewSqIn + areaPremiumSqIn) / 2.0
        WearClass.PREMIUM_80 -> areaPremiumSqIn
        WearClass.CLASS_2_70 -> areaClass2SqIn
    }

    fun polarMomentJ(wc: WearClass = wearClass): Double {
        val nominalWall = ((odIn - idIn) / 2.0).coerceAtLeast(0.05)
        val effOd = idIn + 2.0 * nominalWall * wc.factor
        val od4 = effOd * effOd * effOd * effOd
        val id4 = idIn * idIn * idIn * idIn
        return (PI / 32.0) * (od4 - id4).coerceAtLeast(0.01)
    }

    fun effectiveOd(wc: WearClass = wearClass): Double {
        val nominalWall = ((odIn - idIn) / 2.0).coerceAtLeast(0.05)
        return idIn + 2.0 * nominalWall * wc.factor
    }

    val internalCapBblPerFt: Double get() = (idIn * idIn) / 1029.4
}

@Serializable
data class MappedStringSection(
    val section: DrillStringSection,
    val topMdFt: Double,
    val bottomMdFt: Double
) {
    val lengthFt: Double get() = (bottomMdFt - topMdFt).coerceAtLeast(0.0)
}

@Serializable
data class SurveyStation(
    val id: String,
    val mdFt: Double,
    val inclinationDeg: Double,
    val azimuthDeg: Double
)

@Serializable
data class ComputedSurveyPoint(
    val mdFt: Double,
    val inclinationDeg: Double,
    val azimuthDeg: Double,
    val tvdFt: Double,
    val northFt: Double,
    val eastFt: Double,
    val dlsDegPer100Ft: Double,
    val doglegRad: Double,
    val ratioFactor: Double
)

@Serializable
data class WellboreGeometry(
    val bitDepthMdFt: Double = 12_500.0,
    val casingOdIn: Double = 9.625,
    val casingIdIn: Double = 8.681,
    val casingShoeMdFt: Double = 9_200.0,
    val kopOrWindowMdFt: Double = 6_500.0,
    val openHoleSizeIn: Double = 8.5,
    val mudType: MudType = MudType.OBM,
    val mudWeightPpg: Double = 12.2,
    val travelingBlockWeightKlb: Double = 42.0,
    val porePressurePpg: Double = 10.8,
    val frictionFactorMu: Double = 0.22,
    val useAutoDragFromMu: Boolean = true,
    val manualHoleDragKlb: Double = 22.0
) {
    val buoyancyFactor: Double get() = (1.0 - mudWeightPpg / 65.5).coerceIn(0.05, 1.0)
}

@Serializable
data class BhaTemplate(
    val id: String,
    val name: String,
    val description: String,
    val sections: List<DrillStringSection>
)

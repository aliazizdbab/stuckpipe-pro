package com.stuckpipe.pro.data.local

import com.stuckpipe.pro.domain.model.BackOffInput
import com.stuckpipe.pro.domain.model.BhaTemplate
import com.stuckpipe.pro.domain.model.CirculationStatus
import com.stuckpipe.pro.domain.model.DiagnosticInput
import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.FormationType
import com.stuckpipe.pro.domain.model.FreePointInput
import com.stuckpipe.pro.domain.model.IncidentEvent
import com.stuckpipe.pro.domain.model.IncidentEventType
import com.stuckpipe.pro.domain.model.LastOperation
import com.stuckpipe.pro.domain.model.MudType
import com.stuckpipe.pro.domain.model.PillAndJarInput
import com.stuckpipe.pro.domain.model.PillChemicalType
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.ReportMetadata
import com.stuckpipe.pro.domain.model.RotationStatus
import com.stuckpipe.pro.domain.model.StretchReading
import com.stuckpipe.pro.domain.model.SurveyStation
import com.stuckpipe.pro.domain.model.TubularSpec
import com.stuckpipe.pro.domain.model.WearClass
import com.stuckpipe.pro.domain.model.WellCaseState
import com.stuckpipe.pro.domain.model.WellboreGeometry
import kotlin.math.PI

/**
 * Comprehensive API RP 7G / API 5CT / DS-1 pre-populated oilfield tubular & BHA catalog (85+ specs)
 * including full coverage of 3-1/2" & 5" Drill Pipe (all weights/grades/tool joints),
 * HWDP (Standard/Spiral/Tri-Spiral), Drill Collars (Slick/Spiral/NMDC), Drilling Jars,
 * complete BHA tools (Bits, PDM Motors, MWD/LWD, Stabilizers, X/O Subs, Float Subs,
 * Accelerators, Shock Subs, Roller Reamers), Casing, and Open Hole sizes.
 */
object ApiCatalogSeed {

    private fun dpSpec(
        id: String,
        sizeLabel: String,
        od: Double,
        idIn: Double,
        nomWt: Double,
        grade: String,
        yieldPsi: Double,
        tjType: String,
        tjOd: Double,
        tjId: Double,
        mutFtLbs: Double,
        suffix: String = ""
    ): TubularSpec {
        val wall = (od - idIn) / 2.0
        val areaNew = (PI / 4.0) * (od * od - idIn * idIn)
        val odPrem = idIn + 2.0 * (wall * 0.80)
        val areaPrem = (PI / 4.0) * (odPrem * odPrem - idIn * idIn)
        val odC2 = idIn + 2.0 * (wall * 0.70)
        val areaC2 = (PI / 4.0) * (odC2 * odC2 - idIn * idIn)

        val jNew = (PI / 32.0) * (od * od * od * od - idIn * idIn * idIn * idIn)
        val jPrem = (PI / 32.0) * (odPrem * odPrem * odPrem * odPrem - idIn * idIn * idIn * idIn)
        val qNew = 0.096167 * (jNew / od) * yieldPsi
        val qPrem = 0.096167 * (jPrem / odPrem) * yieldPsi

        val intCap = (idIn * idIn) / 1029.4
        val closedDisp = (od * od) / 1029.4
        val openDisp = closedDisp - intCap
        val tag = if (suffix.isNotBlank()) " $suffix" else ""

        return TubularSpec(
            id = id,
            category = PipeCategory.DRILL_PIPE,
            name = "$sizeLabel ${"%.2f".format(nomWt)}# $grade DP ($tjType)$tag",
            sizeLabel = sizeLabel,
            nominalWeightPpf = nomWt,
            grade = grade,
            minYieldPsi = yieldPsi,
            odIn = od,
            idIn = idIn,
            wallThicknessIn = wall,
            areaNewSqIn = areaNew,
            areaPremiumSqIn = areaPrem,
            areaClass2SqIn = areaC2,
            tensileNewLbs = areaNew * yieldPsi,
            tensilePremiumLbs = areaPrem * yieldPsi,
            tensileClass2Lbs = areaC2 * yieldPsi,
            torsionalNewFtLbs = qNew,
            torsionalPremiumFtLbs = qPrem,
            internalCapBblPerFt = intCap,
            closedEndDispBblPerFt = closedDisp,
            openEndDispBblPerFt = openDisp,
            toolJointType = tjType,
            toolJointOdIn = tjOd,
            toolJointIdIn = tjId,
            makeUpTorqueFtLbs = mutFtLbs
        )
    }

    private fun heavySpec(
        id: String,
        category: PipeCategory,
        name: String,
        sizeLabel: String,
        od: Double,
        idIn: Double,
        nomWt: Double,
        tjType: String,
        tjOd: Double,
        mutFtLbs: Double,
        grade: String = "AISI-4145H",
        yieldPsi: Double = 110_000.0,
        jarUp: Double = 0.0,
        jarDown: Double = 0.0,
        jarReset: Double = 0.0,
        jarType: String = ""
    ): TubularSpec {
        val wall = ((od - idIn) / 2.0).coerceAtLeast(0.1)
        val area = (PI / 4.0) * (od * od - idIn * idIn).coerceAtLeast(0.5)
        val j = (PI / 32.0) * (od * od * od * od - idIn * idIn * idIn * idIn).coerceAtLeast(0.5)
        val q = 0.096167 * (j / od) * yieldPsi
        val intCap = (idIn * idIn) / 1029.4
        val closedDisp = (od * od) / 1029.4

        return TubularSpec(
            id = id,
            category = category,
            name = name,
            sizeLabel = sizeLabel,
            nominalWeightPpf = nomWt,
            grade = grade,
            minYieldPsi = yieldPsi,
            odIn = od,
            idIn = idIn,
            wallThicknessIn = wall,
            areaNewSqIn = area,
            areaPremiumSqIn = area * 0.95,
            areaClass2SqIn = area * 0.90,
            tensileNewLbs = area * yieldPsi,
            tensilePremiumLbs = area * 0.95 * yieldPsi,
            tensileClass2Lbs = area * 0.90 * yieldPsi,
            torsionalNewFtLbs = q,
            torsionalPremiumFtLbs = q * 0.95,
            internalCapBblPerFt = intCap,
            closedEndDispBblPerFt = closedDisp,
            openEndDispBblPerFt = closedDisp - intCap,
            toolJointType = tjType,
            toolJointOdIn = tjOd,
            toolJointIdIn = idIn,
            makeUpTorqueFtLbs = mutFtLbs,
            jarUpTripKlb = jarUp,
            jarDownTripKlb = jarDown,
            jarResetLoadKlb = jarReset,
            jarType = jarType
        )
    }

    private fun casingSpec(
        id: String,
        sizeLabel: String,
        od: Double,
        nomWt: Double,
        idIn: Double,
        driftId: Double,
        grade: String,
        yieldPsi: Double
    ): TubularSpec {
        val wall = (od - idIn) / 2.0
        val area = (PI / 4.0) * (od * od - idIn * idIn)
        val intCap = (idIn * idIn) / 1029.4
        val closedDisp = (od * od) / 1029.4
        return TubularSpec(
            id = id,
            category = PipeCategory.CASING,
            name = "$sizeLabel ${"%.2f".format(nomWt)}# $grade Casing",
            sizeLabel = sizeLabel,
            nominalWeightPpf = nomWt,
            grade = grade,
            minYieldPsi = yieldPsi,
            odIn = od,
            idIn = idIn,
            wallThicknessIn = wall,
            areaNewSqIn = area,
            areaPremiumSqIn = area,
            areaClass2SqIn = area,
            tensileNewLbs = area * yieldPsi,
            tensilePremiumLbs = area * yieldPsi,
            tensileClass2Lbs = area * yieldPsi,
            torsionalNewFtLbs = 0.0,
            torsionalPremiumFtLbs = 0.0,
            internalCapBblPerFt = intCap,
            closedEndDispBblPerFt = closedDisp,
            openEndDispBblPerFt = closedDisp - intCap,
            driftIdIn = driftId
        )
    }

    private fun bitHoleSpec(id: String, sizeLabel: String, diaIn: Double, label: String = "Open Hole / Bit"): TubularSpec =
        TubularSpec(
            id = id,
            category = PipeCategory.BIT_HOLE,
            name = "$sizeLabel $label",
            sizeLabel = sizeLabel,
            nominalWeightPpf = if (label.contains("Bit")) diaIn * 9.5 else 0.0,
            grade = "API",
            minYieldPsi = 110_000.0,
            odIn = diaIn,
            idIn = if (label.contains("Bit")) 2.25 else diaIn,
            wallThicknessIn = if (label.contains("Bit")) (diaIn - 2.25) / 2.0 else 0.0,
            areaNewSqIn = (PI / 4.0) * diaIn * diaIn,
            areaPremiumSqIn = (PI / 4.0) * diaIn * diaIn,
            areaClass2SqIn = (PI / 4.0) * diaIn * diaIn,
            tensileNewLbs = 2_000_000.0,
            tensilePremiumLbs = 2_000_000.0,
            tensileClass2Lbs = 2_000_000.0,
            torsionalNewFtLbs = 80_000.0,
            torsionalPremiumFtLbs = 80_000.0,
            internalCapBblPerFt = (diaIn * diaIn) / 1029.4,
            closedEndDispBblPerFt = 0.0,
            openEndDispBblPerFt = 0.0,
            makeUpTorqueFtLbs = if (diaIn >= 12.0) 35_000.0 else if (diaIn >= 8.0) 22_000.0 else 12_000.0
        )

    fun defaultTubularCatalog(): List<TubularSpec> = listOf(
        // ============================================================
        // 1. DRILL PIPE (2-3/8" through 6-5/8", FULL 3-1/2" & 5" MATRIX)
        // ============================================================
        // 2-3/8" & 2-7/8"
        dpSpec("dp_238_665_e75", "2-3/8\"", 2.375, 1.815, 6.65, "E-75", 75_000.0, "NC26", 3.375, 1.750, 4_600.0),
        dpSpec("dp_278_104_e75", "2-7/8\"", 2.875, 2.151, 10.40, "E-75", 75_000.0, "NC31", 4.125, 2.125, 6_800.0),
        dpSpec("dp_278_104_g105", "2-7/8\"", 2.875, 2.151, 10.40, "G-105", 105_000.0, "NC31", 4.125, 2.000, 8_400.0),
        dpSpec("dp_278_104_s135", "2-7/8\"", 2.875, 2.151, 10.40, "S-135", 135_000.0, "NC31", 4.125, 2.000, 9_500.0),

        // --- COMPLETE 3-1/2" DRILL PIPE (9.50#, 13.30#, 15.50# across E-75 / X-95 / G-105 / S-135 + NC38/XT39/HT38) ---
        dpSpec("dp_312_095_e75", "3-1/2\"", 3.500, 2.992, 9.50, "E-75", 75_000.0, "NC38", 4.750, 2.688, 9_500.0),
        dpSpec("dp_312_095_x95", "3-1/2\"", 3.500, 2.992, 9.50, "X-95", 95_000.0, "NC38", 4.750, 2.688, 10_800.0),
        dpSpec("dp_312_095_g105", "3-1/2\"", 3.500, 2.992, 9.50, "G-105", 105_000.0, "NC38", 4.750, 2.688, 11_600.0),
        dpSpec("dp_312_133_e75", "3-1/2\"", 3.500, 2.764, 13.30, "E-75", 75_000.0, "NC38", 4.750, 2.688, 9_900.0),
        dpSpec("dp_312_133_x95", "3-1/2\"", 3.500, 2.764, 13.30, "X-95", 95_000.0, "NC38", 5.000, 2.563, 12_200.0),
        dpSpec("dp_312_133_g105", "3-1/2\"", 3.500, 2.764, 13.30, "G-105", 105_000.0, "NC38", 5.000, 2.438, 13_400.0),
        dpSpec("dp_312_133_s135", "3-1/2\"", 3.500, 2.764, 13.30, "S-135", 135_000.0, "NC38", 5.000, 2.125, 15_200.0),
        dpSpec("dp_312_133_s135_xt39", "3-1/2\"", 3.500, 2.764, 13.30, "S-135", 135_000.0, "XT39", 4.875, 2.563, 21_500.0, "High-Torque"),
        dpSpec("dp_312_155_e75", "3-1/2\"", 3.500, 2.602, 15.50, "E-75", 75_000.0, "NC38", 5.000, 2.563, 12_400.0),
        dpSpec("dp_312_155_x95", "3-1/2\"", 3.500, 2.602, 15.50, "X-95", 95_000.0, "NC38", 5.000, 2.438, 13_600.0),
        dpSpec("dp_312_155_g105", "3-1/2\"", 3.500, 2.602, 15.50, "G-105", 105_000.0, "NC38", 5.000, 2.125, 14_900.0),
        dpSpec("dp_312_155_s135", "3-1/2\"", 3.500, 2.602, 15.50, "S-135", 135_000.0, "NC38", 5.000, 2.125, 15_600.0),
        dpSpec("dp_312_155_s135_ht38", "3-1/2\"", 3.500, 2.602, 15.50, "S-135", 135_000.0, "HT38", 4.875, 2.438, 22_000.0, "High-Torque"),

        // 4" & 4-1/2"
        dpSpec("dp_400_140_g105", "4\"", 4.000, 3.340, 14.00, "G-105", 105_000.0, "NC40", 5.250, 2.813, 15_200.0),
        dpSpec("dp_400_140_s135", "4\"", 4.000, 3.340, 14.00, "S-135", 135_000.0, "XT39", 5.000, 2.688, 22_500.0),
        dpSpec("dp_412_166_e75", "4-1/2\"", 4.500, 3.826, 16.60, "E-75", 75_000.0, "NC46", 6.250, 3.250, 18_500.0),
        dpSpec("dp_412_166_g105", "4-1/2\"", 4.500, 3.826, 16.60, "G-105", 105_000.0, "NC46", 6.250, 3.000, 22_000.0),
        dpSpec("dp_412_200_s135", "4-1/2\"", 4.500, 3.640, 20.00, "S-135", 135_000.0, "NC46", 6.250, 2.750, 25_000.0),

        // --- COMPLETE 5" DRILL PIPE (19.50#, 20.50#, 21.90#, 25.60#, 27.00# across E-75 / X-95 / G-105 / S-135 + NC50 / XT50 / HT50) ---
        dpSpec("dp_500_195_e75", "5\"", 5.000, 4.276, 19.50, "E-75", 75_000.0, "NC50", 6.375, 3.750, 21_500.0),
        dpSpec("dp_500_195_x95", "5\"", 5.000, 4.276, 19.50, "X-95", 95_000.0, "NC50", 6.500, 3.500, 24_800.0),
        dpSpec("dp_500_195_g105", "5\"", 5.000, 4.276, 19.50, "G-105", 105_000.0, "NC50", 6.625, 3.250, 26_500.0),
        dpSpec("dp_500_195_s135", "5\"", 5.000, 4.276, 19.50, "S-135", 135_000.0, "NC50", 6.625, 3.000, 29_500.0),
        dpSpec("dp_500_195_s135_xt50", "5\"", 5.000, 4.276, 19.50, "S-135", 135_000.0, "XT50", 6.500, 3.500, 38_500.0, "High-Torque"),
        dpSpec("dp_500_195_g105_ht50", "5\"", 5.000, 4.276, 19.50, "G-105", 105_000.0, "HT50", 6.625, 3.500, 36_000.0, "High-Torque"),
        dpSpec("dp_500_205_g105", "5\"", 5.000, 4.214, 20.50, "G-105", 105_000.0, "NC50", 6.625, 3.250, 27_500.0),
        dpSpec("dp_500_205_s135", "5\"", 5.000, 4.214, 20.50, "S-135", 135_000.0, "NC50", 6.625, 3.000, 30_500.0),
        dpSpec("dp_500_219_g105", "5\"", 5.000, 4.154, 21.90, "G-105", 105_000.0, "NC50", 6.625, 3.000, 28_500.0),
        dpSpec("dp_500_219_s135", "5\"", 5.000, 4.154, 21.90, "S-135", 135_000.0, "NC50", 6.625, 2.750, 31_500.0),
        dpSpec("dp_500_256_e75", "5\"", 5.000, 4.000, 25.60, "E-75", 75_000.0, "NC50", 6.625, 3.500, 25_000.0),
        dpSpec("dp_500_256_x95", "5\"", 5.000, 4.000, 25.60, "X-95", 95_000.0, "NC50", 6.625, 3.250, 28_000.0),
        dpSpec("dp_500_256_g105", "5\"", 5.000, 4.000, 25.60, "G-105", 105_000.0, "NC50", 6.625, 3.000, 30_500.0),
        dpSpec("dp_500_256_s135", "5\"", 5.000, 4.000, 25.60, "S-135", 135_000.0, "NC50", 6.625, 2.750, 33_000.0),
        dpSpec("dp_500_256_s135_xt50", "5\"", 5.000, 4.000, 25.60, "S-135", 135_000.0, "XT50", 6.625, 3.250, 43_000.0, "High-Torque"),
        dpSpec("dp_500_270_s135", "5\"", 5.000, 3.920, 27.00, "S-135", 135_000.0, "HT50", 6.625, 3.000, 44_500.0, "Heavy-Wall"),

        // 5-1/2" & 6-5/8"
        dpSpec("dp_512_219_g105", "5-1/2\"", 5.500, 4.778, 21.90, "G-105", 105_000.0, "5-1/2 FH", 7.000, 3.750, 34_000.0),
        dpSpec("dp_512_247_s135", "5-1/2\"", 5.500, 4.670, 24.70, "S-135", 135_000.0, "5-1/2 FH", 7.250, 3.500, 39_000.0),
        dpSpec("dp_578_234_s135", "5-7/8\"", 5.875, 5.153, 23.40, "S-135", 135_000.0, "XT57", 7.000, 4.250, 46_000.0),
        dpSpec("dp_658_277_s135", "6-5/8\"", 6.625, 5.901, 27.70, "S-135", 135_000.0, "NC56", 8.000, 4.750, 48_000.0),

        // ============================================================
        // 2. HWDP (Standard, Spiral & Tri-Spiral — 3-1/2" through 5-1/2")
        // ============================================================
        heavySpec("hwdp_35_std", PipeCategory.HWDP, "3-1/2\" Standard HWDP (25.3#)", "3-1/2\"", 3.5, 2.063, 25.3, "NC38", 4.75, 11_500.0),
        heavySpec("hwdp_35_spiral", PipeCategory.HWDP, "3-1/2\" Spiral HWDP (23.2#)", "3-1/2\"", 3.5, 2.250, 23.2, "NC38", 4.75, 11_500.0),
        heavySpec("hwdp_35_trispiral", PipeCategory.HWDP, "3-1/2\" Tri-Spiral HWDP (26.0#)", "3-1/2\"", 3.5, 2.063, 26.0, "XT39", 4.875, 16_000.0),
        heavySpec("hwdp_40_std", PipeCategory.HWDP, "4\" Standard HWDP (29.7#)", "4\"", 4.0, 2.563, 29.7, "NC40", 5.25, 14_500.0),
        heavySpec("hwdp_45_std", PipeCategory.HWDP, "4-1/2\" Standard HWDP (41.0#)", "4-1/2\"", 4.5, 2.750, 41.0, "NC46", 6.25, 21_000.0),
        heavySpec("hwdp_45_spiral", PipeCategory.HWDP, "4-1/2\" Spiral HWDP (39.5#)", "4-1/2\"", 4.5, 2.750, 39.5, "NC46", 6.25, 21_000.0),
        heavySpec("hwdp_50_std", PipeCategory.HWDP, "5\" Standard HWDP (49.3#)", "5\"", 5.0, 3.000, 49.3, "NC50", 6.625, 29_400.0),
        heavySpec("hwdp_50_spiral", PipeCategory.HWDP, "5\" Spiral HWDP (47.0#)", "5\"", 5.0, 3.000, 47.0, "NC50", 6.625, 29_400.0),
        heavySpec("hwdp_50_trispiral", PipeCategory.HWDP, "5\" Tri-Spiral HWDP (50.0#)", "5\"", 5.0, 3.000, 50.0, "XT50", 6.625, 36_000.0),
        heavySpec("hwdp_55_std", PipeCategory.HWDP, "5-1/2\" Standard HWDP (57.0#)", "5-1/2\"", 5.5, 3.250, 57.0, "5-1/2 FH", 7.25, 36_500.0),

        // ============================================================
        // 3. DRILL COLLARS (Slick, Spiral & Non-Magnetic NMDC — 3-1/2" to 9-1/2")
        // ============================================================
        heavySpec("dc_350_slick", PipeCategory.DRILL_COLLAR, "3-1/2\" Slick DC (26.6#)", "3-1/2\"", 3.50, 1.500, 26.6, "NC26", 3.50, 5_200.0),
        heavySpec("dc_475", PipeCategory.DRILL_COLLAR, "4-3/4\" Slick DC (46.8#)", "4-3/4\"", 4.75, 2.250, 46.8, "NC38", 4.75, 11_000.0),
        heavySpec("dc_475_spiral", PipeCategory.DRILL_COLLAR, "4-3/4\" Spiral DC (44.8#)", "4-3/4\"", 4.75, 2.250, 44.8, "NC38", 4.75, 11_000.0),
        heavySpec("dc_500_slick", PipeCategory.DRILL_COLLAR, "5\" Slick DC (53.0#)", "5\"", 5.00, 2.250, 53.0, "NC38", 5.00, 12_500.0),
        heavySpec("dc_500_spiral", PipeCategory.DRILL_COLLAR, "5\" Spiral DC (50.8#)", "5\"", 5.00, 2.250, 50.8, "NC38", 5.00, 12_500.0),
        heavySpec("nmdc_500", PipeCategory.DRILL_COLLAR, "5\" Non-Magnetic DC (NMDC)", "5\"", 5.00, 2.250, 53.5, "NC38", 5.00, 12_000.0, grade = "P550-NM", yieldPsi = 100_000.0),
        heavySpec("dc_650", PipeCategory.DRILL_COLLAR, "6-1/2\" Spiral DC (88.0#)", "6-1/2\"", 6.50, 2.813, 88.0, "NC46", 6.50, 26_500.0),
        heavySpec("dc_650_slick", PipeCategory.DRILL_COLLAR, "6-1/2\" Slick DC (91.7#)", "6-1/2\"", 6.50, 2.813, 91.7, "NC46", 6.50, 26_500.0),
        heavySpec("nmdc_650", PipeCategory.DRILL_COLLAR, "6-1/2\" Non-Magnetic DC (NMDC)", "6-1/2\"", 6.50, 2.813, 91.0, "NC46", 6.50, 25_000.0, grade = "P550-NM", yieldPsi = 100_000.0),
        heavySpec("dc_675_spiral", PipeCategory.DRILL_COLLAR, "6-3/4\" Spiral DC (96.0#)", "6-3/4\"", 6.75, 2.813, 96.0, "NC50", 6.75, 31_000.0),
        heavySpec("dc_800", PipeCategory.DRILL_COLLAR, "8\" Spiral DC (147.0#)", "8\"", 8.00, 2.813, 147.0, "6-5/8 REG", 8.00, 53_000.0),
        heavySpec("nmdc_800", PipeCategory.DRILL_COLLAR, "8\" Non-Magnetic DC (NMDC)", "8\"", 8.00, 2.813, 150.0, "6-5/8 REG", 8.00, 50_000.0, grade = "P550-NM", yieldPsi = 100_000.0),
        heavySpec("dc_950", PipeCategory.DRILL_COLLAR, "9-1/2\" Slick DC (217.0#)", "9-1/2\"", 9.50, 3.000, 217.0, "7-5/8 REG", 9.50, 88_000.0),

        // ============================================================
        // 4. DRILLING JARS (Hydraulic & Hydro-Mechanical)
        // ============================================================
        heavySpec("jar_475_hyd", PipeCategory.DRILLING_JAR, "4-3/4\" Hydraulic Drilling Jar", "4-3/4\"", 4.75, 2.00, 45.0, "NC38", 4.75, 11_000.0, jarUp = 75.0, jarDown = 45.0, jarReset = 12.0, jarType = "Hydraulic"),
        heavySpec("jar_500_hm", PipeCategory.DRILLING_JAR, "5\" Hydro-Mechanical Jar", "5\"", 5.00, 2.25, 52.0, "NC38", 5.00, 13_000.0, jarUp = 85.0, jarDown = 50.0, jarReset = 14.0, jarType = "Hydro-Mechanical"),
        heavySpec("jar_650_hyd", PipeCategory.DRILLING_JAR, "6-1/2\" Hydraulic Drilling Jar", "6-1/2\"", 6.50, 2.75, 85.0, "NC46", 6.50, 26_000.0, jarUp = 115.0, jarDown = 65.0, jarReset = 18.0, jarType = "Hydraulic"),
        heavySpec("jar_650_hm", PipeCategory.DRILLING_JAR, "6-1/2\" Hydro-Mechanical Jar", "6-1/2\"", 6.50, 2.75, 86.0, "NC50", 6.50, 27_500.0, jarUp = 130.0, jarDown = 75.0, jarReset = 20.0, jarType = "Hydro-Mechanical"),
        heavySpec("jar_800_hm", PipeCategory.DRILLING_JAR, "8\" Hydro-Mechanical Jar", "8\"", 8.00, 2.813, 138.0, "6-5/8 REG", 8.00, 50_000.0, jarUp = 180.0, jarDown = 95.0, jarReset = 25.0, jarType = "Hydro-Mechanical"),

        // ============================================================
        // 5. COMPLETE BHA TOOLS (Motors, MWD/LWD, Stabilizers, Subs, Accelerators, Shock Subs, Reamers)
        // ============================================================
        heavySpec("bha_pdm_475", PipeCategory.BHA_SUB, "4-3/4\" PDM Mud Motor (7/8 Lobe)", "4-3/4\"", 4.75, 2.25, 50.0, "NC38", 4.75, 11_500.0),
        heavySpec("bha_pdm_675", PipeCategory.BHA_SUB, "6-3/4\" PDM Mud Motor (7/8 Lobe)", "6-3/4\"", 6.75, 3.00, 95.0, "NC50", 6.75, 29_000.0),
        heavySpec("bha_pdm_800", PipeCategory.BHA_SUB, "8\" PDM Mud Motor (5/6 Lobe)", "8\"", 8.00, 3.50, 140.0, "6-5/8 REG", 8.00, 48_000.0),
        heavySpec("bha_mwd_475", PipeCategory.BHA_SUB, "4-3/4\" MWD / LWD Collar", "4-3/4\"", 4.75, 2.50, 48.0, "NC38", 4.75, 11_000.0, grade = "P550-NM"),
        heavySpec("bha_mwd_675", PipeCategory.BHA_SUB, "6-3/4\" MWD / LWD Collar", "6-3/4\"", 6.75, 3.25, 92.0, "NC50", 6.75, 28_000.0, grade = "P550-NM"),
        heavySpec("bha_mwd_800", PipeCategory.BHA_SUB, "8\" MWD / LWD Collar", "8\"", 8.00, 3.50, 145.0, "6-5/8 REG", 8.00, 49_000.0, grade = "P550-NM"),
        heavySpec("bha_stab_600", PipeCategory.BHA_SUB, "6\" Integral Blade Stabilizer (IBS)", "6\"", 4.75, 2.25, 54.0, "NC38", 6.00, 11_500.0),
        heavySpec("bha_stab_850_nb", PipeCategory.BHA_SUB, "8-1/2\" Near-Bit Stabilizer (NBS)", "8-1/2\"", 6.50, 2.813, 102.0, "4-1/2 REG", 8.50, 25_000.0),
        heavySpec("bha_stab_850_str", PipeCategory.BHA_SUB, "8-1/2\" String Stabilizer (IBS)", "8-1/2\"", 6.50, 2.813, 98.0, "NC46", 8.50, 26_500.0),
        heavySpec("bha_stab_1225_str", PipeCategory.BHA_SUB, "12-1/4\" String Stabilizer (IBS)", "12-1/4\"", 8.00, 2.813, 165.0, "6-5/8 REG", 12.25, 52_000.0),
        heavySpec("bha_xo_nc50_nc46", PipeCategory.BHA_SUB, "Cross-Over Sub (NC50 × NC46)", "6-1/2\"", 6.50, 2.813, 82.0, "NC50/NC46", 6.50, 26_500.0),
        heavySpec("bha_xo_nc46_nc38", PipeCategory.BHA_SUB, "Cross-Over Sub (NC46 × NC38)", "5\"", 5.00, 2.250, 52.0, "NC46/NC38", 5.00, 12_500.0),
        heavySpec("bha_xo_658_nc50", PipeCategory.BHA_SUB, "Cross-Over Sub (6-5/8 REG × NC50)", "8\"", 8.00, 2.813, 132.0, "6-5/8 REG", 8.00, 31_000.0),
        heavySpec("bha_float_650", PipeCategory.BHA_SUB, "6-1/2\" Float Sub (Bit Sub)", "6-1/2\"", 6.50, 2.813, 88.0, "4-1/2 REG", 6.50, 25_000.0),
        heavySpec("bha_accel_650", PipeCategory.BHA_SUB, "6-1/2\" Jar Accelerator / Intensifier", "6-1/2\"", 6.50, 2.50, 84.0, "NC50", 6.50, 27_000.0),
        heavySpec("bha_shock_650", PipeCategory.BHA_SUB, "6-1/2\" Drilling Shock Sub", "6-1/2\"", 6.50, 2.50, 86.0, "NC46", 6.50, 26_000.0),
        heavySpec("bha_reamer_850", PipeCategory.BHA_SUB, "8-1/2\" 3-Point Roller Reamer", "8-1/2\"", 6.50, 2.813, 108.0, "NC46", 8.50, 26_500.0),

        // ============================================================
        // 6. CASING CATALOG (API 5CT: 4-1/2" to 20")
        // ============================================================
        casingSpec("csg_450_116", "4-1/2\"", 4.500, 11.6, 4.000, 3.875, "L-80", 80_000.0),
        casingSpec("csg_550_170", "5-1/2\"", 5.500, 17.0, 4.892, 4.767, "P-110", 110_000.0),
        casingSpec("csg_700_290", "7\"", 7.000, 29.0, 6.184, 6.059, "P-110", 110_000.0),
        casingSpec("csg_9625_470", "9-5/8\"", 9.625, 47.0, 8.681, 8.525, "P-110", 110_000.0),
        casingSpec("csg_9625_535", "9-5/8\"", 9.625, 53.5, 8.535, 8.379, "P-110", 110_000.0),
        casingSpec("csg_13375_680", "13-3/8\"", 13.375, 68.0, 12.415, 12.259, "N-80", 80_000.0),
        casingSpec("csg_20000_940", "20\"", 20.000, 94.0, 19.124, 18.936, "J-55", 55_000.0),

        // ============================================================
        // 7. BITS & OPEN HOLE SIZES
        // ============================================================
        bitHoleSpec("bit_600_pdc", "6\"", 6.000, "PDC Drill Bit"),
        bitHoleSpec("bit_850_pdc", "8-1/2\"", 8.500, "PDC Drill Bit"),
        bitHoleSpec("bit_850_tri", "8-1/2\"", 8.500, "Tricone Roller Bit"),
        bitHoleSpec("bit_1225_pdc", "12-1/4\"", 12.250, "PDC Drill Bit"),
        bitHoleSpec("oh_600", "6\"", 6.000),
        bitHoleSpec("oh_6125", "6-1/8\"", 6.125),
        bitHoleSpec("oh_850", "8-1/2\"", 8.500),
        bitHoleSpec("oh_1225", "12-1/4\"", 12.250),
        bitHoleSpec("oh_1600", "16\"", 16.000),
        bitHoleSpec("oh_1750", "17-1/2\"", 17.500)
    )

    fun toSection(spec: TubularSpec, orderFromBit: Int, lengthFt: Double, wear: WearClass = WearClass.PREMIUM_80): DrillStringSection =
        DrillStringSection(
            id = "${spec.id}_sec_$orderFromBit",
            orderFromBit = orderFromBit,
            name = spec.name,
            category = spec.category,
            lengthFt = lengthFt,
            odIn = spec.odIn,
            idIn = spec.idIn,
            nominalWeightPpf = spec.nominalWeightPpf,
            grade = spec.grade,
            minYieldPsi = spec.minYieldPsi,
            wearClass = wear,
            areaNewSqIn = spec.areaNewSqIn,
            areaPremiumSqIn = spec.areaPremiumSqIn,
            areaClass2SqIn = spec.areaClass2SqIn,
            tensilePremiumLbs = spec.tensilePremiumLbs,
            torsionalPremiumFtLbs = spec.torsionalPremiumFtLbs,
            makeUpTorqueFtLbs = spec.makeUpTorqueFtLbs,
            toolJointType = spec.toolJointType,
            jarUpTripKlb = spec.jarUpTripKlb,
            jarDownTripKlb = spec.jarDownTripKlb,
            jarResetLoadKlb = spec.jarResetLoadKlb
        )

    fun defaultBhaTemplates(): List<BhaTemplate> {
        val cat = defaultTubularCatalog().associateBy { it.id }
        return listOf(
            BhaTemplate(
                id = "bha_85_dir",
                name = "8-1/2\" Directional Motor + MWD + 6-1/2\" Jar",
                description = "PDC Bit + 6-3/4\" PDM + MWD + NMDC + 6-1/2\" DC + Lower HWDP + Jar + Upper HWDP",
                sections = listOf(
                    toSection(cat.getValue("bit_850_pdc"), 0, 1.0),
                    toSection(cat.getValue("bha_pdm_675"), 1, 28.0),
                    toSection(cat.getValue("bha_mwd_675"), 2, 31.0),
                    toSection(cat.getValue("nmdc_650"), 3, 60.0),
                    toSection(cat.getValue("dc_650"), 4, 240.0),
                    toSection(cat.getValue("hwdp_50_spiral"), 5, 270.0),
                    toSection(cat.getValue("jar_650_hyd"), 6, 30.0),
                    toSection(cat.getValue("hwdp_50_std"), 7, 270.0)
                )
            ),
            BhaTemplate(
                id = "bha_60_slim",
                name = "6\" Slimhole Directional BHA (3-1/2\" String)",
                description = "6\" PDC + 4-3/4\" PDM + MWD + 4-3/4\" DC + 3-1/2\" HWDP + 4-3/4\" Jar",
                sections = listOf(
                    toSection(cat.getValue("bit_600_pdc"), 0, 1.0),
                    toSection(cat.getValue("bha_pdm_475"), 1, 24.0),
                    toSection(cat.getValue("bha_mwd_475"), 2, 30.0),
                    toSection(cat.getValue("dc_475_spiral"), 3, 270.0),
                    toSection(cat.getValue("hwdp_35_spiral"), 4, 240.0),
                    toSection(cat.getValue("jar_475_hyd"), 5, 25.0),
                    toSection(cat.getValue("hwdp_35_std"), 6, 180.0)
                )
            ),
            BhaTemplate(
                id = "bha_1225_int",
                name = "12-1/4\" Intermediate BHA + 8\" Hydro-Mech Jar",
                description = "12-1/4\" PDC + 8\" PDM + 12-1/4\" Stab + 8\" DC + 5-1/2\" HWDP + 8\" HM Jar",
                sections = listOf(
                    toSection(cat.getValue("bit_1225_pdc"), 0, 1.5),
                    toSection(cat.getValue("bha_pdm_800"), 1, 30.0),
                    toSection(cat.getValue("bha_stab_1225_str"), 2, 6.0),
                    toSection(cat.getValue("dc_800"), 3, 420.0),
                    toSection(cat.getValue("hwdp_55_std"), 4, 300.0),
                    toSection(cat.getValue("jar_800_hm"), 5, 30.0),
                    toSection(cat.getValue("hwdp_55_std"), 6, 300.0)
                )
            )
        )
    }

    /**
     * 3 Realistic Pre-Loaded Field Cases covering Differential Sticking, Mechanical Keyseat, and Pack-Off.
     */
    fun defaultWellCases(): List<WellCaseState> {
        val cat = defaultTubularCatalog().associateBy { it.id }

        // CASE 1: Differential Sticking in Deviated OBM Well (NWD-14H)
        val case1String = listOf(
            toSection(cat.getValue("bit_850_pdc"), 0, 1.0),
            toSection(cat.getValue("bha_pdm_675"), 1, 29.0),
            toSection(cat.getValue("bha_mwd_675"), 2, 30.0),
            toSection(cat.getValue("dc_650"), 3, 360.0),
            toSection(cat.getValue("hwdp_50_spiral"), 4, 300.0),
            toSection(cat.getValue("jar_650_hyd"), 5, 30.0),
            toSection(cat.getValue("hwdp_50_std"), 6, 300.0),
            toSection(cat.getValue("dp_500_195_s135"), 7, 11_450.0)
        )
        val now = System.currentTimeMillis()
        val case1 = WellCaseState(
            id = "case_diff_nwd14h",
            name = "NWD-14H — Differential Sticking (OBM)",
            description = "Deviated 8-1/2\" hole in permeable sandstone, stuck static during survey with full circulation.",
            metadata = ReportMetadata(
                companyName = "DeepHorizon Drilling Co.",
                rigName = "Rig #42 (2000 HP)",
                wellName = "NWD-14H SideTrack",
                fieldName = "Western Desert Block-4",
                drillerName = "M. Hassan",
                toolpusherName = "K. Mansour",
                drillingEngineerName = "Eng. Ali",
                companyManName = "R. Sterling"
            ),
            wellbore = WellboreGeometry(
                bitDepthMdFt = 12_500.0,
                casingOdIn = 9.625,
                casingIdIn = 8.681,
                casingShoeMdFt = 9_200.0,
                kopOrWindowMdFt = 6_500.0,
                openHoleSizeIn = 8.5,
                mudType = MudType.OBM,
                mudWeightPpg = 12.2,
                travelingBlockWeightKlb = 42.0,
                porePressurePpg = 10.6,
                frictionFactorMu = 0.22,
                useAutoDragFromMu = true,
                manualHoleDragKlb = 24.0
            ),
            surveys = listOf(
                SurveyStation("s1", 0.0, 0.0, 0.0),
                SurveyStation("s2", 6_500.0, 0.0, 0.0),
                SurveyStation("s3", 7_500.0, 18.0, 125.0),
                SurveyStation("s4", 8_500.0, 34.0, 130.0),
                SurveyStation("s5", 9_200.0, 38.0, 132.0),
                SurveyStation("s6", 11_000.0, 38.0, 132.0),
                SurveyStation("s7", 12_500.0, 37.5, 133.0)
            ),
            drillString = case1String,
            freePointInput = FreePointInput(
                readings = listOf(
                    StretchReading("r1", 230.0, 0.0),
                    StretchReading("r2", 280.0, 48.2),
                    StretchReading("r3", 330.0, 96.8),
                    StretchReading("r4", 380.0, 145.1)
                ),
                appliedSurfaceTorqueFtLbs = 9_500.0,
                warningMopPercent = 85.0,
                maxMopPercent = 90.0,
                activeSafetyWearClass = WearClass.PREMIUM_80
            ),
            pillAndJarInput = PillAndJarInput(
                pillDensityPpg = 10.2,
                pillType = PillChemicalType.OBM_SURFACTANT_PILL,
                coverAboveStuckOrBhaFt = 300.0,
                casingSafetyMarginFt = 200.0,
                washoutExcessPercent = 20.0,
                pipeReserveBbl = 15.0,
                pumpOutputBblPerStroke = 0.118,
                surfaceLineVolumeBbl = 4.0,
                coverToFreePoint = true
            ),
            backOffInput = BackOffInput(
                targetBackOffMdFt = 10_200.0,
                desiredLeftHandTorqueFtLbs = 15_000.0,
                dragAllowanceKlb = 20.0
            ),
            diagnosticInput = DiagnosticInput(
                circulation = CirculationStatus.FREE,
                rotation = RotationStatus.IMPOSSIBLE,
                lastOperation = LastOperation.STATIC,
                formation = FormationType.SANDSTONE,
                highOverbalance = true,
                highDoglegPresent = false,
                cuttingsIncreaseObserved = false
            ),
            stuckStartTimeMillis = now - 3 * 3600_000L,
            incidentLog = listOf(
                IncidentEvent("ev1", now - 3 * 3600_000L, IncidentEventType.STUCK_OCCURRED, "String became static during survey at 12,500 ft MD; full circulation maintained."),
                IncidentEvent("ev2", now - 2 * 3600_000L, IncidentEventType.STRETCH_TEST, "4-point stretch test completed (230–380 klb, R² = 0.9999).")
            )
        )

        // CASE 2: Mechanical Keyseat during POOH (Offshore Block-9)
        val case2String = listOf(
            toSection(cat.getValue("bit_850_pdc"), 0, 1.0),
            toSection(cat.getValue("dc_650"), 1, 539.0),
            toSection(cat.getValue("jar_650_hm"), 2, 30.0),
            toSection(cat.getValue("hwdp_50_std"), 3, 450.0),
            toSection(cat.getValue("dp_500_195_g105"), 4, 9_480.0)
        )
        val case2 = WellCaseState(
            id = "case_mech_keyseat",
            name = "Offshore B9-07 — Mechanical Keyseat (POOH)",
            description = "Stuck pulling BHA into 4.2°/100ft dogleg near KOP; free circulation, restricted rotation.",
            metadata = ReportMetadata(
                companyName = "Delta Offshore Operations",
                rigName = "Jack-Up Rig Zenith-3",
                wellName = "B9-07 Appraisal",
                fieldName = "Mediterranean Block-9"
            ),
            wellbore = WellboreGeometry(
                bitDepthMdFt = 10_500.0,
                casingOdIn = 9.625,
                casingIdIn = 8.535,
                casingShoeMdFt = 7_000.0,
                kopOrWindowMdFt = 5_500.0,
                openHoleSizeIn = 8.5,
                mudType = MudType.SBM,
                mudWeightPpg = 11.4,
                travelingBlockWeightKlb = 38.0,
                porePressurePpg = 10.2,
                frictionFactorMu = 0.28,
                useAutoDragFromMu = true,
                manualHoleDragKlb = 28.0
            ),
            surveys = listOf(
                SurveyStation("k1", 0.0, 0.0, 0.0),
                SurveyStation("k2", 5_500.0, 0.0, 0.0),
                SurveyStation("k3", 6_500.0, 42.0, 210.0),
                SurveyStation("k4", 8_500.0, 44.0, 215.0),
                SurveyStation("k5", 10_500.0, 44.0, 215.0)
            ),
            drillString = case2String,
            freePointInput = FreePointInput(
                readings = listOf(
                    StretchReading("r1", 190.0, 0.0),
                    StretchReading("r2", 240.0, 29.0),
                    StretchReading("r3", 290.0, 58.2)
                ),
                appliedSurfaceTorqueFtLbs = 4_000.0
            ),
            pillAndJarInput = PillAndJarInput(
                pillDensityPpg = 11.0,
                pillType = PillChemicalType.OBM_SURFACTANT_PILL
            ),
            backOffInput = BackOffInput(
                targetBackOffMdFt = 6_200.0,
                desiredLeftHandTorqueFtLbs = 12_000.0,
                dragAllowanceKlb = 18.0
            ),
            diagnosticInput = DiagnosticInput(
                circulation = CirculationStatus.FREE,
                rotation = RotationStatus.RESTRICTED,
                lastOperation = LastOperation.POOH,
                formation = FormationType.CARBONATE,
                highOverbalance = false,
                highDoglegPresent = true,
                cuttingsIncreaseObserved = false
            )
        )

        // CASE 3: Pack-Off / Reactive Shale (WBM)
        val case3String = listOf(
            toSection(cat.getValue("bit_850_tri"), 0, 1.0),
            toSection(cat.getValue("dc_650"), 1, 449.0),
            toSection(cat.getValue("jar_650_hyd"), 2, 30.0),
            toSection(cat.getValue("hwdp_50_std"), 3, 360.0),
            toSection(cat.getValue("dp_500_195_x95"), 4, 8_160.0)
        )
        val case3 = WellCaseState(
            id = "case_packoff_shale",
            name = "Shale Basin-3 — Pack-Off / Bridge (WBM)",
            description = "Lost circulation (plugged annulus) in reactive shale with splintery cavings observed at shakers.",
            metadata = ReportMetadata(
                companyName = "Sahara Energy Exploration",
                rigName = "Land Rig #18",
                wellName = "SB-03 Development",
                fieldName = "South Basin"
            ),
            wellbore = WellboreGeometry(
                bitDepthMdFt = 9_000.0,
                casingOdIn = 9.625,
                casingIdIn = 8.681,
                casingShoeMdFt = 6_800.0,
                kopOrWindowMdFt = 4_500.0,
                openHoleSizeIn = 8.5,
                mudType = MudType.WBM,
                mudWeightPpg = 11.8,
                travelingBlockWeightKlb = 34.0,
                porePressurePpg = 11.1,
                frictionFactorMu = 0.30,
                useAutoDragFromMu = false,
                manualHoleDragKlb = 30.0
            ),
            surveys = listOf(
                SurveyStation("p1", 0.0, 0.0, 0.0),
                SurveyStation("p2", 4_500.0, 2.0, 90.0),
                SurveyStation("p3", 7_000.0, 15.0, 95.0),
                SurveyStation("p4", 9_000.0, 18.0, 95.0)
            ),
            drillString = case3String,
            freePointInput = FreePointInput(
                readings = listOf(
                    StretchReading("r1", 170.0, 0.0),
                    StretchReading("r2", 220.0, 35.8),
                    StretchReading("r3", 270.0, 71.5)
                ),
                appliedSurfaceTorqueFtLbs = 6_000.0
            ),
            pillAndJarInput = PillAndJarInput(
                pillDensityPpg = 11.5,
                pillType = PillChemicalType.WEIGHTED_PILL
            ),
            backOffInput = BackOffInput(
                targetBackOffMdFt = 7_500.0,
                desiredLeftHandTorqueFtLbs = 11_000.0,
                dragAllowanceKlb = 25.0
            ),
            diagnosticInput = DiagnosticInput(
                circulation = CirculationStatus.IMPOSSIBLE,
                rotation = RotationStatus.IMPOSSIBLE,
                lastOperation = LastOperation.DRILLING,
                formation = FormationType.SHALE,
                highOverbalance = false,
                highDoglegPresent = false,
                cuttingsIncreaseObserved = true
            )
        )

        return listOf(case1, case2, case3)
    }
}

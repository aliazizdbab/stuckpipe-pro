package com.stuckpipe.pro.data.local

import com.stuckpipe.pro.domain.model.BackOffInput
import com.stuckpipe.pro.domain.model.BhaTemplate
import com.stuckpipe.pro.domain.model.CirculationStatus
import com.stuckpipe.pro.domain.model.DiagnosticInput
import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.FormationType
import com.stuckpipe.pro.domain.model.FreePointInput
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
 * Comprehensive API RP 7G / API 5CT / DS-1 pre-populated oilfield tubular catalog
 * plus 3 realistic pre-loaded well scenarios and reusable BHA templates.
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
        mutFtLbs: Double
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

        return TubularSpec(
            id = id,
            category = PipeCategory.DRILL_PIPE,
            name = "$sizeLabel ${"%.2f".format(nomWt)}# $grade DP",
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
        jarUp: Double = 0.0,
        jarDown: Double = 0.0,
        jarReset: Double = 0.0,
        jarType: String = ""
    ): TubularSpec {
        val wall = (od - idIn) / 2.0
        val area = (PI / 4.0) * (od * od - idIn * idIn)
        val yieldPsi = 110_000.0
        val j = (PI / 32.0) * (od * od * od * od - idIn * idIn * idIn * idIn)
        val q = 0.096167 * (j / od) * yieldPsi
        val intCap = (idIn * idIn) / 1029.4
        val closedDisp = (od * od) / 1029.4

        return TubularSpec(
            id = id,
            category = category,
            name = name,
            sizeLabel = sizeLabel,
            nominalWeightPpf = nomWt,
            grade = "AISI-4145H",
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

    private fun bitHoleSpec(id: String, sizeLabel: String, diaIn: Double): TubularSpec =
        TubularSpec(
            id = id,
            category = PipeCategory.BIT_HOLE,
            name = "$sizeLabel Open Hole / Bit",
            sizeLabel = sizeLabel,
            nominalWeightPpf = 0.0,
            grade = "API",
            minYieldPsi = 0.0,
            odIn = diaIn,
            idIn = diaIn,
            wallThicknessIn = 0.0,
            areaNewSqIn = (PI / 4.0) * diaIn * diaIn,
            areaPremiumSqIn = (PI / 4.0) * diaIn * diaIn,
            areaClass2SqIn = (PI / 4.0) * diaIn * diaIn,
            tensileNewLbs = 0.0,
            tensilePremiumLbs = 0.0,
            tensileClass2Lbs = 0.0,
            torsionalNewFtLbs = 0.0,
            torsionalPremiumFtLbs = 0.0,
            internalCapBblPerFt = (diaIn * diaIn) / 1029.4,
            closedEndDispBblPerFt = 0.0,
            openEndDispBblPerFt = 0.0
        )

    fun defaultTubularCatalog(): List<TubularSpec> = listOf(
        // --- DRILL PIPE (2-3/8" through 6-5/8", E-75, X-95, G-105, S-135) ---
        dpSpec("dp_238_665_e75", "2-3/8\"", 2.375, 1.815, 6.65, "E-75", 75_000.0, "NC26", 3.375, 1.750, 4_600.0),
        dpSpec("dp_278_104_e75", "2-7/8\"", 2.875, 2.151, 10.40, "E-75", 75_000.0, "NC31", 4.125, 2.125, 6_800.0),
        dpSpec("dp_278_104_s135", "2-7/8\"", 2.875, 2.151, 10.40, "S-135", 135_000.0, "NC31", 4.125, 2.000, 9_500.0),
        dpSpec("dp_312_133_e75", "3-1/2\"", 3.500, 2.764, 13.30, "E-75", 75_000.0, "NC38", 4.750, 2.688, 9_900.0),
        dpSpec("dp_312_133_x95", "3-1/2\"", 3.500, 2.764, 13.30, "X-95", 95_000.0, "NC38", 5.000, 2.563, 12_200.0),
        dpSpec("dp_312_133_g105", "3-1/2\"", 3.500, 2.764, 13.30, "G-105", 105_000.0, "NC38", 5.000, 2.438, 13_400.0),
        dpSpec("dp_312_155_s135", "3-1/2\"", 3.500, 2.602, 15.50, "S-135", 135_000.0, "NC38", 5.000, 2.125, 15_600.0),
        dpSpec("dp_400_140_g105", "4\"", 4.000, 3.340, 14.00, "G-105", 105_000.0, "NC40", 5.250, 2.813, 15_200.0),
        dpSpec("dp_412_166_e75", "4-1/2\"", 4.500, 3.826, 16.60, "E-75", 75_000.0, "NC46", 6.250, 3.250, 18_500.0),
        dpSpec("dp_412_166_g105", "4-1/2\"", 4.500, 3.826, 16.60, "G-105", 105_000.0, "NC46", 6.250, 3.000, 22_000.0),
        dpSpec("dp_412_200_s135", "4-1/2\"", 4.500, 3.640, 20.00, "S-135", 135_000.0, "NC46", 6.250, 2.750, 25_000.0),
        dpSpec("dp_500_195_e75", "5\"", 5.000, 4.276, 19.50, "E-75", 75_000.0, "NC50", 6.375, 3.750, 21_500.0),
        dpSpec("dp_500_195_x95", "5\"", 5.000, 4.276, 19.50, "X-95", 95_000.0, "NC50", 6.500, 3.500, 24_800.0),
        dpSpec("dp_500_195_g105", "5\"", 5.000, 4.276, 19.50, "G-105", 105_000.0, "NC50", 6.625, 3.250, 26_500.0),
        dpSpec("dp_500_195_s135", "5\"", 5.000, 4.276, 19.50, "S-135", 135_000.0, "NC50", 6.625, 3.000, 29_500.0),
        dpSpec("dp_500_256_s135", "5\"", 5.000, 4.000, 25.60, "S-135", 135_000.0, "NC50", 6.625, 2.750, 33_000.0),
        dpSpec("dp_512_219_g105", "5-1/2\"", 5.500, 4.778, 21.90, "G-105", 105_000.0, "5-1/2 FH", 7.000, 3.750, 34_000.0),
        dpSpec("dp_512_247_s135", "5-1/2\"", 5.500, 4.670, 24.70, "S-135", 135_000.0, "5-1/2 FH", 7.250, 3.500, 39_000.0),
        dpSpec("dp_658_277_s135", "6-5/8\"", 6.625, 5.901, 27.70, "S-135", 135_000.0, "NC56", 8.000, 4.750, 48_000.0),

        // --- HWDP (Standard & Spiral 3.5" - 5.5") ---
        heavySpec("hwdp_35_std", PipeCategory.HWDP, "3-1/2\" Standard HWDP", "3-1/2\"", 3.5, 2.063, 25.3, "NC38", 4.75, 11_500.0),
        heavySpec("hwdp_45_std", PipeCategory.HWDP, "4-1/2\" Standard HWDP", "4-1/2\"", 4.5, 2.750, 41.0, "NC46", 6.25, 21_000.0),
        heavySpec("hwdp_50_std", PipeCategory.HWDP, "5\" Standard HWDP", "5\"", 5.0, 3.000, 49.3, "NC50", 6.625, 29_400.0),
        heavySpec("hwdp_50_spiral", PipeCategory.HWDP, "5\" Spiral HWDP", "5\"", 5.0, 3.000, 47.0, "NC50", 6.625, 29_400.0),
        heavySpec("hwdp_55_std", PipeCategory.HWDP, "5-1/2\" Standard HWDP", "5-1/2\"", 5.5, 3.250, 57.0, "5-1/2 FH", 7.25, 36_500.0),

        // --- DRILL COLLARS (DC) ---
        heavySpec("dc_475", PipeCategory.DRILL_COLLAR, "4-3/4\" Slick DC", "4-3/4\"", 4.75, 2.250, 46.8, "NC38", 4.75, 11_000.0),
        heavySpec("dc_650", PipeCategory.DRILL_COLLAR, "6-1/2\" Spiral DC", "6-1/2\"", 6.50, 2.813, 88.0, "NC46", 6.50, 26_500.0),
        heavySpec("dc_800", PipeCategory.DRILL_COLLAR, "8\" Spiral DC", "8\"", 8.00, 2.813, 147.0, "6-5/8 REG", 8.00, 53_000.0),
        heavySpec("dc_950", PipeCategory.DRILL_COLLAR, "9-1/2\" Slick DC", "9-1/2\"", 9.50, 3.000, 217.0, "7-5/8 REG", 9.50, 88_000.0),

        // --- DRILLING JARS (Hydraulic & Hydro-Mechanical) ---
        heavySpec("jar_475_hyd", PipeCategory.DRILLING_JAR, "4-3/4\" Hydraulic Drilling Jar", "4-3/4\"", 4.75, 2.00, 45.0, "NC38", 4.75, 11_000.0, jarUp = 75.0, jarDown = 45.0, jarReset = 12.0, jarType = "Hydraulic"),
        heavySpec("jar_650_hyd", PipeCategory.DRILLING_JAR, "6-1/2\" Hydraulic Drilling Jar", "6-1/2\"", 6.50, 2.75, 85.0, "NC46", 6.50, 26_000.0, jarUp = 115.0, jarDown = 65.0, jarReset = 18.0, jarType = "Hydraulic"),
        heavySpec("jar_650_hm", PipeCategory.DRILLING_JAR, "6-1/2\" Hydro-Mechanical Jar", "6-1/2\"", 6.50, 2.75, 86.0, "NC50", 6.50, 27_500.0, jarUp = 130.0, jarDown = 75.0, jarReset = 20.0, jarType = "Hydro-Mechanical"),
        heavySpec("jar_800_hm", PipeCategory.DRILLING_JAR, "8\" Hydro-Mechanical Jar", "8\"", 8.00, 2.813, 138.0, "6-5/8 REG", 8.00, 50_000.0, jarUp = 180.0, jarDown = 95.0, jarReset = 25.0, jarType = "Hydro-Mechanical"),

        // --- CASING CATALOG (API 5CT: 4-1/2" to 20") ---
        casingSpec("csg_450_116", "4-1/2\"", 4.500, 11.6, 4.000, 3.875, "L-80", 80_000.0),
        casingSpec("csg_550_170", "5-1/2\"", 5.500, 17.0, 4.892, 4.767, "P-110", 110_000.0),
        casingSpec("csg_700_290", "7\"", 7.000, 29.0, 6.184, 6.059, "P-110", 110_000.0),
        casingSpec("csg_9625_470", "9-5/8\"", 9.625, 47.0, 8.681, 8.525, "P-110", 110_000.0),
        casingSpec("csg_9625_535", "9-5/8\"", 9.625, 53.5, 8.535, 8.379, "P-110", 110_000.0),
        casingSpec("csg_13375_680", "13-3/8\"", 13.375, 68.0, 12.415, 12.259, "N-80", 80_000.0),
        casingSpec("csg_20000_940", "20\"", 20.000, 94.0, 19.124, 18.936, "J-55", 55_000.0),

        // --- BIT / OPEN HOLE SIZES ---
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
                name = "8-1/2\" Directional Rotary BHA + 6-1/2\" Jar",
                description = "360 ft 6-1/2\" DC + 270 ft Lower HWDP + 30 ft Hydraulic Jar + 270 ft Upper HWDP",
                sections = listOf(
                    toSection(cat.getValue("dc_650"), 0, 360.0),
                    toSection(cat.getValue("hwdp_50_spiral"), 1, 270.0),
                    toSection(cat.getValue("jar_650_hyd"), 2, 30.0),
                    toSection(cat.getValue("hwdp_50_std"), 3, 270.0)
                )
            ),
            BhaTemplate(
                id = "bha_1225_int",
                name = "12-1/4\" Intermediate BHA + 8\" Hydro-Mech Jar",
                description = "450 ft 8\" DC + 300 ft 5-1/2\" HWDP + 30 ft 8\" HM Jar + 300 ft Upper HWDP",
                sections = listOf(
                    toSection(cat.getValue("dc_800"), 0, 450.0),
                    toSection(cat.getValue("hwdp_55_std"), 1, 300.0),
                    toSection(cat.getValue("jar_800_hm"), 2, 30.0),
                    toSection(cat.getValue("hwdp_55_std"), 3, 300.0)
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
            toSection(cat.getValue("dc_650"), 0, 420.0),
            toSection(cat.getValue("hwdp_50_spiral"), 1, 300.0),
            toSection(cat.getValue("jar_650_hyd"), 2, 30.0),
            toSection(cat.getValue("hwdp_50_std"), 3, 300.0),
            toSection(cat.getValue("dp_500_195_s135"), 4, 11_450.0)
        )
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
            )
        )

        // CASE 2: Mechanical Keyseat during POOH (Offshore Block-9)
        val case2String = listOf(
            toSection(cat.getValue("dc_650"), 0, 540.0),
            toSection(cat.getValue("jar_650_hm"), 1, 30.0),
            toSection(cat.getValue("hwdp_50_std"), 2, 450.0),
            toSection(cat.getValue("dp_500_195_g105"), 3, 9_480.0)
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
                SurveyStation("k3", 6_500.0, 42.0, 210.0), // 4.2 deg/100ft dogleg!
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
            toSection(cat.getValue("dc_650"), 0, 450.0),
            toSection(cat.getValue("jar_650_hyd"), 1, 30.0),
            toSection(cat.getValue("hwdp_50_std"), 2, 360.0),
            toSection(cat.getValue("dp_500_195_x95"), 3, 8_160.0)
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

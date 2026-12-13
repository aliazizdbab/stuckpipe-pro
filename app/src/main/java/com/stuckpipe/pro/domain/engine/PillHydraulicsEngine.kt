package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.domain.model.ComputedSurveyPoint
import com.stuckpipe.pro.domain.model.FieldShortcut
import com.stuckpipe.pro.domain.model.FormulaStep
import com.stuckpipe.pro.domain.model.JarResult
import com.stuckpipe.pro.domain.model.LiveSubstitutionSheet
import com.stuckpipe.pro.domain.model.MappedStringSection
import com.stuckpipe.pro.domain.model.MudType
import com.stuckpipe.pro.domain.model.PillAndJarInput
import com.stuckpipe.pro.domain.model.PillChemicalType
import com.stuckpipe.pro.domain.model.PillResult
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.PressureProfilePoint
import com.stuckpipe.pro.domain.model.SafetyStatus
import com.stuckpipe.pro.domain.model.VarColorTag
import com.stuckpipe.pro.domain.model.VariableChip
import com.stuckpipe.pro.domain.model.WellboreGeometry
import kotlin.math.ceil

object PillHydraulicsEngine {
    const val ANNULAR_CONSTANT = 1029.4
    const val HYDROSTATIC_CONSTANT = 0.052

    fun annularCapBblPerFt(holeOrCasingIdIn: Double, pipeOdIn: Double): Double =
        ((holeOrCasingIdIn * holeOrCasingIdIn) - (pipeOdIn * pipeOdIn)).coerceAtLeast(0.0) / ANNULAR_CONSTANT

    fun internalCapBblPerFt(pipeIdIn: Double): Double =
        (pipeIdIn * pipeIdIn).coerceAtLeast(0.0) / ANNULAR_CONSTANT

    fun calculatePill(
        input: PillAndJarInput,
        mappedString: List<MappedStringSection>,
        trajectory: List<ComputedSurveyPoint>,
        wellbore: WellboreGeometry,
        freePointMdFt: Double,
        unitSystem: UnitSystem = UnitSystem.US_OILFIELD
    ): PillResult {
        val tdMd = wellbore.bitDepthMdFt
        val shoeMd = wellbore.casingShoeMdFt
        val ohDia = wellbore.openHoleSizeIn
        val csgId = wellbore.casingIdIn

        // Determine BHA top (all DC, BHA_SUB, JAR, HWDP at bottom)
        val bhaSections = mappedString.filter {
            it.section.category != PipeCategory.DRILL_PIPE
        }
        val bhaTopMd = bhaSections.minOfOrNull { it.topMdFt } ?: (tdMd - 600.0).coerceAtLeast(0.0)

        // Target top of pill in annulus
        val baseCoverTopMd = if (input.coverToFreePoint && freePointMdFt > 0.0 && freePointMdFt < tdMd) {
            minOf(freePointMdFt, bhaTopMd) - input.coverAboveStuckOrBhaFt
        } else {
            bhaTopMd - input.coverAboveStuckOrBhaFt
        }

        // Apply casing safety margin if pill approaches or enters casing shoe
        val pillTopMd = if (baseCoverTopMd < shoeMd) {
            minOf(baseCoverTopMd, shoeMd - input.casingSafetyMarginFt).coerceAtLeast(0.0)
        } else {
            baseCoverTopMd.coerceAtLeast(0.0)
        }

        var bhaAnnVol = 0.0
        var openHoleDpAnnVol = 0.0
        var casingAnnVol = 0.0
        var stringInternalVol = 0.0

        val washoutFactor = 1.0 + (input.washoutExcessPercent.coerceAtLeast(0.0) / 100.0)

        for (ms in mappedString) {
            stringInternalVol += ms.lengthFt * internalCapBblPerFt(ms.section.idIn)

            // Overlap of this section with pill zone [pillTopMd, tdMd]
            val pTop = maxOf(ms.topMdFt, pillTopMd)
            val pBot = minOf(ms.bottomMdFt, tdMd)
            if (pBot <= pTop) continue

            // Split into inside-casing portion [pTop, min(pBot, shoeMd)] and open-hole portion [max(pTop, shoeMd), pBot]
            if (pTop < shoeMd) {
                val csgBot = minOf(pBot, shoeMd)
                val lenCsg = (csgBot - pTop).coerceAtLeast(0.0)
                casingAnnVol += lenCsg * annularCapBblPerFt(csgId, ms.section.odIn)
            }
            if (pBot > shoeMd) {
                val ohTop = maxOf(pTop, shoeMd)
                val lenOh = (pBot - ohTop).coerceAtLeast(0.0)
                val cap = annularCapBblPerFt(ohDia, ms.section.odIn)
                if (ms.section.category == PipeCategory.DRILL_PIPE) {
                    openHoleDpAnnVol += lenOh * cap
                } else {
                    bhaAnnVol += lenOh * cap
                }
            }
        }

        val totalAnnularWithWashout = (bhaAnnVol + openHoleDpAnnVol) * washoutFactor + casingAnnVol
        val totalPillVolumeBbl = totalAnnularWithWashout + input.pipeReserveBbl.coerceAtLeast(0.0)
        // Displacement volume = String Internal Volume + Surface Lines - Pipe Reserve left inside pipe
        val displacementVolBbl = (stringInternalVol + input.surfaceLineVolumeBbl - input.pipeReserveBbl).coerceAtLeast(0.0)

        val pumpOut = input.pumpOutputBblPerStroke.coerceAtLeast(0.001)
        val pillStrokes = ceil(totalPillVolumeBbl / pumpOut).toInt()
        val dispStrokes = ceil(displacementVolBbl / pumpOut).toInt()

        // Hydrostatic Well Control Check using TVD from Minimum Curvature
        val (tdTvd, _) = MinimumCurvatureEngine.interpolateAtMd(trajectory, tdMd)
        val (pillTopTvd, _) = MinimumCurvatureEngine.interpolateAtMd(trajectory, pillTopMd)
        val pillDeltaTvd = (tdTvd - pillTopTvd).coerceAtLeast(0.0)

        val originalBhp = HYDROSTATIC_CONSTANT * wellbore.mudWeightPpg * tdTvd
        val deltaPh = HYDROSTATIC_CONSTANT * (wellbore.mudWeightPpg - input.pillDensityPpg) * pillDeltaTvd
        val pillBhp = originalBhp - deltaPh
        val porePressureTd = HYDROSTATIC_CONSTANT * wellbore.porePressurePpg * tdTvd
        val overbalanceAfter = pillBhp - porePressureTd

        val wellControlRisk = when {
            overbalanceAfter < 0.0 -> SafetyStatus.CRITICAL
            overbalanceAfter < 150.0 -> SafetyStatus.CAUTION
            else -> SafetyStatus.SAFE
        }

        // Mud compatibility guardrail
        val mudCompatWarning: BiText? = when {
            (wellbore.mudType == MudType.OBM || wellbore.mudType == MudType.SBM) &&
                input.pillType == PillChemicalType.WATER_OR_ACID_PILL -> BiText(
                "تحذير توافق طين الحفر: استخدام سائل مائي/حمضي في بئر OBM/SBM قد يسبب مستحلبات لزجة (Emulsion) أو تبلل مائي للصخور وتفاقم الاستعصاء! يُنصح بـ OBM Surfactant Pill أو فاصل عازل (Spacer) محسوب.",
                "MUD COMPATIBILITY WARNING: Water/Acid pill in OBM/SBM risks severe water-in-oil emulsion and shale destabilization! Use an OBM-compatible surfactant pill or engineered oil-wet spacer."
            )
            (wellbore.mudType == MudType.OBM || wellbore.mudType == MudType.SBM) &&
                input.pillType == PillChemicalType.WBM_OIL_SPOTTING_PILL -> BiText(
                "ملاحظة توافق: اخترت سائل تحرير مصمم لـ WBM بينما طين البئر ${wellbore.mudType.name} — تأكد من التوافق الكيميائي مع المستحلبات.",
                "Compatibility Note: WBM-grade spotting pill selected in ${wellbore.mudType.name} — verify emulsifier compatibility."
            )
            else -> null
        }

        // Build Depth vs Pressure Profile (20 points from surface to TD TVD)
        val profile = mutableListOf<PressureProfilePoint>()
        val steps = 20
        for (i in 0..steps) {
            val z = tdTvd * (i.toDouble() / steps)
            val origP = HYDROSTATIC_CONSTANT * wellbore.mudWeightPpg * z
            val pillP = if (z <= pillTopTvd) {
                origP
            } else {
                HYDROSTATIC_CONSTANT * wellbore.mudWeightPpg * pillTopTvd +
                    HYDROSTATIC_CONSTANT * input.pillDensityPpg * (z - pillTopTvd)
            }
            val poreP = HYDROSTATIC_CONSTANT * wellbore.porePressurePpg * z
            profile.add(PressureProfilePoint(z, origP, pillP, poreP))
        }

        val repDpOd = mappedString.firstOrNull { it.section.category == PipeCategory.DRILL_PIPE }?.section?.odIn ?: 5.0
        val repDpId = mappedString.firstOrNull { it.section.category == PipeCategory.DRILL_PIPE }?.section?.idIn ?: 4.276
        val sampleAnnCap = annularCapBblPerFt(ohDia, repDpOd)
        val sampleIntCap = internalCapBblPerFt(repDpId)

        val eqSheet = LiveSubstitutionSheet(
            title = BiText(
                "معادلات السائل المحرر والإزاحة وفحص التحكم في البئر",
                "Spotting Pill, Displacement & Well Control Equations"
            ),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText("1. السعة الحلقية والداخلية (برميل/قدم)", "1. Annular & Internal Capacities (bbl/ft)"),
                    symbolicFormula = "C_ann = (D_h² − D_p²) / 1029.4   |   C_int = D_ID² / 1029.4",
                    liveSubstitution = "C_ann(OH/DP) = (${UnitConverter.fmt(ohDia, 3)}² − ${UnitConverter.fmt(repDpOd, 3)}²) / 1029.4  |  C_int = ${UnitConverter.fmt(repDpId, 3)}² / 1029.4",
                    intermediateCalculation = "C_ann = ${UnitConverter.fmt(sampleAnnCap, 5)} bbl/ft  |  C_int = ${UnitConverter.fmt(sampleIntCap, 5)} bbl/ft",
                    unitCancellation = "[in²] ÷ [in²·ft/bbl] = [bbl/ft]",
                    resultLine = "Total Pill = (${UnitConverter.fmt(bhaAnnVol + openHoleDpAnnVol, 1)} × ${UnitConverter.fmt(washoutFactor, 2)} + ${UnitConverter.fmt(casingAnnVol, 1)}) + ${UnitConverter.fmt(input.pipeReserveBbl, 1)} = ${UnitConverter.fmtVolume(totalPillVolumeBbl, unitSystem)}",
                    variables = listOf(
                        VariableChip("D_h", BiText("قطر الحفرة المفتوحة", "Open Hole Dia"), UnitConverter.fmt(ohDia, 3), "in", VarColorTag.BLUE),
                        VariableChip("D_p", BiText("القطر الخارجي للأنبوب", "Pipe OD"), UnitConverter.fmt(repDpOd, 3), "in", VarColorTag.AMBER),
                        VariableChip("WO%", BiText("نسبة اتساع الحفرة", "Washout Excess"), "${UnitConverter.fmt(input.washoutExcessPercent, 0)}%", "", VarColorTag.PURPLE)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("2. حجم الإزاحة وعدد ضربات المضخة", "2. Displacement Volume & Pump Strokes"),
                    symbolicFormula = "V_disp = V_string_int + V_surf − V_reserve   |   Strokes = V / Pump_Output",
                    liveSubstitution = "V_disp = ${UnitConverter.fmt(stringInternalVol, 1)} + ${UnitConverter.fmt(input.surfaceLineVolumeBbl, 1)} − ${UnitConverter.fmt(input.pipeReserveBbl, 1)} = ${UnitConverter.fmt(displacementVolBbl, 1)} bbl",
                    intermediateCalculation = "Pill Strokes = ${UnitConverter.fmt(totalPillVolumeBbl, 1)} / ${UnitConverter.fmt(pumpOut, 3)} = $pillStrokes stk  |  Disp Strokes = ${UnitConverter.fmt(displacementVolBbl, 1)} / ${UnitConverter.fmt(pumpOut, 3)} = $dispStrokes stk",
                    unitCancellation = "[bbl] ÷ [bbl/stk] = [strokes]",
                    resultLine = "Pump Pill: $pillStrokes stk  →  Displace: $dispStrokes stk (${UnitConverter.fmtVolume(displacementVolBbl, unitSystem)})",
                    variables = listOf(
                        VariableChip("V_int", BiText("سعة العمود الداخلية", "String Int Vol"), UnitConverter.fmt(stringInternalVol, 1), "bbl", VarColorTag.TEAL),
                        VariableChip("V_res", BiText("احتياطي داخل الأنبوب", "Pipe Reserve"), UnitConverter.fmt(input.pipeReserveBbl, 1), "bbl", VarColorTag.GREEN),
                        VariableChip("PO", BiText("إنتاجية المضخة", "Pump Output"), UnitConverter.fmt(pumpOut, 3), "bbl/stk", VarColorTag.BLUE)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("3. فحص التحكم في البئر (انخفاض الضغط الهيدروستاتيكي)", "3. Well Control Hydrostatic Pressure Drop"),
                    symbolicFormula = "ΔP_h = 0.052 × (MW_mud − MW_pill) × ΔTVD_pill",
                    liveSubstitution = "ΔP_h = 0.052 × (${UnitConverter.fmt(wellbore.mudWeightPpg, 2)} − ${UnitConverter.fmt(input.pillDensityPpg, 2)}) × ${UnitConverter.fmt(pillDeltaTvd, 0)}",
                    intermediateCalculation = "BHP_orig = ${UnitConverter.fmt(originalBhp, 0)} psi  −  ΔP_h (${UnitConverter.fmt(deltaPh, 0)} psi)  =  ${UnitConverter.fmt(pillBhp, 0)} psi  (Pore P = ${UnitConverter.fmt(porePressureTd, 0)} psi)",
                    unitCancellation = "[psi/(ppg·ft)] × [ppg] × [ft] = [psi]",
                    resultLine = "Overbalance after Pill = ${UnitConverter.fmtPressure(overbalanceAfter, unitSystem, 0)} (${wellControlRisk.name})",
                    variables = listOf(
                        VariableChip("MW_mud", BiText("كثافة الطين", "Mud Weight"), UnitConverter.fmt(wellbore.mudWeightPpg, 2), "ppg", VarColorTag.BLUE),
                        VariableChip("MW_pill", BiText("كثافة السائل المحرر", "Pill Weight"), UnitConverter.fmt(input.pillDensityPpg, 2), "ppg", VarColorTag.CRIMSON),
                        VariableChip("ΔTVD", BiText("الارتفاع الرأسي للسائل", "Pill Vertical Height"), UnitConverter.fmt(pillDeltaTvd, 0), "ft", VarColorTag.AMBER)
                    )
                )
            ),
            fieldShortcut = FieldShortcut(
                title = BiText("تذكر الثابتين الذهبيين 1029.4 و 0.052 على البريمة", "Remember Golden Constants 1029.4 & 0.052"),
                shortcutFormula = "C = D² / 1029.4 (bbl/ft)   |   P_h = 0.052 × MW × TVD (psi)",
                liveShortcutSubstitution = "ΔP_h per 1,000 ft TVD = 52 × (${UnitConverter.fmt(wellbore.mudWeightPpg - input.pillDensityPpg, 2)} ppg) = ${UnitConverter.fmt(52.0 * (wellbore.mudWeightPpg - input.pillDensityPpg), 0)} psi / 1000 ft",
                shortcutResult = "Every 1 ppg lighter pill over 1,000 ft TVD drops bottomhole pressure by exactly 52 psi!",
                constantExplanation = BiText(
                    "لماذا 0.052؟ لأن 1 جالون = 231 in³، إذن 1 قدم ارتفاع × 1 in² قاعدة = 12/231 = 0.051948 ≈ 0.052 جالون. ولماذا 1029.4؟ لأن 1 برميل = 42×231 = 9702 in³، ومساحة الدائرة = π/4 × D² × 12، إذن 9702 / (3π) = 1029.41!",
                    "Why 0.052? 1 gal = 231 in³, so a 1-ft tall, 1-in² column holds 12/231 = 0.05195 ≈ 0.052 gal. Why 1029.4? 1 bbl = 42×231 = 9,702 in³, and 1 ft cylinder vol = (π/4)·D²·12 = 3π·D² → 9702 / (3π) = 1029.41!"
                )
            )
        )

        return PillResult(
            pillTopMdFt = pillTopMd,
            pillBottomMdFt = tdMd,
            pillTopTvdFt = pillTopTvd,
            pillBottomTvdFt = tdTvd,
            annularBhaVolumeBbl = bhaAnnVol,
            annularOpenHoleVolumeBbl = openHoleDpAnnVol,
            annularCasingMarginVolumeBbl = casingAnnVol,
            totalAnnularWithWashoutBbl = totalAnnularWithWashout,
            totalPillVolumeBbl = totalPillVolumeBbl,
            stringInternalVolumeBbl = stringInternalVol,
            displacementVolumeBbl = displacementVolBbl,
            pillPumpStrokes = pillStrokes,
            displacementStrokes = dispStrokes,
            originalBhpPsi = originalBhp,
            pillBhpPsi = pillBhp,
            deltaHydrostaticPsi = deltaPh,
            porePressureAtTdPsi = porePressureTd,
            overbalanceAfterPillPsi = overbalanceAfter,
            wellControlRisk = wellControlRisk,
            mudCompatibilityWarning = mudCompatWarning,
            pressureProfile = profile,
            equationSheet = eqSheet
        )
    }

    /**
     * Jar Firing Helper: Calculates surface hookloads to cock/reset and fire the drilling jar
     * UP or DOWN, accounting for buoyed axial weight above jar, traveling block, and hole drag.
     */
    fun calculateJar(
        mappedString: List<MappedStringSection>,
        trajectory: List<ComputedSurveyPoint>,
        wellbore: WellboreGeometry,
        maxSafeHookload90Klb: Double,
        unitSystem: UnitSystem = UnitSystem.US_OILFIELD
    ): JarResult {
        val jarMs = mappedString.firstOrNull { it.section.category == PipeCategory.DRILLING_JAR }
        if (jarMs == null) {
            return JarResult(
                jarFound = false,
                jarTopMdFt = 0.0,
                jarBottomMdFt = 0.0,
                buoyedWeightAboveJarKlb = 0.0,
                buoyedWeightBelowJarKlb = 0.0,
                estimatedDragKlb = 0.0,
                upTripForceKlb = 0.0,
                downTripForceKlb = 0.0,
                resetForceKlb = 0.0,
                surfaceHookloadToFireUpKlb = 0.0,
                surfaceHookloadToCockUpKlb = 0.0,
                surfaceHookloadToFireDownKlb = 0.0,
                surfaceHookloadToCockDownKlb = 0.0,
                exceedsMopWarning = false,
                equationSheet = LiveSubstitutionSheet(
                    title = BiText("حاسبة مطرقة التحرير (Jar)", "Jar Firing Helper"),
                    steps = emptyList()
                )
            )
        }

        val bf = wellbore.buoyancyFactor
        val wAbove = MinimumCurvatureEngine.computeAxialBuoyedWeightKlb(
            mappedString, trajectory, bf, 0.0, jarMs.topMdFt
        )
        val wBelow = MinimumCurvatureEngine.computeAxialBuoyedWeightKlb(
            mappedString, trajectory, bf, jarMs.bottomMdFt, wellbore.bitDepthMdFt
        )
        val drag = MinimumCurvatureEngine.estimateSoftStringDragKlb(
            mappedString, trajectory, wellbore, jarMs.topMdFt
        )

        val upTrip = jarMs.section.jarUpTripKlb.takeIf { it > 0.0 } ?: 110.0
        val downTrip = jarMs.section.jarDownTripKlb.takeIf { it > 0.0 } ?: 65.0
        val resetLoad = jarMs.section.jarResetLoadKlb.takeIf { it > 0.0 } ?: 15.0
        val blk = wellbore.travelingBlockWeightKlb

        // To Fire UP: Block + Buoyed Weight Above Jar + Up-Drag + Up Trip Force
        val hlFireUp = blk + wAbove + drag + upTrip
        // To Cock/Reset after firing UP (slack off below neutral at jar): Block + W_above - Down-Drag - Reset
        val hlCockUp = (blk + wAbove - drag - resetLoad).coerceAtLeast(blk)
        // To Fire DOWN: Block + Buoyed Weight Above Jar - Down-Drag - Down Trip Force
        val hlFireDown = (blk + wAbove - drag - downTrip).coerceAtLeast(blk)
        // To Cock/Reset after firing DOWN (pull up past neutral at jar): Block + W_above + Up-Drag + Reset
        val hlCockDown = blk + wAbove + drag + resetLoad

        val eqSheet = LiveSubstitutionSheet(
            title = BiText("معادلات تشغيل وتعمير مطرقة التحرير (Drilling Jar)", "Drilling Jar Firing & Cocking Equations"),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText("1. حمل الخطاف المطلوب للضرب لأعلى (Fire UP)", "1. Surface Hookload to Fire Jar UP"),
                    symbolicFormula = "HL_fire_up = W_block + W_buoy,above_jar + Drag_up + F_trip_up",
                    liveSubstitution = "HL_fire_up = ${UnitConverter.fmt(blk, 1)} + ${UnitConverter.fmt(wAbove, 1)} + ${UnitConverter.fmt(drag, 1)} + ${UnitConverter.fmt(upTrip, 1)}",
                    intermediateCalculation = "Neutral at Jar (static) = ${UnitConverter.fmt(blk + wAbove, 1)} klb  |  Free weight below Jar = ${UnitConverter.fmt(wBelow, 1)} klb",
                    unitCancellation = "[klb] + [klb] + [klb] + [klb] = [klb]",
                    resultLine = "Fire UP: ${UnitConverter.fmtForce(hlFireUp, unitSystem)}  |  Reset/Cock: ${UnitConverter.fmtForce(hlCockUp, unitSystem)}",
                    variables = listOf(
                        VariableChip("W_above", BiText("الوزن المغمور فوق الـ Jar", "Buoyed Wt Above Jar"), UnitConverter.fmt(wAbove, 1), "klb", VarColorTag.BLUE),
                        VariableChip("Drag", BiText("احتكاك الحفرة", "Hole Drag"), UnitConverter.fmt(drag, 1), "klb", VarColorTag.AMBER),
                        VariableChip("F_up", BiText("قوة إطلاق الـ Jar لأعلى", "Jar Up Trip Load"), UnitConverter.fmt(upTrip, 1), "klb", VarColorTag.CRIMSON)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("2. حمل الخطاف المطلوب للضرب لأسفل (Fire DOWN)", "2. Surface Hookload to Fire Jar DOWN"),
                    symbolicFormula = "HL_fire_down = W_block + W_buoy,above_jar − Drag_down − F_trip_down",
                    liveSubstitution = "HL_fire_down = ${UnitConverter.fmt(blk, 1)} + ${UnitConverter.fmt(wAbove, 1)} − ${UnitConverter.fmt(drag, 1)} − ${UnitConverter.fmt(downTrip, 1)}",
                    intermediateCalculation = "Re-cock after Down Jar: HL_cock = ${UnitConverter.fmt(blk, 1)} + ${UnitConverter.fmt(wAbove, 1)} + ${UnitConverter.fmt(drag, 1)} + ${UnitConverter.fmt(resetLoad, 1)}",
                    unitCancellation = "[klb] − [klb] = [klb]",
                    resultLine = "Fire DOWN: ${UnitConverter.fmtForce(hlFireDown, unitSystem)}  |  Re-Cock: ${UnitConverter.fmtForce(hlCockDown, unitSystem)}",
                    variables = listOf(
                        VariableChip("F_down", BiText("قوة إطلاق الـ Jar لأسفل", "Jar Down Trip Load"), UnitConverter.fmt(downTrip, 1), "klb", VarColorTag.PURPLE),
                        VariableChip("F_rst", BiText("قوة إعادة التعمير", "Jar Reset Load"), UnitConverter.fmt(resetLoad, 1), "klb", VarColorTag.TEAL)
                    )
                )
            )
        )

        return JarResult(
            jarFound = true,
            jarTopMdFt = jarMs.topMdFt,
            jarBottomMdFt = jarMs.bottomMdFt,
            buoyedWeightAboveJarKlb = wAbove,
            buoyedWeightBelowJarKlb = wBelow,
            estimatedDragKlb = drag,
            upTripForceKlb = upTrip,
            downTripForceKlb = downTrip,
            resetForceKlb = resetLoad,
            surfaceHookloadToFireUpKlb = hlFireUp,
            surfaceHookloadToCockUpKlb = hlCockUp,
            surfaceHookloadToFireDownKlb = hlFireDown,
            surfaceHookloadToCockDownKlb = hlCockDown,
            exceedsMopWarning = hlFireUp > maxSafeHookload90Klb,
            equationSheet = eqSheet
        )
    }
}

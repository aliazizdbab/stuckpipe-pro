package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.domain.model.FieldShortcut
import com.stuckpipe.pro.domain.model.FormulaStep
import com.stuckpipe.pro.domain.model.FreePointInput
import com.stuckpipe.pro.domain.model.FreePointResult
import com.stuckpipe.pro.domain.model.LiveSubstitutionSheet
import com.stuckpipe.pro.domain.model.MappedStringSection
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.StretchReading
import com.stuckpipe.pro.domain.model.VarColorTag
import com.stuckpipe.pro.domain.model.VariableChip
import com.stuckpipe.pro.domain.model.WearClass
import com.stuckpipe.pro.domain.model.WellboreGeometry
import kotlin.math.abs

object FreePointEngine {
    const val YOUNGS_MODULUS_STEEL_PSI = 30_000_000.0
    const val FIELD_FREE_POINT_CONSTANT = 735_294.0

    /**
     * Smoothly rescales multi-point stretch readings between the base reading (index 0)
     * and the target max hookload / max stretch so intermediate readings never fall out of order
     * or freeze the top MOP tension banner when adjusted via Field Mode +/- steppers.
     */
    fun rescaleReadings(
        readings: List<StretchReading>,
        newMaxHookloadKlb: Double,
        newMaxStretchIn: Double
    ): List<StretchReading> {
        if (readings.isEmpty()) return readings
        val base = readings.first()
        if (readings.size == 1) {
            return listOf(base.copy(hookloadKlb = newMaxHookloadKlb, stretchIn = newMaxStretchIn))
        }
        val safeMaxF = newMaxHookloadKlb.coerceAtLeast(base.hookloadKlb + 5.0)
        val safeMaxL = newMaxStretchIn.coerceAtLeast(base.stretchIn + 0.5)
        val denom = (readings.size - 1).toDouble()
        return readings.mapIndexed { idx, r ->
            if (idx == 0) {
                r
            } else {
                val frac = idx / denom
                r.copy(
                    hookloadKlb = base.hookloadKlb + (safeMaxF - base.hookloadKlb) * frac,
                    stretchIn = base.stretchIn + (safeMaxL - base.stretchIn) * frac
                )
            }
        }
    }

    data class RegressionOutput(
        val slopeInPerKlb: Double,
        val interceptIn: Double,
        val rSquared: Double,
        val deltaFKlb: Double,
        val deltaLIn: Double,
        val dragOffsetWarning: Boolean
    )

    /**
     * Ordinary Least Squares (OLS) regression for Multi-Point Stretch Tests:
     * L(F) = slope * F + intercept, where F is in klb and L is in inches.
     */
    fun regressStretchReadings(readings: List<StretchReading>): RegressionOutput {
        val valid = readings.sortedBy { it.hookloadKlb }
        if (valid.size < 2) {
            return RegressionOutput(0.0, 0.0, 1.0, 0.0, 0.0, false)
        }

        val deltaF = (valid.last().hookloadKlb - valid.first().hookloadKlb).coerceAtLeast(1e-6)
        val deltaL = (valid.last().stretchIn - valid.first().stretchIn).coerceAtLeast(0.0)

        if (valid.size == 2) {
            val slope = deltaL / deltaF
            val intercept = valid.first().stretchIn - slope * valid.first().hookloadKlb
            return RegressionOutput(
                slopeInPerKlb = slope,
                interceptIn = intercept,
                rSquared = 1.0,
                deltaFKlb = deltaF,
                deltaLIn = deltaL,
                dragOffsetWarning = false
            )
        }

        val n = valid.size.toDouble()
        val meanF = valid.sumOf { it.hookloadKlb } / n
        val meanL = valid.sumOf { it.stretchIn } / n

        var sxx = 0.0
        var sxy = 0.0
        var syy = 0.0
        for (pt in valid) {
            val df = pt.hookloadKlb - meanF
            val dl = pt.stretchIn - meanL
            sxx += df * df
            sxy += df * dl
            syy += dl * dl
        }

        val slope = if (sxx > 1e-9) sxy / sxx else 0.0
        val intercept = meanL - slope * meanF

        var ssRes = 0.0
        for (pt in valid) {
            val pred = slope * pt.hookloadKlb + intercept
            val err = pt.stretchIn - pred
            ssRes += err * err
        }
        val r2 = if (syy > 1e-9) (1.0 - ssRes / syy).coerceIn(0.0, 1.0) else 1.0

        // Detect drag/slack non-linearity if R² < 0.985 or first interval slope deviates >20% from last interval
        val firstSlope = (valid[1].stretchIn - valid[0].stretchIn) /
            (valid[1].hookloadKlb - valid[0].hookloadKlb).coerceAtLeast(1e-6)
        val lastIdx = valid.lastIndex
        val lastSlope = (valid[lastIdx].stretchIn - valid[lastIdx - 1].stretchIn) /
            (valid[lastIdx].hookloadKlb - valid[lastIdx - 1].hookloadKlb).coerceAtLeast(1e-6)
        val slopeShift = if (abs(lastSlope) > 1e-6) abs(firstSlope - lastSlope) / abs(lastSlope) else 0.0
        val dragWarning = r2 < 0.985 || slopeShift > 0.20

        return RegressionOutput(
            slopeInPerKlb = slope.coerceAtLeast(0.0),
            interceptIn = intercept,
            rSquared = r2,
            deltaFKlb = deltaF,
            deltaLIn = deltaL,
            dragOffsetWarning = dragWarning
        )
    }

    /**
     * Solves Composite String Hooke's Law from surface downward:
     * For each section i of length L_i and cross-sectional area A_i:
     *   compliance_i = (12 * 1000 * L_i) / (E * A_i)  [in/klb]
     * Accumulates stretch compliance until measured slope (in/klb) is exhausted.
     */
    fun solveCompositeFreePointFt(
        slopeInPerKlb: Double,
        mappedString: List<MappedStringSection>,
        wearClass: WearClass,
        maxDepthFt: Double
    ): Pair<Double, String> {
        if (slopeInPerKlb <= 0.0 || mappedString.isEmpty()) {
            return 0.0 to (mappedString.firstOrNull()?.section?.name ?: "N/A")
        }

        var remainingSlope = slopeInPerKlb
        var depthAccumFt = 0.0
        var stuckSectionName = mappedString.last().section.name

        for (ms in mappedString) {
            val area = ms.section.areaFor(wearClass).coerceAtLeast(0.5)
            val secLen = ms.lengthFt
            // Compliance of this full section in in/klb:
            // ΔL / ΔF_klb = (12 * 1000 * L) / (E * A)
            val maxSecSlope = (12.0 * 1000.0 * secLen) / (YOUNGS_MODULUS_STEEL_PSI * area)

            if (remainingSlope <= maxSecSlope) {
                val partialLen = (YOUNGS_MODULUS_STEEL_PSI * area * remainingSlope) / (12.0 * 1000.0)
                depthAccumFt = ms.topMdFt + partialLen
                stuckSectionName = ms.section.name
                return depthAccumFt.coerceIn(0.0, maxDepthFt) to stuckSectionName
            } else {
                remainingSlope -= maxSecSlope
                depthAccumFt = ms.bottomMdFt
                stuckSectionName = ms.section.name
            }
        }
        return depthAccumFt.coerceIn(0.0, maxDepthFt) to stuckSectionName
    }

    fun calculate(
        input: FreePointInput,
        mappedString: List<MappedStringSection>,
        wellbore: WellboreGeometry,
        unitSystem: UnitSystem = UnitSystem.US_OILFIELD
    ): FreePointResult {
        val reg = regressStretchReadings(input.readings)
        val td = wellbore.bitDepthMdFt

        val (fpNew, _) = solveCompositeFreePointFt(reg.slopeInPerKlb, mappedString, WearClass.NEW_100, td)
        val (fpAvg, _) = solveCompositeFreePointFt(reg.slopeInPerKlb, mappedString, WearClass.AVERAGE_USED_90, td)
        val (fpPrem, _) = solveCompositeFreePointFt(reg.slopeInPerKlb, mappedString, WearClass.PREMIUM_80, td)
        val (fpActive, stuckSecName) = solveCompositeFreePointFt(
            reg.slopeInPerKlb,
            mappedString,
            input.activeSafetyWearClass,
            td
        )

        val jarSection = mappedString.firstOrNull { it.section.category == PipeCategory.DRILLING_JAR }
        val jarRange = jarSection?.let { it.topMdFt to it.bottomMdFt }
        val aboveJar = jarSection?.let { fpActive < it.topMdFt }

        val topSection = mappedString.firstOrNull()?.section
        val topAreaPrem = topSection?.areaFor(WearClass.PREMIUM_80) ?: 4.30
        val topAreaNew = topSection?.areaFor(WearClass.NEW_100) ?: 5.275
        val topWeightPpf = topSection?.nominalWeightPpf ?: 19.5
        val deltaFLbs = reg.deltaFKlb * 1000.0
        val effectiveDeltaL = reg.slopeInPerKlb * reg.deltaFKlb

        val fieldShortcutFt = if (deltaFLbs > 0.0) {
            (FIELD_FREE_POINT_CONSTANT * topWeightPpf * effectiveDeltaL) / deltaFLbs
        } else 0.0

        val eqSheet = LiveSubstitutionSheet(
            title = BiText(
                "معادلات نقطة التحرر (قانون هوك للعمود المركب)",
                "Free Point Equations (Composite Hooke's Law)"
            ),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText(
                        "1. حساب ميل الاستطالة (الانحدار الخطي لنقاط الشد)",
                        "1. Stretch Slope via Linear Regression (Multi-Point)"
                    ),
                    symbolicFormula = "Slope = ΔL / ΔF = Σ((Fᵢ − F̄)(Lᵢ − L̄)) / Σ(Fᵢ − F̄)²",
                    liveSubstitution = "ΔL = ${UnitConverter.fmt(effectiveDeltaL, 2)} in,  ΔF = ${UnitConverter.fmt(reg.deltaFKlb, 1)} klb (${UnitConverter.fmt(deltaFLbs, 0)} lbs)",
                    intermediateCalculation = "Slope = ${UnitConverter.fmt(effectiveDeltaL, 2)} / ${UnitConverter.fmt(reg.deltaFKlb, 1)} = ${UnitConverter.fmt(reg.slopeInPerKlb, 4)} in/klb  |  R² = ${UnitConverter.fmt(reg.rSquared, 4)}",
                    unitCancellation = "[in] ÷ [klb] = [in/klb]   (1 klb = 1,000 lbs)",
                    resultLine = "Slope = ${UnitConverter.fmt(UnitConverter.stretchSlopeFromUs(reg.slopeInPerKlb, unitSystem), 4)} ${UnitConverter.slopeUnit(unitSystem)}  (R² = ${UnitConverter.fmt(reg.rSquared, 4)})",
                    variables = listOf(
                        VariableChip("ΔL", BiText("فرق الاستطالة", "Stretch Change"), UnitConverter.fmt(effectiveDeltaL, 2), "in", VarColorTag.BLUE),
                        VariableChip("ΔF", BiText("فرق قوة الشد", "Overpull Change"), UnitConverter.fmt(reg.deltaFKlb, 1), "klb", VarColorTag.AMBER),
                        VariableChip("R²", BiText("معامل الخطية", "Linearity Score"), UnitConverter.fmt(reg.rSquared, 4), "", VarColorTag.GREEN)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText(
                        "2. قانون هوك المرن (عمق نقطة التحرر لمقطع الأنبوب)",
                        "2. Hooke's Law Free Point Length (API RP 7G)"
                    ),
                    symbolicFormula = "L = (E × A × ΔL_in) / (12 × ΔF_lbs)",
                    liveSubstitution = "L(Premium 80%) = (30×10⁶ × ${UnitConverter.fmt(topAreaPrem, 3)} × ${UnitConverter.fmt(effectiveDeltaL, 2)}) / (12 × ${UnitConverter.fmt(deltaFLbs, 0)})",
                    intermediateCalculation = "Numerator = ${UnitConverter.fmt(YOUNGS_MODULUS_STEEL_PSI * topAreaPrem * effectiveDeltaL / 1e6, 2)}×10⁶  ÷  Denominator = ${UnitConverter.fmt(12.0 * deltaFLbs / 1e6, 3)}×10⁶  → Composite sum across sections",
                    unitCancellation = "[lb/in² × in² × in] ÷ [in/ft × lb] = [in] ÷ [in/ft] = [ft]",
                    resultLine = "Free Point (Premium 80%) = ${UnitConverter.fmtDepth(fpPrem, unitSystem, 0)}  |  New (100%) = ${UnitConverter.fmtDepth(fpNew, unitSystem, 0)}",
                    variables = listOf(
                        VariableChip("E", BiText("معامل يونج للصلب", "Steel Young's Modulus"), "30×10⁶", "psi", VarColorTag.PURPLE),
                        VariableChip("A_prem", BiText("المساحة المقطعية بريميوم", "Premium Wall Area"), UnitConverter.fmt(topAreaPrem, 3), "in²", VarColorTag.TEAL),
                        VariableChip("A_new", BiText("المساحة المقطعية جديد", "New Wall Area"), UnitConverter.fmt(topAreaNew, 3), "in²", VarColorTag.BLUE),
                        VariableChip("12", BiText("تحويل البوصة إلى قدم", "in/ft Conversion"), "12", "in/ft", VarColorTag.CRIMSON)
                    )
                )
            ),
            fieldShortcut = FieldShortcut(
                title = BiText(
                    "الاختصار الحقلي السريع بالآلة الحاسبة (بدون مساحة مقطعية)",
                    "Rig-Floor Calculator Shortcut (Using Nominal Weight ppf)"
                ),
                shortcutFormula = "L (ft) ≈ (735,294 × W_dp × ΔL_in) / ΔF_lbs",
                liveShortcutSubstitution = "L ≈ (735,294 × ${UnitConverter.fmt(topWeightPpf, 2)} × ${UnitConverter.fmt(effectiveDeltaL, 2)}) / ${UnitConverter.fmt(deltaFLbs, 0)}",
                shortcutResult = "L_shortcut ≈ ${UnitConverter.fmt(fieldShortcutFt, 0)} ft (vs. Exact Composite New: ${UnitConverter.fmt(fpNew, 0)} ft)",
                constantExplanation = BiText(
                    "من أين جاء الرقم 735,294؟ لأن كثافة الصلب = 490 lb/ft³ ← وزن 1 قدم بمساحة 1 in² يساوي 490/144 = 3.40 lb/ft، إذن A ≈ W_dp / 3.40. وبالتعويض في قانون هوك: E / (12 × 3.40) = 30,000,000 / 40.8 = 735,294!",
                    "Where does 735,294 come from? Steel weighs 490 lb/ft³ → 1 ft of 1 in² steel bar weighs 490/144 = 3.40 lb/ft, so A ≈ W_dp / 3.40. Plugging into Hooke's Law: E / (12 × 3.40) = 30,000,000 / 40.8 = 735,294!"
                )
            )
        )

        return FreePointResult(
            slopeInPerKlb = reg.slopeInPerKlb,
            interceptIn = reg.interceptIn,
            rSquared = reg.rSquared,
            deltaFKlb = reg.deltaFKlb,
            deltaLIn = effectiveDeltaL,
            dragOffsetWarning = reg.dragOffsetWarning,
            freePointNewFt = fpNew,
            freePointAverageUsedFt = fpAvg,
            freePointPremiumFt = fpPrem,
            freePointActiveFt = fpActive,
            aboveJar = aboveJar,
            jarDepthRangeFt = jarRange,
            aboveCasingShoe = fpActive < wellbore.casingShoeMdFt,
            aboveKopWindow = fpActive < wellbore.kopOrWindowMdFt,
            stuckSectionName = stuckSecName,
            equationSheet = eqSheet
        )
    }
}

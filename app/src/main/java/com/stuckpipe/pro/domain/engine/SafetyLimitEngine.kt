package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.domain.model.EnvelopePoint
import com.stuckpipe.pro.domain.model.FieldShortcut
import com.stuckpipe.pro.domain.model.FormulaStep
import com.stuckpipe.pro.domain.model.FreePointInput
import com.stuckpipe.pro.domain.model.LiveSubstitutionSheet
import com.stuckpipe.pro.domain.model.MappedStringSection
import com.stuckpipe.pro.domain.model.SafetyLimitResult
import com.stuckpipe.pro.domain.model.SafetyStatus
import com.stuckpipe.pro.domain.model.VarColorTag
import com.stuckpipe.pro.domain.model.VariableChip
import com.stuckpipe.pro.domain.model.WearClass
import com.stuckpipe.pro.domain.model.WellboreGeometry
import kotlin.math.sqrt

object SafetyLimitEngine {
    // Exact API RP 7G Torsion-Tension coefficient: 2 / (12 * sqrt(3)) = 0.096225 ≈ 0.096167
    const val API_7G_TORQUE_COEFF = 0.096167

    /**
     * Evaluates BOTH Standalone and Combined API RP 7G Tension & Torque Limits:
     * 1. Pure Axial Tension alone (Q = 0): P_t = A * Y_m (80%, 85%, 90%, 100%)
     * 2. Pure Torque alone (P = 0): Q_body = 0.096167 * (J / D) * Y_m vs. Tool Joint MUT
     * 3. Combined Max Tension at Applied Torque Q:
     *      P_max(Q) = A * sqrt(Ym^2 - (Q * D / (0.096167 * J))^2)
     * 4. Combined Max Torque at Applied Tension P:
     *      Q_max(P) = min( 0.096167 * (J / D) * sqrt(Ym^2 - (P / A)^2), MUT )
     */
    fun calculate(
        input: FreePointInput,
        mappedString: List<MappedStringSection>,
        wellbore: WellboreGeometry,
        unitSystem: UnitSystem = UnitSystem.US_OILFIELD
    ): SafetyLimitResult {
        val topJoint = mappedString.firstOrNull()?.section
        val maxHookloadKlb = input.readings.maxOfOrNull { it.hookloadKlb } ?: wellbore.travelingBlockWeightKlb
        val blockWeightKlb = wellbore.travelingBlockWeightKlb
        val actualTopTensionKlb = (maxHookloadKlb - blockWeightKlb).coerceAtLeast(0.0)
        val actualTopTensionLbs = actualTopTensionKlb * 1000.0

        val wearClass = input.activeSafetyWearClass
        val area = topJoint?.areaFor(wearClass) ?: 4.30
        val ym = topJoint?.minYieldPsi ?: 135_000.0
        val effOd = topJoint?.effectiveOd(wearClass) ?: 4.86
        val polarJ = topJoint?.polarMomentJ(wearClass) ?: 22.8
        val toolJointMut = topJoint?.makeUpTorqueFtLbs?.takeIf { it > 0.0 } ?: 29_500.0

        val premiumYieldKlb = (topJoint?.tensilePremiumLbs ?: (area * ym)) / 1000.0
        val activeYieldKlb = (area * ym) / 1000.0
        val yieldForCalcKlb = if (wearClass == WearClass.PREMIUM_80) premiumYieldKlb else activeYieldKlb

        val warnFactor = (input.warningMopPercent / 100.0).coerceIn(0.5, 0.99)
        val maxFactor = (input.maxMopPercent / 100.0).coerceIn(warnFactor, 1.0)

        val pureTension80 = yieldForCalcKlb * 0.80
        val pureTension85 = yieldForCalcKlb * warnFactor
        val pureTension90 = yieldForCalcKlb * maxFactor
        val maxSafeHookload85Klb = pureTension85 + blockWeightKlb
        val maxSafeHookload90Klb = pureTension90 + blockWeightKlb
        val pctYield = if (yieldForCalcKlb > 0.0) (actualTopTensionKlb / yieldForCalcKlb) * 100.0 else 0.0

        // Pure Torque alone (at P = 0)
        val pureBodyTorqueFtLbs = API_7G_TORQUE_COEFF * (polarJ / effOd) * ym
        val governingPureTorqueFtLbs = minOf(pureBodyTorqueFtLbs, toolJointMut)
        val appliedTorque = input.appliedSurfaceTorqueFtLbs.coerceAtLeast(0.0)

        // Direction A: Max Allowable Tension P_max(Q) at Applied Torque
        fun tensionLimitAtTorqueKlb(torqueFtLbs: Double, derateFactor: Double): Double {
            val scaledYm = ym * derateFactor
            val shearTerm = (torqueFtLbs * effOd) / (API_7G_TORQUE_COEFF * polarJ)
            val rad = (scaledYm * scaledYm) - (shearTerm * shearTerm)
            return if (rad <= 0.0) 0.0 else (area * sqrt(rad)) / 1000.0
        }

        // Direction B: Max Allowable Remaining Torque Q_max(P) at Current Axial Tension (capped by MUT)
        fun torqueLimitAtTensionFtLbs(tensionLbs: Double, derateFactor: Double): Double {
            val scaledYm = ym * derateFactor
            val axialStress = tensionLbs / area.coerceAtLeast(0.1)
            val rad = (scaledYm * scaledYm) - (axialStress * axialStress)
            val bodyCombined = if (rad <= 0.0) 0.0 else API_7G_TORQUE_COEFF * (polarJ / effOd) * sqrt(rad)
            return minOf(bodyCombined, toolJointMut * derateFactor)
        }

        val combined100Klb = tensionLimitAtTorqueKlb(appliedTorque, 1.0)
        val combined90Klb = tensionLimitAtTorqueKlb(appliedTorque, maxFactor)
        val combined85Klb = tensionLimitAtTorqueKlb(appliedTorque, warnFactor)
        val combined80Klb = tensionLimitAtTorqueKlb(appliedTorque, 0.80)
        val combinedMaxHookload90Klb = combined90Klb + blockWeightKlb
        val combinedUtilPct = if (combined100Klb > 0.0) (actualTopTensionKlb / combined100Klb) * 100.0 else 999.0

        val maxTorqueAtP100 = torqueLimitAtTensionFtLbs(actualTopTensionLbs, 1.0)
        val maxTorqueAtP90 = torqueLimitAtTensionFtLbs(actualTopTensionLbs, maxFactor)
        val maxTorqueAtP85 = torqueLimitAtTensionFtLbs(actualTopTensionLbs, warnFactor)
        val maxTorqueAtP80 = torqueLimitAtTensionFtLbs(actualTopTensionLbs, 0.80)
        val torqueUtilPct = if (maxTorqueAtP100 > 0.0) (appliedTorque / maxTorqueAtP100) * 100.0 else if (appliedTorque > 0.0) 999.0 else 0.0

        fun buildCurve(factor: Double): List<EnvelopePoint> {
            val maxQ = pureBodyTorqueFtLbs * factor
            val pts = mutableListOf<EnvelopePoint>()
            val steps = 30
            for (i in 0..steps) {
                val q = maxQ * (i.toDouble() / steps)
                pts.add(EnvelopePoint(q, tensionLimitAtTorqueKlb(q, factor)))
            }
            return pts
        }

        val warnings = mutableListOf<BiText>()
        val status = when {
            actualTopTensionKlb >= combined90Klb || actualTopTensionKlb >= pureTension90 || appliedTorque > maxTorqueAtP90 -> {
                warnings.add(
                    BiText(
                        "خطر حرج: الحمل المركب يتجاوز حد السلامة ${UnitConverter.fmt(input.maxMopPercent, 0)}%! الشد الفعلي=${UnitConverter.fmt(actualTopTensionKlb, 1)} klb (الحد=${UnitConverter.fmt(combined90Klb, 1)} klb) | العزم=${UnitConverter.fmt(appliedTorque, 0)} ft-lbs (الحد المتبقي=${UnitConverter.fmt(maxTorqueAtP90, 0)} ft-lbs).",
                        "CRITICAL: Combined load exceeds ${UnitConverter.fmt(input.maxMopPercent, 0)}% API RP 7G limit! Tension=${UnitConverter.fmt(actualTopTensionKlb, 1)} klb (Max=${UnitConverter.fmt(combined90Klb, 1)} klb) | Torque=${UnitConverter.fmt(appliedTorque, 0)} ft-lbs (Max=${UnitConverter.fmt(maxTorqueAtP90, 0)} ft-lbs)."
                    )
                )
                SafetyStatus.CRITICAL
            }
            actualTopTensionKlb >= combined85Klb || actualTopTensionKlb >= pureTension85 || appliedTorque > maxTorqueAtP85 -> {
                warnings.add(
                    BiText(
                        "تحذير MOP / عزم: أنت في المنطقة الصفراء (${UnitConverter.fmt(input.warningMopPercent, 0)}%–${UnitConverter.fmt(input.maxMopPercent, 0)}%). العزم الآمن المتبقي عند الشد الحالي = ${UnitConverter.fmt(maxTorqueAtP85, 0)} ft-lbs.",
                        "CAUTION: Operating in ${UnitConverter.fmt(input.warningMopPercent, 0)}%–${UnitConverter.fmt(input.maxMopPercent, 0)}% zone. Remaining safe torque at current tension = ${UnitConverter.fmt(maxTorqueAtP85, 0)} ft-lbs."
                    )
                )
                SafetyStatus.CAUTION
            }
            else -> SafetyStatus.SAFE
        }

        if (appliedTorque > toolJointMut) {
            warnings.add(
                BiText(
                    "تنبيه وصلة Tool Joint: العزم السطحي (${UnitConverter.fmt(appliedTorque, 0)} ft-lbs) يتجاوز عزم ربط الوصلة MUT (${UnitConverter.fmt(toolJointMut, 0)} ft-lbs) — خطر تضرر الخيوط (Downhole Make-Up / Pin Stretch)!",
                    "TOOL JOINT WARNING: Applied torque (${UnitConverter.fmt(appliedTorque, 0)} ft-lbs) exceeds Tool Joint MUT (${UnitConverter.fmt(toolJointMut, 0)} ft-lbs) — risk of downhole make-up / pin yield!"
                )
            )
        }

        val shearTermVal = (appliedTorque * effOd) / (API_7G_TORQUE_COEFF * polarJ)
        val axialStressVal = actualTopTensionLbs / area.coerceAtLeast(0.1)

        val eqSheet = LiveSubstitutionSheet(
            title = BiText(
                "معادلات حدود الشد والعزم (منفرداً ومجتمعاً — API RP 7G)",
                "API RP 7G Standalone & Combined Tension–Torque Equations"
            ),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText("1. حدود الشد والعزم كلٌّ على حدة (Standalone Limits)", "1. Standalone Pure Tension & Pure Torque Limits"),
                    symbolicFormula = "P_t = A × Y_m (at Q=0)   |   Q_pure = min( 0.096167 × (J/D) × Y_m , MUT )",
                    liveSubstitution = "P_t = ${UnitConverter.fmt(area, 3)} × ${UnitConverter.fmt(ym, 0)} = ${UnitConverter.fmt(yieldForCalcKlb, 1)} klb  |  Q_body = ${UnitConverter.fmt(pureBodyTorqueFtLbs, 0)} ft-lbs vs. MUT = ${UnitConverter.fmt(toolJointMut, 0)} ft-lbs",
                    intermediateCalculation = "Safe Pure HL @85% = ${UnitConverter.fmt(maxSafeHookload85Klb, 1)} klb | @90% = ${UnitConverter.fmt(maxSafeHookload90Klb, 1)} klb | Governing Pure Torque = ${UnitConverter.fmt(governingPureTorqueFtLbs, 0)} ft-lbs",
                    unitCancellation = "Tension: [in² × lb/in² ÷ 1000] = [klb]  |  Torque: [ft-lbs]",
                    resultLine = "Pure Tension (100%): ${UnitConverter.fmtForce(yieldForCalcKlb, unitSystem)}  |  Pure Torque Limit: ${UnitConverter.fmtTorque(governingPureTorqueFtLbs, unitSystem)}",
                    variables = listOf(
                        VariableChip("P_t", BiText("خضوع الشد الصافي", "Pure Tension Yield"), UnitConverter.fmt(yieldForCalcKlb, 1), "klb", VarColorTag.BLUE),
                        VariableChip("Q_body", BiText("عزم جسم الأنبوب", "Pipe Body Torque"), UnitConverter.fmt(pureBodyTorqueFtLbs, 0), "ft-lbs", VarColorTag.PURPLE),
                        VariableChip("MUT", BiText("عزم ربط الوصلة", "Tool Joint MUT"), UnitConverter.fmt(toolJointMut, 0), "ft-lbs", VarColorTag.AMBER)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("2. أقصى شد مسموح تحت العزم المطبق P_max(Q)", "2. Max Allowable Tension Under Applied Torque P_max(Q)"),
                    symbolicFormula = "P_max(Q) = A × √[ Y_m² − (Q × D / (0.096167 × J))² ]",
                    liveSubstitution = "P_max = ${UnitConverter.fmt(area, 3)} × √[ ${UnitConverter.fmt(ym, 0)}² − (${UnitConverter.fmt(appliedTorque, 0)} × ${UnitConverter.fmt(effOd, 3)} / (0.096167 × ${UnitConverter.fmt(polarJ, 2)}))² ]",
                    intermediateCalculation = "Shear Term = ${UnitConverter.fmt(shearTermVal, 0)} psi  →  P_max(100%) = ${UnitConverter.fmt(combined100Klb, 1)} klb  |  P_max(${UnitConverter.fmt(input.maxMopPercent, 0)}%) = ${UnitConverter.fmt(combined90Klb, 1)} klb",
                    unitCancellation = "[in² × psi ÷ 1000] = [klb]",
                    resultLine = "Max Safe Tension @Q: ${UnitConverter.fmtForce(combined90Klb, unitSystem)} (HL: ${UnitConverter.fmtForce(combinedMaxHookload90Klb, unitSystem)})",
                    variables = listOf(
                        VariableChip("Q", BiText("العزم المطبق", "Applied Torque"), UnitConverter.fmt(appliedTorque, 0), "ft-lbs", VarColorTag.CRIMSON),
                        VariableChip("J", BiText("عزم القصور القطبي", "Polar Moment J"), UnitConverter.fmt(polarJ, 2), "in⁴", VarColorTag.GREEN)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("3. أقصى عزم متبقٍّ مسموح تحت الشد الحالي Q_max(P)", "3. Max Allowable Remaining Torque Under Current Tension Q_max(P)"),
                    symbolicFormula = "Q_max(P) = min( 0.096167 × (J / D) × √[ Y_m² − (P / A)² ] , MUT )",
                    liveSubstitution = "Axial Stress P/A = ${UnitConverter.fmt(actualTopTensionLbs, 0)} / ${UnitConverter.fmt(area, 3)} = ${UnitConverter.fmt(axialStressVal, 0)} psi",
                    intermediateCalculation = "Q_max(100%) = ${UnitConverter.fmt(maxTorqueAtP100, 0)} ft-lbs  |  Q_max(90%) = ${UnitConverter.fmt(maxTorqueAtP90, 0)} ft-lbs  |  Q_max(85%) = ${UnitConverter.fmt(maxTorqueAtP85, 0)} ft-lbs",
                    unitCancellation = "[in⁴ / in] × [lb/in²] × [ft/in] = [ft-lbs]",
                    resultLine = "Remaining Safe Torque @${UnitConverter.fmt(input.maxMopPercent, 0)}% = ${UnitConverter.fmtTorque(maxTorqueAtP90, unitSystem)} (Current Q util: ${UnitConverter.fmt(torqueUtilPct, 1)}%)",
                    variables = listOf(
                        VariableChip("P", BiText("الشد الحالي بأعلى وصلة", "Current Top Tension"), UnitConverter.fmt(actualTopTensionKlb, 1), "klb", VarColorTag.TEAL),
                        VariableChip("Q_max", BiText("أقصى عزم مسموح 90%", "Max Safe Torque 90%"), UnitConverter.fmt(maxTorqueAtP90, 0), "ft-lbs", VarColorTag.BLUE)
                    )
                )
            ),
            fieldShortcut = FieldShortcut(
                title = BiText("القاعدة الدائرية السريعة للشد والعزم معاً (Interaction Circle)", "Quick Rig-Floor Tension–Torque Interaction Circle"),
                shortcutFormula = "(P / P_t)² + (Q / Q_body)² ≤ (0.90)² = 0.81   (وأن يبقى Q ≤ MUT)",
                liveShortcutSubstitution = "(${UnitConverter.fmt(actualTopTensionKlb, 1)} / ${UnitConverter.fmt(yieldForCalcKlb, 1)})² + (${UnitConverter.fmt(appliedTorque, 0)} / ${UnitConverter.fmt(pureBodyTorqueFtLbs, 0)})² = ${UnitConverter.fmt((actualTopTensionKlb / yieldForCalcKlb).let { it * it } + (appliedTorque / pureBodyTorqueFtLbs).let { it * it }, 3)}",
                shortcutResult = "Keep sum of squared ratios ≤ 0.72 (85% Safe) and ≤ 0.81 (90% Max MOP)!",
                constantExplanation = BiText(
                    "بما أن معادلة API RP 7G تمثل دائرة (Von Mises)، فعند سحب 70% من الشد يتبقى لك √(1 − 0.7²) = 71% فقط من قدرة العزم، وعند سحب 90% يتبقى 43% فقط من العزم!",
                    "Because API RP 7G follows a Von Mises circle, at 70% tension you keep √(1 − 0.7²) = 71% torque capacity, while at 90% tension only 43% body torque capacity remains!"
                )
            )
        )

        return SafetyLimitResult(
            maxHookloadKlb = maxHookloadKlb,
            actualTopTensionKlb = actualTopTensionKlb,
            premiumTensileYieldKlb = yieldForCalcKlb,
            percentOfYield = pctYield,
            maxSafeHookload85Klb = maxSafeHookload85Klb,
            maxSafeHookload90Klb = maxSafeHookload90Klb,
            pureTensionLimit80Klb = pureTension80,
            pureTensionLimit85Klb = pureTension85,
            pureTensionLimit90Klb = pureTension90,
            pureTorqueLimitKlb = pureBodyTorqueFtLbs / 1000.0,
            purePipeBodyTorqueFtLbs = pureBodyTorqueFtLbs,
            toolJointMutFtLbs = toolJointMut,
            governingPureTorqueFtLbs = governingPureTorqueFtLbs,
            maxAllowableTorqueAtTension100FtLbs = maxTorqueAtP100,
            maxAllowableTorqueAtTension90FtLbs = maxTorqueAtP90,
            maxAllowableTorqueAtTension85FtLbs = maxTorqueAtP85,
            maxAllowableTorqueAtTension80FtLbs = maxTorqueAtP80,
            combinedTensionLimitAtTorqueKlb = combined100Klb,
            combinedTensionLimit90Klb = combined90Klb,
            combinedTensionLimit85Klb = combined85Klb,
            combinedTensionLimit80Klb = combined80Klb,
            combinedMaxHookloadAtTorqueKlb = combinedMaxHookload90Klb,
            combinedUtilizationPercent = combinedUtilPct,
            torqueUtilizationPercent = torqueUtilPct,
            status = status,
            warnings = warnings,
            curve100 = buildCurve(1.0),
            curve90 = buildCurve(0.90),
            curve85 = buildCurve(0.85),
            curve80 = buildCurve(0.80),
            equationSheet = eqSheet
        )
    }
}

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
    // Exact API RP 7G Torsion-Tension coefficient: 1 / (12 * sqrt(3)) * 2 = 0.096225 ≈ 0.096167
    const val API_7G_TORQUE_COEFF = 0.096167

    /**
     * Evaluates API RP 7G Top-Joint Tension MOP (85% / 90%) and Combined Tension-Torque Yield Envelope:
     *   Q_t = 0.096167 * (J / D) * sqrt(Ym^2 - (P / A)^2)
     * Solving for max allowable tension P under applied torque Q:
     *   P_max(Q) = A * sqrt(Ym^2 - (Q * D / (0.096167 * J))^2)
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

        val wearClass = input.activeSafetyWearClass
        val area = topJoint?.areaFor(wearClass) ?: 4.30
        val ym = topJoint?.minYieldPsi ?: 135_000.0
        val effOd = topJoint?.effectiveOd(wearClass) ?: 4.86
        val polarJ = topJoint?.polarMomentJ(wearClass) ?: 22.8

        val premiumYieldKlb = (topJoint?.tensilePremiumLbs ?: (area * ym)) / 1000.0
        val activeYieldKlb = (area * ym) / 1000.0
        val yieldForCalcKlb = if (wearClass == WearClass.PREMIUM_80) premiumYieldKlb else activeYieldKlb

        val warnFactor = (input.warningMopPercent / 100.0).coerceIn(0.5, 0.99)
        val maxFactor = (input.maxMopPercent / 100.0).coerceIn(warnFactor, 1.0)

        val maxSafeHookload85Klb = yieldForCalcKlb * warnFactor + blockWeightKlb
        val maxSafeHookload90Klb = yieldForCalcKlb * maxFactor + blockWeightKlb
        val pctYield = if (yieldForCalcKlb > 0.0) (actualTopTensionKlb / yieldForCalcKlb) * 100.0 else 0.0

        // API RP 7G Pure Torsional Yield Qt_max (ft-lbs) at P = 0
        val pureTorqueYieldFtLbs = API_7G_TORQUE_COEFF * (polarJ / effOd) * ym
        val appliedTorque = input.appliedSurfaceTorqueFtLbs.coerceAtLeast(0.0)

        // Combined tension capacity at applied surface torque
        fun tensionLimitAtTorqueKlb(torqueFtLbs: Double, derateFactor: Double): Double {
            val scaledYm = ym * derateFactor
            val shearTerm = (torqueFtLbs * effOd) / (API_7G_TORQUE_COEFF * polarJ)
            val rad = (scaledYm * scaledYm) - (shearTerm * shearTerm)
            return if (rad <= 0.0) 0.0 else (area * sqrt(rad)) / 1000.0
        }

        val combined100Klb = tensionLimitAtTorqueKlb(appliedTorque, 1.0)
        val combined90Klb = tensionLimitAtTorqueKlb(appliedTorque, maxFactor)
        val combined85Klb = tensionLimitAtTorqueKlb(appliedTorque, warnFactor)
        val combinedMaxHookload90Klb = combined90Klb + blockWeightKlb
        val combinedUtilPct = if (combined100Klb > 0.0) (actualTopTensionKlb / combined100Klb) * 100.0 else 999.0

        // Build curves for 100%, 90%, 85%, 80% Premium yield envelopes
        fun buildCurve(factor: Double): List<EnvelopePoint> {
            val maxQ = pureTorqueYieldFtLbs * factor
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
            actualTopTensionKlb >= combined90Klb || actualTopTensionKlb >= yieldForCalcKlb * maxFactor -> {
                warnings.add(
                    BiText(
                        "خطر حرج: الشد الفعلي عند أعلى أنبوب (${UnitConverter.fmt(actualTopTensionKlb, 1)} klb) تجاوز حد السلامة ${UnitConverter.fmt(input.maxMopPercent, 0)}% تحت العزم المطبق!",
                        "CRITICAL: Top-joint tension (${UnitConverter.fmt(actualTopTensionKlb, 1)} klb) exceeds ${UnitConverter.fmt(input.maxMopPercent, 0)}% API RP 7G combined yield limit!"
                    )
                )
                SafetyStatus.CRITICAL
            }
            actualTopTensionKlb >= combined85Klb || actualTopTensionKlb >= yieldForCalcKlb * warnFactor -> {
                warnings.add(
                    BiText(
                        "تحذير MOP: الشد الفعلي بين ${UnitConverter.fmt(input.warningMopPercent, 0)}% و ${UnitConverter.fmt(input.maxMopPercent, 0)}% من إجهاد الخضوع — تجنب زيادة العزم أو السحب.",
                        "CAUTION: Top-joint tension is in the ${UnitConverter.fmt(input.warningMopPercent, 0)}%–${UnitConverter.fmt(input.maxMopPercent, 0)}% yield zone — avoid adding torque or overpull."
                    )
                )
                SafetyStatus.CAUTION
            }
            else -> SafetyStatus.SAFE
        }

        if (appliedTorque > 1000.0 && actualTopTensionKlb > yieldForCalcKlb * 0.70) {
            warnings.add(
                BiText(
                    "تنبيه الشد والعزم المركب: تطبيق عزم ${UnitConverter.fmt(appliedTorque, 0)} ft-lbs خفّض قدرة الشد القصوى من ${UnitConverter.fmt(yieldForCalcKlb, 1)} إلى ${UnitConverter.fmt(combined100Klb, 1)} klb.",
                    "Combined Tension–Torque Alert: Applying ${UnitConverter.fmt(appliedTorque, 0)} ft-lbs torque reduces tensile capacity from ${UnitConverter.fmt(yieldForCalcKlb, 1)} to ${UnitConverter.fmt(combined100Klb, 1)} klb."
                )
            )
        }

        val shearTermVal = (appliedTorque * effOd) / (API_7G_TORQUE_COEFF * polarJ)
        val eqSheet = LiveSubstitutionSheet(
            title = BiText(
                "معادلات حدود السلامة API RP 7G (الشد + العزم المركب)",
                "API RP 7G Safety Guardrails (MOP & Combined Tension-Torque)"
            ),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText(
                        "1. الشد الفعلي على أعلى وصلة ونسبة الخضوع",
                        "1. Actual Top-Joint Tension & % of Premium Yield"
                    ),
                    symbolicFormula = "T_top = HL_max − W_block   |   %Yield = (T_top / P_t,prem) × 100",
                    liveSubstitution = "T_top = ${UnitConverter.fmt(maxHookloadKlb, 1)} − ${UnitConverter.fmt(blockWeightKlb, 1)} = ${UnitConverter.fmt(actualTopTensionKlb, 1)} klb",
                    intermediateCalculation = "%Yield = (${UnitConverter.fmt(actualTopTensionKlb, 1)} / ${UnitConverter.fmt(yieldForCalcKlb, 1)}) × 100 = ${UnitConverter.fmt(pctYield, 1)}%",
                    unitCancellation = "[klb] ÷ [klb] × 100 = [%]",
                    resultLine = "Safe HL @${UnitConverter.fmt(input.warningMopPercent, 0)}% = ${UnitConverter.fmtForce(maxSafeHookload85Klb, unitSystem)}  |  @${UnitConverter.fmt(input.maxMopPercent, 0)}% = ${UnitConverter.fmtForce(maxSafeHookload90Klb, unitSystem)}",
                    variables = listOf(
                        VariableChip("HL_max", BiText("أعلى وزن على الخطاف", "Max Hookload"), UnitConverter.fmt(maxHookloadKlb, 1), "klb", VarColorTag.BLUE),
                        VariableChip("W_block", BiText("وزن الكتلة المتحركة", "Traveling Block"), UnitConverter.fmt(blockWeightKlb, 1), "klb", VarColorTag.AMBER),
                        VariableChip("P_t", BiText("خضوع الشد بريميوم", "Premium Tensile Yield"), UnitConverter.fmt(yieldForCalcKlb, 1), "klb", VarColorTag.TEAL)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText(
                        "2. معادلة API RP 7G الدقيقة للشد تحت العزم المركب",
                        "2. Exact API RP 7G Combined Tension-Torque Limit"
                    ),
                    symbolicFormula = "P_max(Q) = A × √[ Y_m² − (Q × D / (0.096167 × J))² ]",
                    liveSubstitution = "P_max = ${UnitConverter.fmt(area, 3)} × √[ ${UnitConverter.fmt(ym, 0)}² − (${UnitConverter.fmt(appliedTorque, 0)} × ${UnitConverter.fmt(effOd, 3)} / (0.096167 × ${UnitConverter.fmt(polarJ, 2)}))² ]",
                    intermediateCalculation = "Shear Term = ${UnitConverter.fmt(shearTermVal, 0)} psi  →  P_max(100%) = ${UnitConverter.fmt(combined100Klb, 1)} klb  |  P_max(${UnitConverter.fmt(input.maxMopPercent, 0)}%) = ${UnitConverter.fmt(combined90Klb, 1)} klb",
                    unitCancellation = "[in²] × √([lb/in²]² − [ft·lb·in / in⁴]²) = [lbs] ÷ 1000 = [klb]",
                    resultLine = "Combined Max HL @${UnitConverter.fmt(input.maxMopPercent, 0)}% = ${UnitConverter.fmtForce(combinedMaxHookload90Klb, unitSystem)} (Utilization: ${UnitConverter.fmt(combinedUtilPct, 1)}%)",
                    variables = listOf(
                        VariableChip("Q", BiText("العزم السطحي المطبق", "Applied Torque"), UnitConverter.fmt(appliedTorque, 0), "ft-lbs", VarColorTag.CRIMSON),
                        VariableChip("Y_m", BiText("إجهاد خضوع المعدن", "Min Yield Strength"), UnitConverter.fmt(ym, 0), "psi", VarColorTag.PURPLE),
                        VariableChip("J", BiText("عزم القصور القطبي", "Polar Moment J"), UnitConverter.fmt(polarJ, 2), "in⁴", VarColorTag.GREEN)
                    )
                )
            ),
            fieldShortcut = FieldShortcut(
                title = BiText(
                    "القاعدة الحقلية السريعة لحساب أقصى سحب آمن (MOP)",
                    "Rig-Floor Quick MOP Rule of Thumb"
                ),
                shortcutFormula = "Max Safe Hookload = (0.85 × P_t,prem) + W_block   (أو 0.90 كحد أقصى)",
                liveShortcutSubstitution = "HL_safe(85%) = (0.85 × ${UnitConverter.fmt(yieldForCalcKlb, 1)}) + ${UnitConverter.fmt(blockWeightKlb, 1)} = ${UnitConverter.fmt(maxSafeHookload85Klb, 1)} klb",
                shortcutResult = "Always subtract W_block from Gauge Hookload before comparing to Pipe Tensile Yield!",
                constantExplanation = BiText(
                    "لماذا المعامل 0.096167 في API RP 7G؟ مشتق من معيار فون ميسز للقص (τ_y = Y_m / √3) مضروباً في تحويل القدم إلى بوصة (1/12) ومعامل 2 من نصف القطر D/2: 2 / (12 × √3) = 0.096225 ≈ 0.096167.",
                    "Why 0.096167 in API RP 7G? It derives from Von Mises shear yield (τ_y = Y_m / √3), ft-to-in conversion (1/12), and radius (D/2): 2 / (12 × √3) = 0.096225 ≈ 0.096167."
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
            pureTorqueLimitKlb = pureTorqueYieldFtLbs / 1000.0,
            combinedTensionLimitAtTorqueKlb = combined100Klb,
            combinedMaxHookloadAtTorqueKlb = combinedMaxHookload90Klb,
            combinedUtilizationPercent = combinedUtilPct,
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

package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.domain.model.BackOffInput
import com.stuckpipe.pro.domain.model.BackOffResult
import com.stuckpipe.pro.domain.model.ComputedSurveyPoint
import com.stuckpipe.pro.domain.model.FieldShortcut
import com.stuckpipe.pro.domain.model.FormulaStep
import com.stuckpipe.pro.domain.model.LiveSubstitutionSheet
import com.stuckpipe.pro.domain.model.MappedStringSection
import com.stuckpipe.pro.domain.model.VarColorTag
import com.stuckpipe.pro.domain.model.VariableChip
import com.stuckpipe.pro.domain.model.WellboreGeometry
import kotlin.math.PI

object BackOffEngine {
    // Shear modulus of steel G = 11.5 × 10^6 psi (standard API / oilfield steel)
    const val SHEAR_MODULUS_STEEL_PSI = 11_500_000.0
    const val SAFE_LHT_MUT_FRACTION = 0.80 // Cap left-hand torque at <= 80% of weakest make-up torque above target

    data class ChecklistItem(
        val id: String,
        val title: BiText,
        val critical: Boolean = true
    )

    val stringShotChecklist = listOf(
        ChecklistItem(
            "fpit",
            BiText(
                "تأكيد عمق نقطة التحرر بجهاز Wireline FPIT وتحديد وصلة الفك العكسي (Tool Joint) أعلى نقطة الاستعصاء بـ 1–2 وصلة",
                "Confirm Free Point with Wireline FPIT and select target tool joint 1–2 joints above stuck point"
            )
        ),
        ChecklistItem(
            "work_pipe",
            BiText(
                "تطبيق عزم يميني (Right-Hand Torque) متدرج لإحكام شد جميع الوصلات فوق الوصلة المستهدفة قبل تطبيق العزم اليساري",
                "Apply progressive Right-Hand Torque (up to 85% MUT) to ensure all joints above target are fully made up"
            )
        ),
        ChecklistItem(
            "neutral_load",
            BiText(
                "ضبط وزن الخطاف عند نقطة التعادل (Zero Tension) للوصلة المستهدفة مع مراعاة اتجاه الاحتكاك (Drag)",
                "Set surface hookload to exact Neutral Point (0 lbs tension) at target joint, verifying drag direction"
            )
        ),
        ChecklistItem(
            "ccl_corr",
            BiText(
                "مطابقة عمق السلك (Wireline CCL Correlation) على وصلة الأنبوب المستهدفة قبل تفجير String Shot",
                "Verify Wireline Casing Collar Locator (CCL) depth correlation directly across the target tool joint"
            )
        ),
        ChecklistItem(
            "lht_hold",
            BiText(
                "تطبيق وتثبيت العزم اليساري (LHT) وعدد اللفات المحسوب تدريجياً وتفريغ العزم العكسي المتراكم ببطء وبأمان",
                "Work and hold Left-Hand Torque (LHT) and calculated turns progressively; lock rotary brake safely before firing"
            )
        ),
        ChecklistItem(
            "radio_silence",
            BiText(
                "تطبيق صمت اللاسلكي وإيقاف اللحام والرادار وإخلاء أرضية الحفارة قبل توصيل وتفجير الشحنة (String Shot Safety)",
                "Enforce full Radio Silence, cease welding/radar, and clear rig floor per explosive firing protocol"
            )
        )
    )

    fun calculate(
        input: BackOffInput,
        mappedString: List<MappedStringSection>,
        trajectory: List<ComputedSurveyPoint>,
        wellbore: WellboreGeometry,
        unitSystem: UnitSystem = UnitSystem.US_OILFIELD
    ): BackOffResult {
        val targetMd = input.targetBackOffMdFt.coerceIn(0.0, wellbore.bitDepthMdFt)
        val bf = wellbore.buoyancyFactor
        val blk = wellbore.travelingBlockWeightKlb

        val buoyedWeightAboveKlb = MinimumCurvatureEngine.computeAxialBuoyedWeightKlb(
            mappedString, trajectory, bf, 0.0, targetMd
        )

        val drag = if (input.useAutoDragFromWellbore) {
            MinimumCurvatureEngine.estimateSoftStringDragKlb(mappedString, trajectory, wellbore, targetMd)
        } else {
            input.dragAllowanceKlb.coerceAtLeast(0.0)
        }

        val neutralStatic = blk + buoyedWeightAboveKlb
        val neutralLow = (neutralStatic - drag).coerceAtLeast(blk)
        val neutralHigh = neutralStatic + drag

        // Weakest connection Make-Up Torque above targetMd
        val sectionsAbove = mappedString.filter { it.topMdFt < targetMd }
        val targetSec = sectionsAbove.lastOrNull()?.section ?: mappedString.firstOrNull()?.section
        val weakestAbove = sectionsAbove
            .filter { it.section.makeUpTorqueFtLbs > 0.0 }
            .minByOrNull { it.section.makeUpTorqueFtLbs }
            ?.section

        val weakestMut = weakestAbove?.makeUpTorqueFtLbs ?: 24_000.0
        val weakestName = weakestAbove?.let { "${it.name} (${it.toolJointType})" } ?: "Drill Pipe Connection"
        val conservativeLht50 = weakestMut * 0.50
        val recommendedLht65 = weakestMut * 0.65
        val maxSafeLht = weakestMut * SAFE_LHT_MUT_FRACTION
        val appliedLht = input.desiredLeftHandTorqueFtLbs.coerceAtLeast(0.0)
        val exceedsSafe = appliedLht > maxSafeLht

        // Composite Torsional Twist: θ = Σ [ (T_in_lbs * L_in) / (J_i * G) ]
        // T_in_lbs = appliedLht * 12, L_in = segLenFt * 12  =>  144 * T_ft_lbs * L_ft / (J * G)
        var totalThetaRad = 0.0
        for (ms in sectionsAbove) {
            val segBot = minOf(ms.bottomMdFt, targetMd)
            val segLenFt = (segBot - ms.topMdFt).coerceAtLeast(0.0)
            if (segLenFt <= 0.0) continue
            val j = ms.section.polarMomentJ().coerceAtLeast(0.1)
            val dTheta = (144.0 * appliedLht * segLenFt) / (j * SHEAR_MODULUS_STEEL_PSI)
            totalThetaRad += dTheta
        }

        val twistDeg = Math.toDegrees(totalThetaRad)
        val twistTurns = totalThetaRad / (2.0 * PI)

        val topJ = sectionsAbove.firstOrNull()?.section?.polarMomentJ() ?: 22.8
        val cuttingAdvice = if (exceedsSafe || targetMd > wellbore.casingShoeMdFt + 2000.0) {
            BiText(
                "بدائل القطع المتاحة: في حال فشل الـ String Shot Back-Off أو ارتفاع العزم اليساري عن الحد الآمن، يُوصى باستخدام قاطع كيميائي (Chemical Cutter) أو قاطع ميكانيكي (Mechanical / Severing Tool) فوق نقطة الاستعصاء للنزول بـ Overshot لاحقاً.",
                "Alternative Severing Options: If String Shot Back-Off fails or safe LHT cannot be transmitted due to high dogleg/friction, deploy a Wireline Chemical Cutter (clean bevel cut, ideal for Overshot fishing) or Mechanical Pipe Cutter."
            )
        } else {
            BiText(
                "عملية String Shot Back-Off مناسبة جداً: العزم اليساري ضمن الحد الآمن (≤80% من MUT) وعمق الفك يسمح بنقل العزم بكفاءة. أبقِ القاطع الكيميائي (Chemical Cutter) كخطة بديلة.",
                "String Shot Back-Off is well-suited: LHT is within safe 80% MUT limit and torque transfer to target depth is favorable. Keep Chemical Cutter on standby as Plan B."
            )
        }

        val eqSheet = LiveSubstitutionSheet(
            title = BiText(
                "معادلات الفك العكسي (نقطة التعادل + التواء العمود)",
                "Back-Off Equations (Neutral Point & Torsional Twist)"
            ),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText("1. معامل الطفو وحمل الخطاف عند نقطة التعادل (0 lbs)", "1. Buoyancy Factor & Zero-Tension Surface Hookload"),
                    symbolicFormula = "BF = 1 − (MW / 65.5)   |   HL_neutral = W_block + Σ(W_i × L_i × BF × cos(Inc)) ± Drag",
                    liveSubstitution = "BF = 1 − (${UnitConverter.fmt(wellbore.mudWeightPpg, 2)} / 65.5) = ${UnitConverter.fmt(bf, 4)}  |  HL_neutral = ${UnitConverter.fmt(blk, 1)} + ${UnitConverter.fmt(buoyedWeightAboveKlb, 1)} ± ${UnitConverter.fmt(drag, 1)}",
                    intermediateCalculation = "Static Neutral = ${UnitConverter.fmt(neutralStatic, 1)} klb  |  Range (Slack/Pull): ${UnitConverter.fmt(neutralLow, 1)} – ${UnitConverter.fmt(neutralHigh, 1)} klb",
                    unitCancellation = "[klb] + [lb/ft × ft ÷ 1000] = [klb]",
                    resultLine = "Target Neutral Hookload = ${UnitConverter.fmtForce(neutralStatic, unitSystem)} (Window: ${UnitConverter.fmt(neutralLow, 1)}–${UnitConverter.fmt(neutralHigh, 1)} klb)",
                    variables = listOf(
                        VariableChip("BF", BiText("معامل الطفو", "Buoyancy Factor"), UnitConverter.fmt(bf, 4), "", VarColorTag.TEAL),
                        VariableChip("W_above", BiText("الوزن المغمور فوق الوصلة", "Buoyed Wt Above"), UnitConverter.fmt(buoyedWeightAboveKlb, 1), "klb", VarColorTag.BLUE),
                        VariableChip("W_block", BiText("وزن الكتلة المتحركة", "Block Weight"), UnitConverter.fmt(blk, 1), "klb", VarColorTag.AMBER)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("2. زاوية وعدد لفات الالتواء اليساري (Torsional Twist)", "2. Left-Hand Torque Twist Angle & Turns"),
                    symbolicFormula = "θ (rad) = (144 × T_ft·lbs × L_ft) / (J × G)   |   Turns = θ / (2π)",
                    liveSubstitution = "θ ≈ (144 × ${UnitConverter.fmt(appliedLht, 0)} × ${UnitConverter.fmt(targetMd, 0)}) / (${UnitConverter.fmt(topJ, 2)} × 11.5×10⁶)  [summed per section]",
                    intermediateCalculation = "θ = ${UnitConverter.fmt(totalThetaRad, 2)} rad = ${UnitConverter.fmt(twistDeg, 0)}°  →  Turns = ${UnitConverter.fmt(totalThetaRad, 2)} / 6.2832",
                    unitCancellation = "[12 in/ft × ft·lb × 12 in/ft × ft] ÷ [in⁴ × lb/in²] = [in²·lb] ÷ [in²·lb] = [rad]",
                    resultLine = "Left-Hand Turns = ${UnitConverter.fmt(twistTurns, 2)} turns (${UnitConverter.fmt(twistDeg, 0)}°)  |  Safe LHT Cap = ${UnitConverter.fmtTorque(maxSafeLht, unitSystem)}",
                    variables = listOf(
                        VariableChip("T", BiText("العزم اليساري LHT", "Left-Hand Torque"), UnitConverter.fmt(appliedLht, 0), "ft-lbs", VarColorTag.CRIMSON),
                        VariableChip("L", BiText("عمق الوصلة المستهدفة", "Target Back-Off MD"), UnitConverter.fmt(targetMd, 0), "ft", VarColorTag.BLUE),
                        VariableChip("J", BiText("عزم القصور القطبي", "Polar Moment J"), UnitConverter.fmt(topJ, 2), "in⁴", VarColorTag.GREEN),
                        VariableChip("G", BiText("معامل القص للصلب", "Shear Modulus G"), "11.5×10⁶", "psi", VarColorTag.PURPLE)
                    )
                )
            ),
            fieldShortcut = FieldShortcut(
                title = BiText("قاعدة الحقل السريعة لحساب لفات العزم اليساري", "Rig-Floor Quick Rule for Back-Off Turns"),
                shortcutFormula = "Turns ≈ (T_ft·lbs × L_ft) / (501,700 × J)   ≈  0.5 – 1.0 turn per 1,000 ft",
                liveShortcutSubstitution = "Turns ≈ (${UnitConverter.fmt(appliedLht, 0)} × ${UnitConverter.fmt(targetMd, 0)}) / (501,700 × ${UnitConverter.fmt(topJ, 2)}) = ${UnitConverter.fmt((appliedLht * targetMd) / (501_700.0 * topJ), 2)} turns",
                shortcutResult = "Always keep LHT ≤ 80% of weakest MUT (${UnitConverter.fmt(maxSafeLht, 0)} ft-lbs) so you don't back off shallow!",
                constantExplanation = BiText(
                    "لماذا الرقم 65.5 في معامل الطفو؟ لأن كثافة الصلب = 65.5 lb/gal (490 lb/ft³ ÷ 7.4805 gal/ft³ = 65.5 ppg). ولماذا 501,700 في لفات الالتواء؟ لأن (2π × 11,500,000) / 144 = 501,781!",
                    "Why 65.5 in Buoyancy Factor? Steel density = 490 lb/ft³ ÷ 7.4805 gal/ft³ = 65.5 ppg. Why 501,700 for turns? (2π × 11,500,000) / 144 = 501,781!"
                )
            )
        )

        return BackOffResult(
            targetMdFt = targetMd,
            targetSectionName = targetSec?.name ?: "Drill Pipe",
            buoyedWeightAboveTargetKlb = buoyedWeightAboveKlb,
            neutralPointHookloadKlb = neutralStatic,
            neutralHookloadLowDragKlb = neutralLow,
            neutralHookloadHighDragKlb = neutralHigh,
            weakestMakeUpTorqueAboveFtLbs = weakestMut,
            weakestJointName = weakestName,
            conservativeLht50FtLbs = conservativeLht50,
            recommendedLht65FtLbs = recommendedLht65,
            maxSafeLeftHandTorqueFtLbs = maxSafeLht,
            appliedLhtFtLbs = appliedLht,
            exceedsSafeLht = exceedsSafe,
            twistRadians = totalThetaRad,
            twistDegrees = twistDeg,
            twistTurns = twistTurns,
            alternativeCuttingAdvice = cuttingAdvice,
            equationSheet = eqSheet
        )
    }
}

package com.stuckpipe.pro.domain.engine

import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.domain.model.ComputedSurveyPoint
import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.FormulaStep
import com.stuckpipe.pro.domain.model.LiveSubstitutionSheet
import com.stuckpipe.pro.domain.model.MappedStringSection
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.SafetyStatus
import com.stuckpipe.pro.domain.model.StringWeightSummary
import com.stuckpipe.pro.domain.model.SurveyStation
import com.stuckpipe.pro.domain.model.VarColorTag
import com.stuckpipe.pro.domain.model.VariableChip
import com.stuckpipe.pro.domain.model.WellboreGeometry
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object MinimumCurvatureEngine {

    /**
     * Computes full 3D wellbore trajectory using the industry-standard Minimum Curvature Method.
     */
    fun computeTrajectory(stations: List<SurveyStation>, totalMdFt: Double): List<ComputedSurveyPoint> {
        val sorted = stations
            .sortedBy { it.mdFt }
            .distinctBy { it.mdFt }
            .toMutableList()

        if (sorted.isEmpty() || sorted.first().mdFt > 0.0) {
            sorted.add(0, SurveyStation("surf", 0.0, 0.0, 0.0))
        }
        if (sorted.last().mdFt < totalMdFt) {
            val last = sorted.last()
            sorted.add(SurveyStation("td_ext", totalMdFt, last.inclinationDeg, last.azimuthDeg))
        }

        val result = mutableListOf<ComputedSurveyPoint>()
        var tvd = 0.0
        var north = 0.0
        var east = 0.0

        sorted.forEachIndexed { idx, st ->
            if (idx == 0) {
                result.add(
                    ComputedSurveyPoint(
                        mdFt = st.mdFt,
                        inclinationDeg = st.inclinationDeg,
                        azimuthDeg = st.azimuthDeg,
                        tvdFt = 0.0,
                        northFt = 0.0,
                        eastFt = 0.0,
                        dlsDegPer100Ft = 0.0,
                        doglegRad = 0.0,
                        ratioFactor = 1.0
                    )
                )
            } else {
                val prev = sorted[idx - 1]
                val dMd = (st.mdFt - prev.mdFt).coerceAtLeast(0.0)
                val i1 = Math.toRadians(prev.inclinationDeg)
                val i2 = Math.toRadians(st.inclinationDeg)
                val a1 = Math.toRadians(prev.azimuthDeg)
                val a2 = Math.toRadians(st.azimuthDeg)

                val cosDl = (cos(i2 - i1) - sin(i1) * sin(i2) * (1.0 - cos(a2 - a1)))
                    .coerceIn(-1.0, 1.0)
                val dl = acos(cosDl)
                val rf = if (dl < 1e-6) 1.0 else (2.0 / dl) * tan(dl / 2.0)

                val dTvd = 0.5 * dMd * (cos(i1) + cos(i2)) * rf
                val dNorth = 0.5 * dMd * (sin(i1) * cos(a1) + sin(i2) * cos(a2)) * rf
                val dEast = 0.5 * dMd * (sin(i1) * sin(a1) + sin(i2) * sin(a2)) * rf
                val dls = if (dMd > 0.0) Math.toDegrees(dl) * (100.0 / dMd) else 0.0

                tvd += dTvd
                north += dNorth
                east += dEast

                result.add(
                    ComputedSurveyPoint(
                        mdFt = st.mdFt,
                        inclinationDeg = st.inclinationDeg,
                        azimuthDeg = st.azimuthDeg,
                        tvdFt = tvd,
                        northFt = north,
                        eastFt = east,
                        dlsDegPer100Ft = dls,
                        doglegRad = dl,
                        ratioFactor = rf
                    )
                )
            }
        }
        return result
    }

    /**
     * Interpolates TVD and Inclination at any Measured Depth (MD) along the computed trajectory.
     */
    fun interpolateAtMd(trajectory: List<ComputedSurveyPoint>, mdFt: Double): Pair<Double, Double> {
        if (trajectory.isEmpty()) return mdFt to 0.0
        val clampedMd = mdFt.coerceAtLeast(0.0)
        if (clampedMd <= trajectory.first().mdFt) {
            return trajectory.first().tvdFt to trajectory.first().inclinationDeg
        }
        if (clampedMd >= trajectory.last().mdFt) {
            val last = trajectory.last()
            val extraMd = clampedMd - last.mdFt
            val extraTvd = extraMd * cos(Math.toRadians(last.inclinationDeg))
            return (last.tvdFt + extraTvd) to last.inclinationDeg
        }

        for (i in 1 until trajectory.size) {
            val p1 = trajectory[i - 1]
            val p2 = trajectory[i]
            if (clampedMd in p1.mdFt..p2.mdFt) {
                val span = (p2.mdFt - p1.mdFt).coerceAtLeast(1e-6)
                val frac = (clampedMd - p1.mdFt) / span
                val inc = p1.inclinationDeg + frac * (p2.inclinationDeg - p1.inclinationDeg)
                val tvd = p1.tvdFt + frac * (p2.tvdFt - p1.tvdFt)
                return tvd to inc
            }
        }
        return trajectory.last().tvdFt to trajectory.last().inclinationDeg
    }

    /**
     * Maps ordered drill string sections (ordered from Bit upward) into surface-downward
     * depth intervals [topMdFt, bottomMdFt], matching bitDepthMdFt.
     */
    fun mapDrillString(
        sectionsFromBit: List<DrillStringSection>,
        bitDepthMdFt: Double
    ): List<MappedStringSection> {
        if (sectionsFromBit.isEmpty()) return emptyList()
        val sortedFromBit = sectionsFromBit.sortedBy { it.orderFromBit }
        val mapped = mutableListOf<MappedStringSection>()
        var cursorBottom = bitDepthMdFt

        sortedFromBit.forEachIndexed { idx, sec ->
            val isTopMost = idx == sortedFromBit.lastIndex
            val effectiveLength = if (isTopMost && cursorBottom > 0.0) {
                // Topmost drill pipe reaches surface if total length differs slightly, or uses specified length
                if (sec.lengthFt <= 0.0) cursorBottom else sec.lengthFt
            } else {
                sec.lengthFt.coerceAtLeast(0.0)
            }
            val topMd = (cursorBottom - effectiveLength).coerceAtLeast(0.0)
            mapped.add(
                MappedStringSection(
                    section = sec,
                    topMdFt = topMd,
                    bottomMdFt = cursorBottom
                )
            )
            cursorBottom = topMd
        }

        // Return ordered from Surface (0 ft) down to Bit (TD) for clean top-down solving
        return mapped.sortedBy { it.topMdFt }
    }

    /**
     * Computes axial buoyed weight (in klb) of the drill string between [fromMdFt] and [toMdFt],
     * factoring in inclination cos(Inc) across the trajectory.
     */
    fun computeAxialBuoyedWeightKlb(
        mappedString: List<MappedStringSection>,
        trajectory: List<ComputedSurveyPoint>,
        buoyancyFactor: Double,
        fromMdFt: Double,
        toMdFt: Double
    ): Double {
        if (toMdFt <= fromMdFt) return 0.0
        var totalLbs = 0.0

        for (ms in mappedString) {
            val segTop = maxOf(ms.topMdFt, fromMdFt)
            val segBot = minOf(ms.bottomMdFt, toMdFt)
            if (segBot <= segTop) continue

            // Sub-discretize every 200 ft for accurate cos(Inc) integration along curved sections
            val steps = ((segBot - segTop) / 200.0).toInt().coerceAtLeast(1)
            val dL = (segBot - segTop) / steps
            for (k in 0 until steps) {
                val midMd = segTop + (k + 0.5) * dL
                val (_, incDeg) = interpolateAtMd(trajectory, midMd)
                val axialWeight = ms.section.nominalWeightPpf * dL * buoyancyFactor * cos(Math.toRadians(incDeg))
                totalLbs += axialWeight
            }
        }
        return totalLbs / 1000.0
    }

    /**
     * Soft-String Torque & Drag model: estimates cumulative hole drag (klb) from surface down to [toMdFt]
     * using friction factor mu, pipe buoyed weight sin(Inc), and dogleg normal side-force.
     */
    fun estimateSoftStringDragKlb(
        mappedString: List<MappedStringSection>,
        trajectory: List<ComputedSurveyPoint>,
        wellbore: WellboreGeometry,
        toMdFt: Double
    ): Double {
        if (!wellbore.useAutoDragFromMu) return wellbore.manualHoleDragKlb.coerceAtLeast(0.0)
        if (toMdFt <= 0.0) return 0.0

        val bf = wellbore.buoyancyFactor
        val mu = wellbore.frictionFactorMu.coerceIn(0.0, 0.8)
        var cumulativeTensionLbs = 0.0
        var totalDragLbs = 0.0

        // Integrate bottom-up from toMdFt to surface (0 ft)
        val sectionsInRange = mappedString.reversed()
        for (ms in sectionsInRange) {
            val segTop = maxOf(ms.topMdFt, 0.0)
            val segBot = minOf(ms.bottomMdFt, toMdFt)
            if (segBot <= segTop) continue

            val steps = ((segBot - segTop) / 250.0).toInt().coerceAtLeast(1)
            val dL = (segBot - segTop) / steps
            for (k in steps - 1 downTo 0) {
                val mdLow = segTop + k * dL
                val mdHigh = mdLow + dL
                val (_, inc1) = interpolateAtMd(trajectory, mdLow)
                val (_, inc2) = interpolateAtMd(trajectory, mdHigh)
                val avgIncRad = Math.toRadians((inc1 + inc2) / 2.0)
                val dIncRad = Math.toRadians(inc2 - inc1)

                val wBuoyed = ms.section.nominalWeightPpf * dL * bf
                val nWeight = wBuoyed * sin(avgIncRad)
                val nDogleg = cumulativeTensionLbs * kotlin.math.abs(dIncRad)
                val normalForce = sqrt(nWeight * nWeight + nDogleg * nDogleg)
                val segDrag = mu * normalForce

                totalDragLbs += segDrag
                cumulativeTensionLbs += wBuoyed * cos(avgIncRad) + segDrag
            }
        }
        return totalDragLbs / 1000.0
    }

    fun maxDoglegSeverity(trajectory: List<ComputedSurveyPoint>): Double =
        trajectory.maxOfOrNull { it.dlsDegPer100Ft } ?: 0.0

    /**
     * Calculates complete Drill String Air Weight, Buoyed Weight (Vertical & Axial),
     * Expected Static / Pickup / Slack-Off Hookloads, and Weight Indicator Calibration Check
     * so engineers can verify whether the rig Martin-Decker Weight Indicator is reading accurately.
     */
    fun computeStringWeightSummary(
        mappedString: List<MappedStringSection>,
        trajectory: List<ComputedSurveyPoint>,
        wellbore: WellboreGeometry,
        observedRotatingHookloadKlb: Double? = null,
        unitSystem: UnitSystem = UnitSystem.US_OILFIELD
    ): StringWeightSummary {
        val bf = wellbore.buoyancyFactor
        val blk = wellbore.travelingBlockWeightKlb

        var totalLen = 0.0
        var bhaAirLbs = 0.0
        var dpAirLbs = 0.0
        for (ms in mappedString) {
            val len = ms.lengthFt
            totalLen += len
            val wLbs = ms.section.nominalWeightPpf * len
            if (ms.section.category == PipeCategory.DRILL_PIPE) {
                dpAirLbs += wLbs
            } else {
                bhaAirLbs += wLbs
            }
        }

        val totalAirKlb = (bhaAirLbs + dpAirLbs) / 1000.0
        val buoyedVertKlb = totalAirKlb * bf
        val buoyedAxialKlb = computeAxialBuoyedWeightKlb(
            mappedString, trajectory, bf, 0.0, wellbore.bitDepthMdFt
        )
        val fullDragKlb = estimateSoftStringDragKlb(
            mappedString, trajectory, wellbore, wellbore.bitDepthMdFt
        )

        val expectedStaticHl = blk + buoyedAxialKlb
        val expectedPickupHl = expectedStaticHl + fullDragKlb
        val expectedSlackOffHl = (expectedStaticHl - fullDragKlb).coerceAtLeast(blk)

        val obs = observedRotatingHookloadKlb?.takeIf { it > 0.0 }
        val errKlb = obs?.let { it - expectedStaticHl }
        val errPct = errKlb?.let { (it / expectedStaticHl.coerceAtLeast(1.0)) * 100.0 }

        val (indStatus, indMsg) = when {
            obs == null || errKlb == null || errPct == null -> SafetyStatus.SAFE to BiText(
                "أدخل قراءة مؤشر الوزن الفعلية أثناء الدوران الحر (Rotating Off-Bottom) لمقارنتها بالحمل النظري (${UnitConverter.fmtForce(expectedStaticHl, unitSystem)}) والتحقق من دقة المؤشر.",
                "Enter actual rig Weight Indicator reading (Rotating Off-Bottom) to compare against calculated theoretical Hookload (${UnitConverter.fmtForce(expectedStaticHl, unitSystem)})."
            )
            abs(errPct) <= 5.0 && abs(errKlb) <= 10.0 -> SafetyStatus.SAFE to BiText(
                "مؤشر الوزن سليم ودقيق ✓ (الفارق ${UnitConverter.fmt(errKlb, 1)} klb أي ${UnitConverter.fmt(errPct, 1)}% فقط — ضمن النطاق الطبيعي ±5%).",
                "Weight Indicator is ACCURATE ✓ (Offset ${UnitConverter.fmt(errKlb, 1)} klb / ${UnitConverter.fmt(errPct, 1)}% — within ±5% tolerance)."
            )
            abs(errPct) <= 10.0 -> SafetyStatus.CAUTION to BiText(
                "انحراف متوسط في مؤشر الوزن ⚠ (الفارق ${UnitConverter.fmt(errKlb, 1)} klb / ${UnitConverter.fmt(errPct, 1)}%). تحقق من وزن الكتلة المتحركة، معايرة الـ Deadline Anchor، أو كثافة الطين.",
                "Moderate Weight Indicator Drift ⚠ (Offset ${UnitConverter.fmt(errKlb, 1)} klb / ${UnitConverter.fmt(errPct, 1)}%). Verify Traveling Block weight, Deadline Anchor calibration, or actual mud weight."
            )
            else -> SafetyStatus.CRITICAL to BiText(
                "خطأ كبير في قراءة مؤشر الوزن ✖ (الفارق ${UnitConverter.fmt(errKlb, 1)} klb / ${UnitConverter.fmt(errPct, 1)}%)! راجع أطوال/أوزان العمود في التطبيق أو عاير مؤشر الوزن قبل حساب Back-Off أو MOP!",
                "MAJOR Weight Indicator Discrepancy ✖ (Offset ${UnitConverter.fmt(errKlb, 1)} klb / ${UnitConverter.fmt(errPct, 1)}%)! Recheck BHA/DP tally or recalibrate rig Weight Indicator before MOP or Back-Off!"
            )
        }

        val eqSheet = LiveSubstitutionSheet(
            title = BiText(
                "معادلات وزن عمود الحفر الكامل والتحقق من مؤشر الوزن",
                "Complete Drill String Weight & Expected Hookload Equations"
            ),
            steps = listOf(
                FormulaStep(
                    stepTitle = BiText("1. الوزن الجاف (في الهواء) والوزن المغمور في الطين", "1. Total Air Weight & Buoyed Weight in Mud"),
                    symbolicFormula = "W_air = Σ(W_i × L_i) / 1000   |   W_buoy,axial = Σ(W_i × L_i × BF × cos(Inc)) / 1000",
                    liveSubstitution = "W_air = BHA (${UnitConverter.fmt(bhaAirLbs / 1000.0, 1)}) + DP (${UnitConverter.fmt(dpAirLbs / 1000.0, 1)}) = ${UnitConverter.fmt(totalAirKlb, 1)} klb  |  BF = ${UnitConverter.fmt(bf, 4)}",
                    intermediateCalculation = "W_buoy (vertical) = ${UnitConverter.fmt(buoyedVertKlb, 1)} klb  |  W_buoy (axial w/ Inc) = ${UnitConverter.fmt(buoyedAxialKlb, 1)} klb",
                    unitCancellation = "[lb/ft × ft ÷ 1000] = [klb]",
                    resultLine = "Air: ${UnitConverter.fmtForce(totalAirKlb, unitSystem)}  |  Buoyed Axial: ${UnitConverter.fmtForce(buoyedAxialKlb, unitSystem)}",
                    variables = listOf(
                        VariableChip("W_air", BiText("الوزن في الهواء", "Air Weight"), UnitConverter.fmt(totalAirKlb, 1), "klb", VarColorTag.BLUE),
                        VariableChip("BF", BiText("معامل الطفو", "Buoyancy"), UnitConverter.fmt(bf, 4), "", VarColorTag.TEAL),
                        VariableChip("W_ax", BiText("الوزن المغمور المحوري", "Axial Buoyed"), UnitConverter.fmt(buoyedAxialKlb, 1), "klb", VarColorTag.PURPLE)
                    )
                ),
                FormulaStep(
                    stepTitle = BiText("2. حمل الخطاف المتوقع (ثابت / سحب / إنزال) لمقارنة مؤشر الوزن", "2. Expected Static, Pickup & Slack-Off Hookloads"),
                    symbolicFormula = "HL_static = W_block + W_buoy,axial   |   HL_PU = HL_static + Drag   |   HL_SO = HL_static − Drag",
                    liveSubstitution = "HL_static = ${UnitConverter.fmt(blk, 1)} + ${UnitConverter.fmt(buoyedAxialKlb, 1)} = ${UnitConverter.fmt(expectedStaticHl, 1)} klb  (Drag = ${UnitConverter.fmt(fullDragKlb, 1)} klb)",
                    intermediateCalculation = "Expected Pickup (POOH) = ${UnitConverter.fmt(expectedPickupHl, 1)} klb  |  Expected Slack-Off (RIH) = ${UnitConverter.fmt(expectedSlackOffHl, 1)} klb",
                    unitCancellation = "[klb] + [klb] = [klb]",
                    resultLine = "Expected Weight Indicator (Rotating Off-Bottom) = ${UnitConverter.fmtForce(expectedStaticHl, unitSystem)}",
                    variables = listOf(
                        VariableChip("W_blk", BiText("وزن الكتلة المتحركة", "Block Weight"), UnitConverter.fmt(blk, 1), "klb", VarColorTag.AMBER),
                        VariableChip("HL_st", BiText("الحمل النظري المتوقع", "Expected HL"), UnitConverter.fmt(expectedStaticHl, 1), "klb", VarColorTag.GREEN)
                    )
                )
            )
        )

        return StringWeightSummary(
            totalLengthFt = totalLen,
            bhaAirWeightKlb = bhaAirLbs / 1000.0,
            dpAirWeightKlb = dpAirLbs / 1000.0,
            totalAirWeightKlb = totalAirKlb,
            totalBuoyedVerticalKlb = buoyedVertKlb,
            totalBuoyedAxialKlb = buoyedAxialKlb,
            travelingBlockKlb = blk,
            estimatedFullDragKlb = fullDragKlb,
            expectedStaticHookloadKlb = expectedStaticHl,
            expectedPickupHookloadKlb = expectedPickupHl,
            expectedSlackOffHookloadKlb = expectedSlackOffHl,
            observedRotatingHookloadKlb = obs,
            indicatorErrorKlb = errKlb,
            indicatorErrorPercent = errPct,
            indicatorStatus = indStatus,
            indicatorMessage = indMsg,
            equationSheet = eqSheet
        )
    }
}

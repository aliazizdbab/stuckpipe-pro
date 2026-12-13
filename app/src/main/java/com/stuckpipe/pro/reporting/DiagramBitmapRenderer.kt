package com.stuckpipe.pro.reporting

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.domain.model.BackOffResult
import com.stuckpipe.pro.domain.model.FreePointInput
import com.stuckpipe.pro.domain.model.FreePointResult
import com.stuckpipe.pro.domain.model.MappedStringSection
import com.stuckpipe.pro.domain.model.PillResult
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.SafetyLimitResult
import com.stuckpipe.pro.domain.model.WellboreGeometry
import kotlin.math.max

/**
 * Renders all 4 engineering diagrams at 300 DPI print-grade resolution (1600x1000 px)
 * for direct embedding into PDF and Microsoft Word (.docx) reports.
 */
object DiagramBitmapRenderer {

    private fun makePaint(color: Int, stroke: Float = 0f, style: Paint.Style = Paint.Style.FILL): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.strokeWidth = stroke
            this.style = style
        }

    private fun makeTextPaint(color: Int, sizePx: Float, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT): Paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            this.textSize = sizePx
            this.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            this.textAlign = align
        }

    fun renderWellboreSchematic(
        wellbore: WellboreGeometry,
        mappedString: List<MappedStringSection>,
        freePoint: FreePointResult,
        pill: PillResult,
        backOff: BackOffResult,
        unitSystem: UnitSystem,
        width: Int = 1500,
        height: Int = 1050
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        val titlePaint = makeTextPaint(Color.parseColor("#0D253F"), 34f, bold = true)
        val labelPaint = makeTextPaint(Color.parseColor("#1E293B"), 22f)
        val smallBold = makeTextPaint(Color.parseColor("#0F172A"), 21f, bold = true)
        val axisPaint = makePaint(Color.parseColor("#64748B"), 2.5f, Paint.Style.STROKE)
        val gridPaint = makePaint(Color.parseColor("#E2E8F0"), 1.5f, Paint.Style.STROKE)

        c.drawText("Wellbore & Composite Drill String Schematic", 45f, 52f, titlePaint)

        val topY = 100f
        val botY = height - 70f
        val spanY = botY - topY
        val td = wellbore.bitDepthMdFt.coerceAtLeast(1000.0)
        fun yForMd(md: Double): Float = topY + ((md / td).coerceIn(0.0, 1.0) * spanY).toFloat()

        val centerX = 480f
        val csgHalfW = 125f
        val ohHalfW = 92f

        // Depth axis on left
        val axisX = 150f
        c.drawLine(axisX, topY, axisX, botY, axisPaint)
        for (i in 0..5) {
            val md = td * i / 5.0
            val y = yForMd(md)
            c.drawLine(axisX - 10f, y, centerX + 260f, y, gridPaint)
            c.drawText(UnitConverter.fmtDepth(md, unitSystem, 0), axisX - 18f, y + 7f, makeTextPaint(Color.parseColor("#334155"), 20f, align = Paint.Align.RIGHT))
        }

        // Open Hole background
        val shoeY = yForMd(wellbore.casingShoeMdFt)
        c.drawRect(centerX - ohHalfW, shoeY, centerX + ohHalfW, botY, makePaint(Color.parseColor("#FEF3C7")))
        c.drawRect(centerX - ohHalfW, shoeY, centerX + ohHalfW, botY, makePaint(Color.parseColor("#B45309"), 3f, Paint.Style.STROKE))

        // Casing section (0 to shoe)
        c.drawRect(centerX - csgHalfW, topY, centerX + csgHalfW, shoeY, makePaint(Color.parseColor("#E2E8F0")))
        c.drawRect(centerX - csgHalfW, topY, centerX + csgHalfW, shoeY, makePaint(Color.parseColor("#334155"), 5f, Paint.Style.STROKE))

        // Casing Shoe triangles
        val shoePaint = makePaint(Color.parseColor("#0F172A"))
        val leftShoe = Path().apply {
            moveTo(centerX - csgHalfW, shoeY - 24f)
            lineTo(centerX - csgHalfW - 22f, shoeY)
            lineTo(centerX - csgHalfW, shoeY)
            close()
        }
        val rightShoe = Path().apply {
            moveTo(centerX + csgHalfW, shoeY - 24f)
            lineTo(centerX + csgHalfW + 22f, shoeY)
            lineTo(centerX + csgHalfW, shoeY)
            close()
        }
        c.drawPath(leftShoe, shoePaint)
        c.drawPath(rightShoe, shoePaint)

        // Spotting Pill Annular Zone (translucent teal)
        val pillTopY = yForMd(pill.pillTopMdFt)
        val pillBotY = yForMd(pill.pillBottomMdFt)
        c.drawRect(centerX - ohHalfW + 3f, pillTopY, centerX + ohHalfW - 3f, pillBotY, makePaint(Color.argb(115, 13, 148, 136)))

        // Free Point Sensitivity Band (Prem 80% to New 100%)
        val fpTopY = yForMd(minOf(freePoint.freePointPremiumFt, freePoint.freePointNewFt))
        val fpBotY = yForMd(maxOf(freePoint.freePointPremiumFt, freePoint.freePointNewFt))
        c.drawRect(centerX - csgHalfW - 28f, fpTopY, centerX + csgHalfW + 28f, max(fpBotY, fpTopY + 12f), makePaint(Color.argb(90, 239, 68, 68)))

        // Drill String Sections
        for (ms in mappedString) {
            val y1 = yForMd(ms.topMdFt)
            val y2 = yForMd(ms.bottomMdFt)
            val (halfW, fillCol) = when (ms.section.category) {
                PipeCategory.DRILL_PIPE -> 24f to Color.parseColor("#2563EB")
                PipeCategory.HWDP -> 34f to Color.parseColor("#7C3AED")
                PipeCategory.DRILLING_JAR -> 42f to Color.parseColor("#EA580C")
                PipeCategory.DRILL_COLLAR -> 46f to Color.parseColor("#334155")
                else -> 38f to Color.parseColor("#475569")
            }
            c.drawRect(centerX - halfW, y1, centerX + halfW, max(y2, y1 + 8f), makePaint(fillCol))
            c.drawRect(centerX - halfW, y1, centerX + halfW, max(y2, y1 + 8f), makePaint(Color.BLACK, 1.8f, Paint.Style.STROKE))
        }

        // KOP / Window marker
        val kopY = yForMd(wellbore.kopOrWindowMdFt)
        val dashPaint = makePaint(Color.parseColor("#9333EA"), 3f, Paint.Style.STROKE).apply {
            pathEffect = DashPathEffect(floatArrayOf(12f, 8f), 0f)
        }
        c.drawLine(centerX - csgHalfW - 40f, kopY, centerX + csgHalfW + 60f, kopY, dashPaint)

        // Target Back-Off Joint marker
        val boY = yForMd(backOff.targetMdFt)
        val boPaint = makePaint(Color.parseColor("#DC2626"), 4f, Paint.Style.STROKE).apply {
            pathEffect = DashPathEffect(floatArrayOf(16f, 6f), 0f)
        }
        c.drawLine(centerX - csgHalfW - 40f, boY, centerX + csgHalfW + 60f, boY, boPaint)

        // Callouts & Legend on the right side
        val rx = 740f
        var ly = 135f
        c.drawText("Key Depth Markers & Zones", rx, ly, makeTextPaint(Color.parseColor("#0D253F"), 26f, bold = true))
        ly += 42f

        fun legendRow(color: Int, text: String) {
            c.drawRoundRect(RectF(rx, ly - 20f, rx + 26f, ly + 4f), 4f, 4f, makePaint(color))
            c.drawText(text, rx + 38f, ly, labelPaint)
            ly += 38f
        }

        legendRow(Color.parseColor("#9333EA"), "KOP / Whipstock Window: ${UnitConverter.fmtDepth(wellbore.kopOrWindowMdFt, unitSystem)}")
        legendRow(Color.parseColor("#334155"), "Casing Shoe (${wellbore.casingOdIn}\"): ${UnitConverter.fmtDepth(wellbore.casingShoeMdFt, unitSystem)}")
        legendRow(Color.parseColor("#EF4444"), "Free Point Band: ${UnitConverter.fmtDepth(freePoint.freePointPremiumFt, unitSystem)} – ${UnitConverter.fmtDepth(freePoint.freePointNewFt, unitSystem)}")
        legendRow(Color.parseColor("#0D9488"), "Spotting Pill Zone: ${UnitConverter.fmtDepth(pill.pillTopMdFt, unitSystem)} – ${UnitConverter.fmtDepth(pill.pillBottomMdFt, unitSystem)}")
        legendRow(Color.parseColor("#DC2626"), "Target Back-Off Joint: ${UnitConverter.fmtDepth(backOff.targetMdFt, unitSystem)}")
        ly += 18f
        c.drawText("Composite Drill String (Surface → Bit):", rx, ly, smallBold)
        ly += 34f
        for (ms in mappedString) {
            val col = when (ms.section.category) {
                PipeCategory.DRILL_PIPE -> Color.parseColor("#2563EB")
                PipeCategory.HWDP -> Color.parseColor("#7C3AED")
                PipeCategory.DRILLING_JAR -> Color.parseColor("#EA580C")
                else -> Color.parseColor("#334155")
            }
            legendRow(col, "${ms.section.name}: ${UnitConverter.fmtDepth(ms.topMdFt, unitSystem)} – ${UnitConverter.fmtDepth(ms.bottomMdFt, unitSystem)}")
        }

        return bmp
    }

    fun renderStretchRegressionChart(
        input: FreePointInput,
        result: FreePointResult,
        unitSystem: UnitSystem,
        width: Int = 1500,
        height: Int = 920
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        val titlePaint = makeTextPaint(Color.parseColor("#0D253F"), 34f, bold = true)
        val subPaint = makeTextPaint(Color.parseColor("#0F766E"), 24f, bold = true)
        val axisText = makeTextPaint(Color.parseColor("#334155"), 21f)
        val gridPaint = makePaint(Color.parseColor("#E2E8F0"), 1.5f, Paint.Style.STROKE)
        val axisPaint = makePaint(Color.parseColor("#1E293B"), 3f, Paint.Style.STROKE)

        c.drawText("Multi-Point Stretch Regression (ΔL vs. Hookload)", 45f, 52f, titlePaint)
        c.drawText(
            "Slope = ${UnitConverter.fmt(UnitConverter.stretchSlopeFromUs(result.slopeInPerKlb, unitSystem), 4)} ${UnitConverter.slopeUnit(unitSystem)}   |   R² = ${UnitConverter.fmt(result.rSquared, 4)}",
            45f, 92f, subPaint
        )

        val left = 150f
        val right = width - 90f
        val top = 135f
        val bottom = height - 115f

        val pts = input.readings.sortedBy { it.hookloadKlb }
        val minF = (pts.minOfOrNull { it.hookloadKlb } ?: 100.0) - 20.0
        val maxF = (pts.maxOfOrNull { it.hookloadKlb } ?: 400.0) + 20.0
        val minL = 0.0
        val maxL = ((pts.maxOfOrNull { it.stretchIn } ?: 50.0) * 1.15).coerceAtLeast(10.0)

        fun xForF(f: Double) = left + (((f - minF) / (maxF - minF).coerceAtLeast(1.0)) * (right - left)).toFloat()
        fun yForL(l: Double) = bottom - (((l - minL) / (maxL - minL).coerceAtLeast(1.0)) * (bottom - top)).toFloat()

        for (i in 0..5) {
            val l = minL + (maxL - minL) * i / 5.0
            val y = yForL(l)
            c.drawLine(left, y, right, y, gridPaint)
            c.drawText(UnitConverter.fmt(UnitConverter.smallLenFromUs(l, unitSystem), 1), left - 16f, y + 7f, makeTextPaint(Color.parseColor("#334155"), 20f, align = Paint.Align.RIGHT))

            val f = minF + (maxF - minF) * i / 5.0
            val x = xForF(f)
            c.drawLine(x, top, x, bottom, gridPaint)
            c.drawText(UnitConverter.fmt(UnitConverter.forceFromUs(f, unitSystem), 0), x, bottom + 36f, makeTextPaint(Color.parseColor("#334155"), 20f, align = Paint.Align.CENTER))
        }

        c.drawLine(left, top, left, bottom, axisPaint)
        c.drawLine(left, bottom, right, bottom, axisPaint)
        c.drawText("Surface Hookload (${UnitConverter.forceUnit(unitSystem)})", (left + right) / 2f, height - 30f, makeTextPaint(Color.parseColor("#0F172A"), 24f, bold = true, align = Paint.Align.CENTER))
        c.save()
        c.rotate(-90f, 45f, (top + bottom) / 2f)
        c.drawText("Pipe Stretch ΔL (${UnitConverter.smallLenUnit(unitSystem)})", 45f, (top + bottom) / 2f, makeTextPaint(Color.parseColor("#0F172A"), 24f, bold = true, align = Paint.Align.CENTER))
        c.restore()

        if (pts.size >= 2) {
            val f1 = pts.first().hookloadKlb
            val f2 = pts.last().hookloadKlb
            val l1 = result.slopeInPerKlb * f1 + result.interceptIn
            val l2 = result.slopeInPerKlb * f2 + result.interceptIn
            c.drawLine(xForF(f1), yForL(l1), xForF(f2), yForL(l2), makePaint(Color.parseColor("#0F766E"), 5f, Paint.Style.STROKE))
        }

        val dotPaint = makePaint(Color.parseColor("#1D4ED8"))
        val dotStroke = makePaint(Color.WHITE, 3f, Paint.Style.STROKE)
        for (p in pts) {
            val cx = xForF(p.hookloadKlb)
            val cy = yForL(p.stretchIn)
            c.drawCircle(cx, cy, 12f, dotPaint)
            c.drawCircle(cx, cy, 12f, dotStroke)
            c.drawText(
                "(${UnitConverter.fmt(UnitConverter.forceFromUs(p.hookloadKlb, unitSystem), 0)}, ${UnitConverter.fmt(UnitConverter.smallLenFromUs(p.stretchIn, unitSystem), 1)})",
                cx + 16f, cy - 12f, axisText
            )
        }
        return bmp
    }

    fun renderTensionTorqueEnvelope(
        input: FreePointInput,
        safety: SafetyLimitResult,
        unitSystem: UnitSystem,
        width: Int = 1500,
        height: Int = 920
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        c.drawText("API RP 7G Combined Tension–Torque Yield Envelope", 45f, 52f, makeTextPaint(Color.parseColor("#0D253F"), 34f, bold = true))
        c.drawText(
            "Operating Point: Tension = ${UnitConverter.fmtForce(safety.actualTopTensionKlb, unitSystem)}  |  Torque = ${UnitConverter.fmtTorque(input.appliedSurfaceTorqueFtLbs, unitSystem)}  (${safety.status.name})",
            45f, 92f, makeTextPaint(Color.parseColor("#B45309"), 23f, bold = true)
        )

        val left = 160f
        val right = width - 90f
        val top = 135f
        val bottom = height - 115f

        val maxQ = (safety.curve100.maxOfOrNull { it.torqueFtLbs } ?: 50_000.0).coerceAtLeast(input.appliedSurfaceTorqueFtLbs * 1.1).coerceAtLeast(10_000.0)
        val maxT = (safety.curve100.maxOfOrNull { it.tensionKlb } ?: 600.0).coerceAtLeast(safety.actualTopTensionKlb * 1.1).coerceAtLeast(100.0)

        fun xForQ(q: Double) = left + ((q / maxQ) * (right - left)).toFloat()
        fun yForT(t: Double) = bottom - ((t / maxT) * (bottom - top)).toFloat()

        val gridPaint = makePaint(Color.parseColor("#E2E8F0"), 1.5f, Paint.Style.STROKE)
        val axisPaint = makePaint(Color.parseColor("#1E293B"), 3f, Paint.Style.STROKE)

        for (i in 0..5) {
            val t = maxT * i / 5.0
            val y = yForT(t)
            c.drawLine(left, y, right, y, gridPaint)
            c.drawText(UnitConverter.fmt(UnitConverter.forceFromUs(t, unitSystem), 0), left - 16f, y + 7f, makeTextPaint(Color.parseColor("#334155"), 20f, align = Paint.Align.RIGHT))

            val q = maxQ * i / 5.0
            val x = xForQ(q)
            c.drawLine(x, top, x, bottom, gridPaint)
            c.drawText(UnitConverter.fmt(UnitConverter.torqueFromUs(q, unitSystem), 0), x, bottom + 36f, makeTextPaint(Color.parseColor("#334155"), 20f, align = Paint.Align.CENTER))
        }
        c.drawLine(left, top, left, bottom, axisPaint)
        c.drawLine(left, bottom, right, bottom, axisPaint)

        fun drawCurve(pts: List<com.stuckpipe.pro.domain.model.EnvelopePoint>, color: Int, label: String, dashed: Boolean) {
            if (pts.isEmpty()) return
            val path = Path()
            pts.forEachIndexed { idx, p ->
                val x = xForQ(p.torqueFtLbs)
                val y = yForT(p.tensionKlb)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val paint = makePaint(color, 4.5f, Paint.Style.STROKE).apply {
                if (dashed) pathEffect = DashPathEffect(floatArrayOf(14f, 8f), 0f)
            }
            c.drawPath(path, paint)
            val mid = pts[pts.size / 3]
            c.drawText(label, xForQ(mid.torqueFtLbs) + 10f, yForT(mid.tensionKlb) - 10f, makeTextPaint(color, 20f, bold = true))
        }

        drawCurve(safety.curve100, Color.parseColor("#DC2626"), "100% Prem Yield", false)
        drawCurve(safety.curve90, Color.parseColor("#EA580C"), "90% Max MOP", true)
        drawCurve(safety.curve85, Color.parseColor("#D97706"), "85% Warn MOP", true)
        drawCurve(safety.curve80, Color.parseColor("#16A34A"), "80% Safe", false)

        // Operating point
        val ox = xForQ(input.appliedSurfaceTorqueFtLbs)
        val oy = yForT(safety.actualTopTensionKlb)
        c.drawCircle(ox, oy, 15f, makePaint(Color.parseColor("#1D4ED8")))
        c.drawCircle(ox, oy, 15f, makePaint(Color.WHITE, 4f, Paint.Style.STROKE))
        c.drawText("Operating Point", ox + 20f, oy + 6f, makeTextPaint(Color.parseColor("#1D4ED8"), 22f, bold = true))

        c.drawText("Applied Surface Torque (${UnitConverter.torqueUnit(unitSystem)})", (left + right) / 2f, height - 30f, makeTextPaint(Color.parseColor("#0F172A"), 24f, bold = true, align = Paint.Align.CENTER))
        c.save()
        c.rotate(-90f, 45f, (top + bottom) / 2f)
        c.drawText("Top-Joint Axial Tension (${UnitConverter.forceUnit(unitSystem)})", 45f, (top + bottom) / 2f, makeTextPaint(Color.parseColor("#0F172A"), 24f, bold = true, align = Paint.Align.CENTER))
        c.restore()

        return bmp
    }

    fun renderHydrostaticProfileChart(
        pill: PillResult,
        unitSystem: UnitSystem,
        width: Int = 1500,
        height: Int = 920
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)

        c.drawText("Hydrostatic Pressure vs. TVD (Before & After Spotting Pill)", 45f, 52f, makeTextPaint(Color.parseColor("#0D253F"), 34f, bold = true))
        c.drawText(
            "ΔPh = ${UnitConverter.fmtPressure(pill.deltaHydrostaticPsi, unitSystem)}  |  Post-Pill Overbalance = ${UnitConverter.fmtPressure(pill.overbalanceAfterPillPsi, unitSystem)} (${pill.wellControlRisk.name})",
            45f, 92f, makeTextPaint(Color.parseColor("#0F766E"), 23f, bold = true)
        )

        val left = 160f
        val right = width - 90f
        val top = 135f
        val bottom = height - 115f

        val pts = pill.pressureProfile
        val maxTvd = (pts.maxOfOrNull { it.tvdFt } ?: 10_000.0).coerceAtLeast(1000.0)
        val maxP = (pts.maxOfOrNull { maxOf(it.originalHydrostaticPsi, it.pillHydrostaticPsi, it.porePressurePsi) } ?: 6000.0) * 1.1

        fun xForP(p: Double) = left + ((p / maxP) * (right - left)).toFloat()
        fun yForZ(z: Double) = top + ((z / maxTvd) * (bottom - top)).toFloat()

        val gridPaint = makePaint(Color.parseColor("#E2E8F0"), 1.5f, Paint.Style.STROKE)
        val axisPaint = makePaint(Color.parseColor("#1E293B"), 3f, Paint.Style.STROKE)

        for (i in 0..5) {
            val z = maxTvd * i / 5.0
            val y = yForZ(z)
            c.drawLine(left, y, right, y, gridPaint)
            c.drawText(UnitConverter.fmtDepth(z, unitSystem, 0), left - 16f, y + 7f, makeTextPaint(Color.parseColor("#334155"), 20f, align = Paint.Align.RIGHT))

            val p = maxP * i / 5.0
            val x = xForP(p)
            c.drawLine(x, top, x, bottom, gridPaint)
            c.drawText(UnitConverter.fmt(UnitConverter.pressureFromUs(p, unitSystem), 0), x, bottom + 36f, makeTextPaint(Color.parseColor("#334155"), 20f, align = Paint.Align.CENTER))
        }
        c.drawLine(left, top, left, bottom, axisPaint)
        c.drawLine(left, bottom, right, bottom, axisPaint)

        fun drawLine(selector: (com.stuckpipe.pro.domain.model.PressureProfilePoint) -> Double, color: Int, dashed: Boolean) {
            if (pts.isEmpty()) return
            val path = Path()
            pts.forEachIndexed { idx, pt ->
                val x = xForP(selector(pt))
                val y = yForZ(pt.tvdFt)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            val p = makePaint(color, 4.5f, Paint.Style.STROKE).apply {
                if (dashed) pathEffect = DashPathEffect(floatArrayOf(14f, 8f), 0f)
            }
            c.drawPath(path, p)
        }

        drawLine({ it.originalHydrostaticPsi }, Color.parseColor("#1D4ED8"), false)
        drawLine({ it.pillHydrostaticPsi }, Color.parseColor("#0D9488"), false)
        drawLine({ it.porePressurePsi }, Color.parseColor("#DC2626"), true)

        // Legend box top-right
        val lx = right - 370f
        val ly = top + 30f
        c.drawRect(lx, ly, right - 20f, ly + 135f, makePaint(Color.argb(235, 248, 250, 252)))
        c.drawRect(lx, ly, right - 20f, ly + 135f, makePaint(Color.parseColor("#CBD5E1"), 2f, Paint.Style.STROKE))
        c.drawText("— Original Mud Hydrostatic", lx + 16f, ly + 36f, makeTextPaint(Color.parseColor("#1D4ED8"), 21f, bold = true))
        c.drawText("— After Spotting Pill", lx + 16f, ly + 74f, makeTextPaint(Color.parseColor("#0D9488"), 21f, bold = true))
        c.drawText("--- Formation Pore Pressure", lx + 16f, ly + 112f, makeTextPaint(Color.parseColor("#DC2626"), 21f, bold = true))

        c.drawText("Hydrostatic / Pore Pressure (${UnitConverter.pressureUnit(unitSystem)})", (left + right) / 2f, height - 30f, makeTextPaint(Color.parseColor("#0F172A"), 24f, bold = true, align = Paint.Align.CENTER))
        c.save()
        c.rotate(-90f, 45f, (top + bottom) / 2f)
        c.drawText("True Vertical Depth TVD (${UnitConverter.depthUnit(unitSystem)})", 45f, (top + bottom) / 2f, makeTextPaint(Color.parseColor("#0F172A"), 24f, bold = true, align = Paint.Align.CENTER))
        c.restore()

        return bmp
    }
}

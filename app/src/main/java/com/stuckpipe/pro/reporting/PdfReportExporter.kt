package com.stuckpipe.pro.reporting

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.core.i18n.ReportLanguageMode
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.domain.model.BackOffResult
import com.stuckpipe.pro.domain.model.DiagnosticResult
import com.stuckpipe.pro.domain.model.FreePointResult
import com.stuckpipe.pro.domain.model.JarResult
import com.stuckpipe.pro.domain.model.LiveSubstitutionSheet
import com.stuckpipe.pro.domain.model.MappedStringSection
import com.stuckpipe.pro.domain.model.PillResult
import com.stuckpipe.pro.domain.model.SafetyLimitResult
import com.stuckpipe.pro.domain.model.WellCaseState
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates high-resolution vector PDF engineering reports using Android PdfDocument
 * with native Arabic RTL + English LTR shaping (HarfBuzz StaticLayout) and 300 DPI embedded charts.
 */
object PdfReportExporter {

    // A4 at 150 DPI layout coordinate grid (1240 x 1754) -> crisp vector text + 300 DPI downsampled charts
    private const val PAGE_W = 1240
    private const val PAGE_H = 1754
    private const val MARGIN = 68f
    private const val CONTENT_W = PAGE_W - 2 * MARGIN

    fun export(
        context: Context,
        wellCase: WellCaseState,
        mappedString: List<MappedStringSection>,
        freePoint: FreePointResult,
        safety: SafetyLimitResult,
        pill: PillResult,
        jar: JarResult,
        backOff: BackOffResult,
        diagnostics: DiagnosticResult,
        unitSystem: UnitSystem
    ): File {
        val doc = PdfDocument()
        val lang = wellCase.metadata.languageMode
        val isRtlPrimary = lang == ReportLanguageMode.ARABIC
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        var pageNum = 0
        var page: PdfDocument.Page? = null
        var canvas: Canvas? = null
        var cursorY = MARGIN

        fun startPage() {
            page?.let { doc.finishPage(it) }
            pageNum++
            val info = PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create()
            val newPage = doc.startPage(info)
            page = newPage
            val c = newPage.canvas
            canvas = c
            c.drawColor(Color.WHITE)
            // Subtle page footer
            val fp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#64748B")
                textSize = 18f
            }
            c.drawText("StuckPipe Pro Engineering Report — ${wellCase.metadata.wellName}  |  $timestamp", MARGIN, PAGE_H - 32f, fp)
            c.drawText("Page $pageNum", PAGE_W - MARGIN - 75f, PAGE_H - 32f, fp)
            cursorY = MARGIN
        }

        fun ensureSpace(neededHeight: Float) {
            if (cursorY + neededHeight > PAGE_H - 80f) {
                startPage()
            }
        }

        fun drawWrappedText(
            text: String,
            size: Float = 22f,
            color: Int = Color.parseColor("#0F172A"),
            bold: Boolean = false,
            rtl: Boolean = isRtlPrimary,
            extraBottom: Float = 10f
        ) {
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = color
                this.textSize = size
                this.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            }
            val align = if (rtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, CONTENT_W.toInt())
                .setAlignment(align)
                .setLineSpacing(6f, 1.0f)
                .build()
            ensureSpace(layout.height + extraBottom)
            val c = canvas!!
            c.save()
            c.translate(MARGIN, cursorY)
            layout.draw(c)
            c.restore()
            cursorY += layout.height + extraBottom
        }

        fun drawSectionHeader(title: BiText) {
            ensureSpace(70f)
            val c = canvas!!
            c.drawRoundRect(
                RectF(MARGIN, cursorY, PAGE_W - MARGIN, cursorY + 48f),
                8f, 8f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0D3B66") }
            )
            val txt = title.forReport(lang)
            val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 24f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val layout = StaticLayout.Builder.obtain(txt, 0, txt.length, tp, (CONTENT_W - 28f).toInt())
                .setAlignment(if (isRtlPrimary) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL)
                .build()
            c.save()
            c.translate(MARGIN + 14f, cursorY + 10f)
            layout.draw(c)
            c.restore()
            cursorY += 62f
        }

        fun drawKeyValueTable(rows: List<Pair<String, String>>) {
            val border = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#CBD5E1")
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
            }
            val altFill = Paint().apply { color = Color.parseColor("#F8FAFC") }
            val keyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1E293B")
                textSize = 19f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val valPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
                textSize = 19f
            }
            val col1W = (CONTENT_W * 0.42f).toInt()
            val col2W = (CONTENT_W * 0.58f).toInt()
            val pad = 10f

            rows.forEachIndexed { idx, (k, v) ->
                val kLayout = StaticLayout.Builder.obtain(k, 0, k.length, keyPaint, (col1W - 2 * pad).toInt().coerceAtLeast(60))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(3f, 1.0f)
                    .build()
                val vLayout = StaticLayout.Builder.obtain(v, 0, v.length, valPaint, (col2W - 2 * pad).toInt().coerceAtLeast(60))
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(3f, 1.0f)
                    .build()
                val rowH = maxOf(kLayout.height, vLayout.height).toFloat() + 18f

                ensureSpace(rowH + 4f)
                val c = canvas!!
                if (idx % 2 == 0) {
                    c.drawRect(MARGIN, cursorY, PAGE_W - MARGIN, cursorY + rowH, altFill)
                }
                c.drawRect(MARGIN, cursorY, PAGE_W - MARGIN, cursorY + rowH, border)
                c.drawLine(MARGIN + col1W, cursorY, MARGIN + col1W, cursorY + rowH, border)

                c.save()
                c.translate(MARGIN + pad, cursorY + 9f)
                kLayout.draw(c)
                c.restore()

                c.save()
                c.translate(MARGIN + col1W + pad, cursorY + 9f)
                vLayout.draw(c)
                c.restore()

                cursorY += rowH
            }
            cursorY += 16f
        }

        fun drawEquationSheet(sheet: LiveSubstitutionSheet) {
            drawWrappedText(sheet.title.forReport(lang), size = 22f, color = Color.parseColor("#0F766E"), bold = true)
            for (step in sheet.steps) {
                drawWrappedText(step.stepTitle.forReport(lang), size = 20f, bold = true, extraBottom = 4f)
                drawWrappedText("Formula: ${step.symbolicFormula}", size = 19f, color = Color.parseColor("#1D4ED8"), rtl = false, extraBottom = 3f)
                drawWrappedText("Live Substitution: ${step.liveSubstitution}", size = 19f, color = Color.parseColor("#334155"), rtl = false, extraBottom = 3f)
                drawWrappedText("Step: ${step.intermediateCalculation}", size = 19f, color = Color.parseColor("#475569"), rtl = false, extraBottom = 3f)
                drawWrappedText("Units: ${step.unitCancellation}", size = 18f, color = Color.parseColor("#7E22CE"), rtl = false, extraBottom = 3f)
                drawWrappedText("Result: ${step.resultLine}", size = 20f, color = Color.parseColor("#15803D"), bold = true, rtl = false, extraBottom = 12f)
            }
            sheet.fieldShortcut?.let { sc ->
                drawWrappedText("${sc.title.forReport(lang)}: ${sc.shortcutFormula}  →  ${sc.liveShortcutSubstitution}", size = 19f, color = Color.parseColor("#B45309"), extraBottom = 12f)
            }
        }

        fun drawBitmapChart(bitmap: Bitmap, caption: BiText) {
            val targetW = CONTENT_W
            val targetH = targetW * (bitmap.height.toFloat() / bitmap.width.toFloat())
            ensureSpace(targetH + 60f)
            drawWrappedText(caption.forReport(lang), size = 21f, bold = true, extraBottom = 8f)
            val dst = RectF(MARGIN, cursorY, MARGIN + targetW, cursorY + targetH)
            val c = canvas!!
            c.drawBitmap(bitmap, Rect(0, 0, bitmap.width, bitmap.height), dst, Paint(Paint.FILTER_BITMAP_FLAG))
            c.drawRect(dst, Paint().apply {
                color = Color.parseColor("#94A3B8")
                style = Paint.Style.STROKE
                strokeWidth = 2f
            })
            cursorY += targetH + 24f
        }

        // === PAGE 1: COVER HEADER + EXECUTIVE SUMMARY ===
        startPage()
        val c0 = canvas!!
        c0.drawRoundRect(
            RectF(MARGIN, cursorY, PAGE_W - MARGIN, cursorY + 170f),
            12f, 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#0D253F") }
        )
        c0.drawText(wellCase.metadata.companyName, MARGIN + 26f, cursorY + 46f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F59E0B")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        c0.drawText(wellCase.metadata.reportTitle, MARGIN + 26f, cursorY + 90f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        })
        c0.drawText(
            "Well: ${wellCase.metadata.wellName}  |  Rig: ${wellCase.metadata.rigName}  |  Field: ${wellCase.metadata.fieldName}  |  $timestamp",
            MARGIN + 26f, cursorY + 136f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CBD5E1"); textSize = 20f }
        )
        cursorY += 196f

        val stringWeight = com.stuckpipe.pro.domain.engine.MinimumCurvatureEngine.computeStringWeightSummary(
            mappedString,
            com.stuckpipe.pro.domain.engine.MinimumCurvatureEngine.computeTrajectory(wellCase.surveys, wellCase.wellbore.bitDepthMdFt),
            wellCase.wellbore,
            wellCase.observedRotatingHookloadKlb,
            unitSystem
        )
        // Section 2: Executive Summary & Safety Guardrails
        drawSectionHeader(BiText("1. الملخص التنفيذي وتحذيرات السلامة الحرجة", "1. Executive Summary & Critical Safety Warnings"))
        drawKeyValueTable(
            listOf(
                "Full String Weight (Air / Buoyed Axial)" to "${UnitConverter.fmtForce(stringWeight.totalAirWeightKlb, unitSystem)} / ${UnitConverter.fmtForce(stringWeight.totalBuoyedAxialKlb, unitSystem)}  |  Expected Static HL: ${UnitConverter.fmtForce(stringWeight.expectedStaticHookloadKlb, unitSystem)}",
                "Weight Indicator Check" to (stringWeight.indicatorErrorKlb?.let {
                    "Actual: ${UnitConverter.fmtForce(stringWeight.observedRotatingHookloadKlb ?: 0.0, unitSystem)} | Offset: ${UnitConverter.fmtForce(it, unitSystem)} (${UnitConverter.fmt(stringWeight.indicatorErrorPercent ?: 0.0, 1)}% — ${stringWeight.indicatorStatus.name})"
                } ?: "Expected PU / SO: ${UnitConverter.fmtForce(stringWeight.expectedPickupHookloadKlb, unitSystem)} / ${UnitConverter.fmtForce(stringWeight.expectedSlackOffHookloadKlb, unitSystem)}"),
                "Free Point Band (80%–100%)" to "${UnitConverter.fmtDepth(freePoint.freePointPremiumFt, unitSystem)} – ${UnitConverter.fmtDepth(freePoint.freePointNewFt, unitSystem)} (R²=${UnitConverter.fmt(freePoint.rSquared, 3)})",
                "MOP Status (API RP 7G)" to "${safety.status.name} — Top Tension ${UnitConverter.fmtForce(safety.actualTopTensionKlb, unitSystem)} (${UnitConverter.fmt(safety.percentOfYield, 1)}% Yield)",
                "Max Safe Hookload (85% / 90%)" to "${UnitConverter.fmtForce(safety.maxSafeHookload85Klb, unitSystem)} / ${UnitConverter.fmtForce(safety.maxSafeHookload90Klb, unitSystem)}",
                "Pure vs. Combined Torque (90%)" to "Pure: ${UnitConverter.fmtTorque(safety.governingPureTorqueFtLbs, unitSystem)}  |  Remaining @Tension: ${UnitConverter.fmtTorque(safety.maxAllowableTorqueAtTension90FtLbs, unitSystem)}",
                "Wireline FPIT / Jar Blows" to "FPIT: ${wellCase.wirelineFpitMdFt?.let { UnitConverter.fmtDepth(it, unitSystem) } ?: "N/A"}  |  Jar Blows: UP ${wellCase.jarBlowsUp} / DOWN ${wellCase.jarBlowsDown}",
                "Spotting Pill & Displacement" to "Pill: ${UnitConverter.fmtVolume(pill.totalPillVolumeBbl, unitSystem)} (${pill.pillPumpStrokes} stk)  |  Disp: ${UnitConverter.fmtVolume(pill.displacementVolumeBbl, unitSystem)} (${pill.displacementStrokes} stk)",
                "Well Control After Pill" to "${pill.wellControlRisk.name} — ΔPh = ${UnitConverter.fmtPressure(pill.deltaHydrostaticPsi, unitSystem)}, Overbalance = ${UnitConverter.fmtPressure(pill.overbalanceAfterPillPsi, unitSystem)}",
                "Back-Off Target & Neutral HL" to "@ ${UnitConverter.fmtDepth(backOff.targetMdFt, unitSystem)} → Neutral HL ${UnitConverter.fmtForce(backOff.neutralPointHookloadKlb, unitSystem)} | ${UnitConverter.fmt(backOff.twistTurns, 2)} LHT turns"
            )
        )
        for (w in safety.warnings) {
            drawWrappedText("⚠ ${w.forReport(lang)}", size = 20f, color = Color.parseColor("#DC2626"), bold = true)
        }
        pill.mudCompatibilityWarning?.let { w ->
            drawWrappedText("⚠ ${w.forReport(lang)}", size = 20f, color = Color.parseColor("#DC2626"), bold = true)
        }

        // Section 3: Wellbore & Drill String Table
        drawSectionHeader(BiText("2. بيانات البئر وعمود الحفر المركب", "2. Wellbore Geometry & Composite Drill String"))
        drawKeyValueTable(
            listOf(
                "Bit Depth (MD) / Casing Shoe / KOP" to "${UnitConverter.fmtDepth(wellCase.wellbore.bitDepthMdFt, unitSystem)} / ${UnitConverter.fmtDepth(wellCase.wellbore.casingShoeMdFt, unitSystem)} / ${UnitConverter.fmtDepth(wellCase.wellbore.kopOrWindowMdFt, unitSystem)}",
                "Open Hole / Casing ID" to "${wellCase.wellbore.openHoleSizeIn}\" OH  |  ${wellCase.wellbore.casingOdIn}\" Csg (ID ${wellCase.wellbore.casingIdIn}\")",
                "Mud System / Weight / BF" to "${wellCase.wellbore.mudType.name}  |  ${UnitConverter.fmtMud(wellCase.wellbore.mudWeightPpg, unitSystem)}  |  BF = ${UnitConverter.fmt(wellCase.wellbore.buoyancyFactor, 4)}",
                "Traveling Block / Pore Pressure" to "${UnitConverter.fmtForce(wellCase.wellbore.travelingBlockWeightKlb, unitSystem)}  |  ${UnitConverter.fmtMud(wellCase.wellbore.porePressurePpg, unitSystem)}"
            ) + mappedString.map { ms ->
                "${ms.section.name} (${ms.section.grade})" to
                    "${UnitConverter.fmtDepth(ms.topMdFt, unitSystem)}–${UnitConverter.fmtDepth(ms.bottomMdFt, unitSystem)} | OD ${ms.section.odIn}\" ID ${ms.section.idIn}\" | ${ms.section.nominalWeightPpf} ppf"
            }
        )

        // Section 4: Step-by-Step Mathematical Formulas & Live Substitutions
        drawSectionHeader(BiText("3. المعادلات الهندسية والتعويض الحي خطوة بخطوة", "3. Step-by-Step Mathematical Formulas & Live Substitutions"))
        drawEquationSheet(freePoint.equationSheet)
        drawEquationSheet(safety.equationSheet)
        drawEquationSheet(pill.equationSheet)
        if (jar.jarFound) drawEquationSheet(jar.equationSheet)
        drawEquationSheet(backOff.equationSheet)

        // Section 5: High-Resolution 300 DPI Diagrams
        drawSectionHeader(BiText("4. الرسوم والمخططات الهندسية (300 DPI)", "4. High-Resolution Engineering Diagrams (300 DPI)"))
        val bmpWell = DiagramBitmapRenderer.renderWellboreSchematic(wellCase.wellbore, mappedString, freePoint, pill, backOff, unitSystem)
        val bmpStretch = DiagramBitmapRenderer.renderStretchRegressionChart(wellCase.freePointInput, freePoint, unitSystem)
        val bmpEnv = DiagramBitmapRenderer.renderTensionTorqueEnvelope(wellCase.freePointInput, safety, unitSystem)
        val bmpHydro = DiagramBitmapRenderer.renderHydrostaticProfileChart(pill, unitSystem)

        drawBitmapChart(bmpWell, BiText("مخطط البئر وعمود الحفر ومناطق الاستعصاء", "Figure 1: Wellbore & Composite Drill String Schematic"))
        drawBitmapChart(bmpStretch, BiText("منحنى الانحدار الخطي لاختبار الاستطالة", "Figure 2: Multi-Point Stretch Regression Chart"))
        drawBitmapChart(bmpEnv, BiText("مظروف الشد والعزم المركب API RP 7G", "Figure 3: API RP 7G Combined Tension–Torque Envelope"))
        drawBitmapChart(bmpHydro, BiText("ملف الضغط الهيدروستاتيكي قبل وبعد السائل المحرر", "Figure 4: Hydrostatic Pressure vs. TVD Profile"))

        bmpWell.recycle()
        bmpStretch.recycle()
        bmpEnv.recycle()
        bmpHydro.recycle()

        // Section 6: Root-Cause Diagnosis & Action Plan
        drawSectionHeader(BiText("5. تشخيص سبب الاستعصاء وخطة العمل التشغيلية", "5. Ranked Root-Cause Diagnosis & Action Plan"))
        drawWrappedText(diagnostics.summary.forReport(lang), size = 21f, bold = true)
        for (m in diagnostics.rankedMechanisms) {
            drawWrappedText("${m.title.forReport(lang)} — ${m.probabilityPercent}%", size = 21f, color = Color.parseColor("#0D3B66"), bold = true, extraBottom = 4f)
            drawWrappedText(m.rationale.forReport(lang), size = 19f, extraBottom = 6f)
            if (m == diagnostics.rankedMechanisms.first()) {
                for (act in m.immediateActions) {
                    drawWrappedText("• ${act.forReport(lang)}", size = 19f, extraBottom = 4f)
                }
                for (dnt in m.doNotDo) {
                    drawWrappedText("✖ ${dnt.forReport(lang)}", size = 19f, color = Color.parseColor("#DC2626"), bold = true, extraBottom = 6f)
                }
            }
        }

        // Section 6B: Incident Timeline & Shift Log (if recorded)
        if (wellCase.incidentLog.isNotEmpty()) {
            val evFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            drawSectionHeader(BiText("6. سجل أحداث الاستعصاء والضربات الزمني", "6. Stuck Pipe Incident Timeline & Shift Log"))
            drawKeyValueTable(
                wellCase.incidentLog.map { ev ->
                    "${evFmt.format(Date(ev.timestampMillis))} (${ev.type.labelEn})" to ev.note
                }
            )
        }

        // Section 7: Rig-Site Sign-Off Block
        drawSectionHeader(BiText("7. التوقيعات والاعتماد الميداني على الحفارة", "7. Formal Rig-Site Sign-Off Block"))
        drawKeyValueTable(
            listOf(
                "Driller / الحفار" to "${wellCase.metadata.drillerName.ifBlank { "________________________" }}   Signature: ______________",
                "Toolpusher / رئيس الحفارة" to "${wellCase.metadata.toolpusherName.ifBlank { "________________________" }}   Signature: ______________",
                "Drilling Engineer / مهندس الحفر" to "${wellCase.metadata.drillingEngineerName.ifBlank { "________________________" }}   Signature: ______________",
                "Company Man / ممثل الشركة" to "${wellCase.metadata.companyManName.ifBlank { "________________________" }}   Signature: ______________"
            )
        )

        page?.let { doc.finishPage(it) }

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = wellCase.metadata.wellName.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(dir, "StuckPipePro_${safeName}_${System.currentTimeMillis()}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }
}

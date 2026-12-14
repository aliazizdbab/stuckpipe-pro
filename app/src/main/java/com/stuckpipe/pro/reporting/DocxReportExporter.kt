package com.stuckpipe.pro.reporting

import android.content.Context
import android.graphics.Bitmap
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pure-Kotlin lightweight OOXML (.docx) generator compliant with Microsoft Word,
 * LibreOffice, and Google Docs. Supports Arabic RTL (<w:bidi/>), styled engineering tables,
 * live substituted mathematical equations, and embedded 300 DPI PNG diagrams with zero AWT bloat.
 */
object DocxReportExporter {

    private fun xmlEsc(s: String): String = s
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun bitmapToPng(bmp: Bitmap): ByteArray {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        return out.toByteArray()
    }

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
        val lang = wellCase.metadata.languageMode
        val rtl = lang == ReportLanguageMode.ARABIC
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

        val bmp1 = DiagramBitmapRenderer.renderWellboreSchematic(wellCase.wellbore, mappedString, freePoint, pill, backOff, unitSystem)
        val bmp2 = DiagramBitmapRenderer.renderStretchRegressionChart(wellCase.freePointInput, freePoint, unitSystem)
        val bmp3 = DiagramBitmapRenderer.renderTensionTorqueEnvelope(wellCase.freePointInput, safety, unitSystem)
        val bmp4 = DiagramBitmapRenderer.renderHydrostaticProfileChart(pill, unitSystem)

        val pngs = listOf(
            "chart1.png" to bitmapToPng(bmp1),
            "chart2.png" to bitmapToPng(bmp2),
            "chart3.png" to bitmapToPng(bmp3),
            "chart4.png" to bitmapToPng(bmp4)
        )
        bmp1.recycle(); bmp2.recycle(); bmp3.recycle(); bmp4.recycle()

        val body = StringBuilder()

        fun para(text: String, bold: Boolean = false, sizeHalfPts: Int = 22, colorHex: String = "0F172A", isRtl: Boolean = rtl, shadeHex: String? = null) {
            body.append("<w:p><w:pPr>")
            if (isRtl) body.append("<w:bidi/><w:jc w:val=\"right\"/>")
            if (shadeHex != null) body.append("<w:shd w:val=\"clear\" w:color=\"auto\" w:fill=\"$shadeHex\"/>")
            body.append("<w:spacing w:after=\"100\"/>")
            body.append("</w:pPr><w:r><w:rPr>")
            if (bold) body.append("<w:b/><w:bCs/>")
            if (isRtl) body.append("<w:rtl/>")
            body.append("<w:color w:val=\"$colorHex\"/>")
            body.append("<w:sz w:val=\"$sizeHalfPts\"/><w:szCs w:val=\"$sizeHalfPts\"/>")
            body.append("</w:rPr><w:t xml:space=\"preserve\">${xmlEsc(text)}</w:t></w:r></w:p>")
        }

        fun sectionHeader(title: BiText) {
            para(title.forReport(lang), bold = true, sizeHalfPts = 26, colorHex = "FFFFFF", shadeHex = "0D3B66")
        }

        fun table(rows: List<Pair<String, String>>) {
            body.append("<w:tbl><w:tblPr><w:tblW w:w=\"9600\" w:type=\"dxa\"/><w:tblBorders>")
            listOf("top", "left", "bottom", "right", "insideH", "insideV").forEach { b ->
                body.append("<w:$b w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"CBD5E1\"/>")
            }
            body.append("</w:tblBorders></w:tblPr>")
            rows.forEachIndexed { idx, (k, v) ->
                val fill = if (idx % 2 == 0) "F8FAFC" else "FFFFFF"
                body.append("<w:tr>")
                body.append("<w:tc><w:tcPr><w:tcW w:w=\"4000\" w:type=\"dxa\"/><w:shd w:val=\"clear\" w:fill=\"$fill\"/></w:tcPr>")
                body.append("<w:p><w:r><w:rPr><w:b/><w:sz w:val=\"20\"/></w:rPr><w:t xml:space=\"preserve\">${xmlEsc(k)}</w:t></w:r></w:p></w:tc>")
                body.append("<w:tc><w:tcPr><w:tcW w:w=\"5600\" w:type=\"dxa\"/><w:shd w:val=\"clear\" w:fill=\"$fill\"/></w:tcPr>")
                body.append("<w:p><w:r><w:rPr><w:sz w:val=\"20\"/></w:rPr><w:t xml:space=\"preserve\">${xmlEsc(v)}</w:t></w:r></w:p></w:tc>")
                body.append("</w:tr>")
            }
            body.append("</w:tbl>")
            para("", sizeHalfPts = 10)
        }

        fun equationSheet(sheet: LiveSubstitutionSheet) {
            para(sheet.title.forReport(lang), bold = true, sizeHalfPts = 23, colorHex = "0F766E")
            for (s in sheet.steps) {
                para(s.stepTitle.forReport(lang), bold = true, sizeHalfPts = 21)
                para("Formula: ${s.symbolicFormula}", bold = true, sizeHalfPts = 20, colorHex = "1D4ED8", isRtl = false, shadeHex = "EFF6FF")
                para("Substitution: ${s.liveSubstitution}", sizeHalfPts = 19, colorHex = "1E293B", isRtl = false)
                para("Step: ${s.intermediateCalculation}", sizeHalfPts = 19, colorHex = "475569", isRtl = false)
                para("Units: ${s.unitCancellation}", sizeHalfPts = 18, colorHex = "7E22CE", isRtl = false)
                para("Result: ${s.resultLine}", bold = true, sizeHalfPts = 20, colorHex = "15803D", isRtl = false)
            }
            sheet.fieldShortcut?.let { sc ->
                para("${sc.title.forReport(lang)}: ${sc.shortcutFormula}  →  ${sc.liveShortcutSubstitution}", sizeHalfPts = 19, colorHex = "B45309", shadeHex = "FFFBEB")
            }
        }

        fun embeddedImage(relId: String, docPrId: Int, caption: BiText, widthEmu: Long = 5760000L, heightEmu: Long = 3600000L) {
            para(caption.forReport(lang), bold = true, sizeHalfPts = 21)
            body.append(
                """
                <w:p><w:r><w:drawing>
                  <wp:inline xmlns:wp="http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing">
                    <wp:extent cx="$widthEmu" cy="$heightEmu"/>
                    <wp:docPr id="$docPrId" name="Diagram $docPrId"/>
                    <a:graphic xmlns:a="http://schemas.openxmlformats.org/drawingml/2006/main">
                      <a:graphicData uri="http://schemas.openxmlformats.org/drawingml/2006/picture">
                        <pic:pic xmlns:pic="http://schemas.openxmlformats.org/drawingml/2006/picture">
                          <pic:nvPicPr><pic:cNvPr id="$docPrId" name="chart$docPrId.png"/><pic:cNvPicPr/></pic:nvPicPr>
                          <pic:blipFill>
                            <a:blip r:embed="$relId" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"/>
                            <a:stretch><a:fillRect/></a:stretch>
                          </pic:blipFill>
                          <pic:spPr>
                            <a:xfrm><a:off x="0" y="0"/><a:ext cx="$widthEmu" cy="$heightEmu"/></a:xfrm>
                            <a:prstGeom prst="rect"><a:avLst/></a:prstGeom>
                          </pic:spPr>
                        </pic:pic>
                      </a:graphicData>
                    </a:graphic>
                  </wp:inline>
                </w:drawing></w:r></w:p>
                """.trimIndent()
            )
        }

        // Cover Header
        para(wellCase.metadata.companyName, bold = true, sizeHalfPts = 26, colorHex = "D97706", shadeHex = "0D253F")
        para(wellCase.metadata.reportTitle, bold = true, sizeHalfPts = 32, colorHex = "FFFFFF", shadeHex = "0D253F")
        para("Well: ${wellCase.metadata.wellName}  |  Rig: ${wellCase.metadata.rigName}  |  Field: ${wellCase.metadata.fieldName}  |  $timestamp", sizeHalfPts = 20, colorHex = "E2E8F0", shadeHex = "0D253F")

        val stringWeight = com.stuckpipe.pro.domain.engine.MinimumCurvatureEngine.computeStringWeightSummary(
            mappedString,
            com.stuckpipe.pro.domain.engine.MinimumCurvatureEngine.computeTrajectory(wellCase.surveys, wellCase.wellbore.bitDepthMdFt),
            wellCase.wellbore,
            wellCase.observedRotatingHookloadKlb,
            unitSystem
        )
        // 1. Executive Summary
        sectionHeader(BiText("1. الملخص التنفيذي وتحذيرات السلامة", "1. Executive Summary & Safety Guardrails"))
        table(
            listOf(
                "Full String Weight (Air / Buoyed Axial)" to "${UnitConverter.fmtForce(stringWeight.totalAirWeightKlb, unitSystem)} / ${UnitConverter.fmtForce(stringWeight.totalBuoyedAxialKlb, unitSystem)} | Expected Static HL: ${UnitConverter.fmtForce(stringWeight.expectedStaticHookloadKlb, unitSystem)}",
                "Weight Indicator Check" to (stringWeight.indicatorErrorKlb?.let {
                    "Actual: ${UnitConverter.fmtForce(stringWeight.observedRotatingHookloadKlb ?: 0.0, unitSystem)} | Offset: ${UnitConverter.fmtForce(it, unitSystem)} (${UnitConverter.fmt(stringWeight.indicatorErrorPercent ?: 0.0, 1)}% - ${stringWeight.indicatorStatus.name})"
                } ?: "Expected PU / SO: ${UnitConverter.fmtForce(stringWeight.expectedPickupHookloadKlb, unitSystem)} / ${UnitConverter.fmtForce(stringWeight.expectedSlackOffHookloadKlb, unitSystem)}"),
                "Free Point Band (80%–100%)" to "${UnitConverter.fmtDepth(freePoint.freePointPremiumFt, unitSystem)} – ${UnitConverter.fmtDepth(freePoint.freePointNewFt, unitSystem)} (R²=${UnitConverter.fmt(freePoint.rSquared, 3)})",
                "API RP 7G MOP Status" to "${safety.status.name} — Top Tension ${UnitConverter.fmtForce(safety.actualTopTensionKlb, unitSystem)} (${UnitConverter.fmt(safety.percentOfYield, 1)}% Yield)",
                "Max Safe Hookload (85% / 90%)" to "${UnitConverter.fmtForce(safety.maxSafeHookload85Klb, unitSystem)} / ${UnitConverter.fmtForce(safety.maxSafeHookload90Klb, unitSystem)}",
                "Pure vs. Combined Torque (90%)" to "Pure: ${UnitConverter.fmtTorque(safety.governingPureTorqueFtLbs, unitSystem)} | Remaining @Tension: ${UnitConverter.fmtTorque(safety.maxAllowableTorqueAtTension90FtLbs, unitSystem)}",
                "Wireline FPIT / Jar Blows" to "FPIT: ${wellCase.wirelineFpitMdFt?.let { UnitConverter.fmtDepth(it, unitSystem) } ?: "N/A"} | Jar Blows: UP ${wellCase.jarBlowsUp} / DOWN ${wellCase.jarBlowsDown}",
                "Spotting Pill & Displacement" to "Pill: ${UnitConverter.fmtVolume(pill.totalPillVolumeBbl, unitSystem)} (${pill.pillPumpStrokes} stk) | Disp: ${UnitConverter.fmtVolume(pill.displacementVolumeBbl, unitSystem)} (${pill.displacementStrokes} stk)",
                "Well Control After Pill" to "${pill.wellControlRisk.name} — ΔPh=${UnitConverter.fmtPressure(pill.deltaHydrostaticPsi, unitSystem)}, Overbalance=${UnitConverter.fmtPressure(pill.overbalanceAfterPillPsi, unitSystem)}",
                "Back-Off Target & Neutral HL" to "@ ${UnitConverter.fmtDepth(backOff.targetMdFt, unitSystem)} → ${UnitConverter.fmtForce(backOff.neutralPointHookloadKlb, unitSystem)} | ${UnitConverter.fmt(backOff.twistTurns, 2)} LHT turns"
            )
        )
        for (w in safety.warnings) para("WARNING: ${w.forReport(lang)}", bold = true, colorHex = "DC2626")
        pill.mudCompatibilityWarning?.let { para("WARNING: ${it.forReport(lang)}", bold = true, colorHex = "DC2626") }

        // 2. Wellbore & Drill String
        sectionHeader(BiText("2. بيانات البئر وعمود الحفر", "2. Wellbore & Composite Drill String"))
        table(
            listOf(
                "Bit Depth (MD) / Casing Shoe / KOP" to "${UnitConverter.fmtDepth(wellCase.wellbore.bitDepthMdFt, unitSystem)} / ${UnitConverter.fmtDepth(wellCase.wellbore.casingShoeMdFt, unitSystem)} / ${UnitConverter.fmtDepth(wellCase.wellbore.kopOrWindowMdFt, unitSystem)}",
                "Mud System / Weight / BF" to "${wellCase.wellbore.mudType.name} | ${UnitConverter.fmtMud(wellCase.wellbore.mudWeightPpg, unitSystem)} | BF=${UnitConverter.fmt(wellCase.wellbore.buoyancyFactor, 4)}"
            ) + mappedString.map { ms ->
                "${ms.section.name} (${ms.section.grade})" to
                    "${UnitConverter.fmtDepth(ms.topMdFt, unitSystem)}–${UnitConverter.fmtDepth(ms.bottomMdFt, unitSystem)} | OD ${ms.section.odIn}\" ID ${ms.section.idIn}\" | ${ms.section.nominalWeightPpf} ppf"
            }
        )

        // 3. Formulas & Live Substitutions
        sectionHeader(BiText("3. المعادلات الهندسية والتعويض الحي", "3. Step-by-Step Mathematical Formulas & Live Substitutions"))
        equationSheet(freePoint.equationSheet)
        equationSheet(safety.equationSheet)
        equationSheet(pill.equationSheet)
        if (jar.jarFound) equationSheet(jar.equationSheet)
        equationSheet(backOff.equationSheet)

        // 4. Diagrams
        sectionHeader(BiText("4. المخططات الهندسية (300 DPI)", "4. High-Resolution Engineering Diagrams (300 DPI)"))
        embeddedImage("rId1", 1, BiText("شكل 1: مخطط البئر وعمود الحفر", "Figure 1: Wellbore & Composite Drill String Schematic"), 5760000L, 4032000L)
        embeddedImage("rId2", 2, BiText("شكل 2: الانحدار الخطي لاختبار الاستطالة", "Figure 2: Multi-Point Stretch Regression Chart"))
        embeddedImage("rId3", 3, BiText("شكل 3: مظروف الشد والعزم API RP 7G", "Figure 3: API RP 7G Combined Tension–Torque Envelope"))
        embeddedImage("rId4", 4, BiText("شكل 4: ملف الضغط الهيدروستاتيكي", "Figure 4: Hydrostatic Pressure vs. TVD Profile"))

        // 5. Diagnostics
        sectionHeader(BiText("5. تشخيص الاستعصاء وخطة العمل", "5. Ranked Root-Cause Diagnosis & Action Plan"))
        para(diagnostics.summary.forReport(lang), bold = true)
        for (m in diagnostics.rankedMechanisms) {
            para("${m.title.forReport(lang)} (${m.probabilityPercent}%)", bold = true, colorHex = "0D3B66")
            para(m.rationale.forReport(lang))
            if (m == diagnostics.rankedMechanisms.first()) {
                m.immediateActions.forEach { para("• ${it.forReport(lang)}") }
                m.doNotDo.forEach { para("DO NOT: ${it.forReport(lang)}", bold = true, colorHex = "DC2626") }
            }
        }

        // 6. Incident Timeline & Shift Log
        if (wellCase.incidentLog.isNotEmpty()) {
            val evFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            sectionHeader(BiText("6. سجل أحداث الاستعصاء والضربات الزمني", "6. Stuck Pipe Incident Timeline & Shift Log"))
            table(
                wellCase.incidentLog.map { ev ->
                    "${evFmt.format(Date(ev.timestampMillis))} (${ev.type.labelEn})" to ev.note
                }
            )
        }

        // 7. Sign-off
        sectionHeader(BiText("7. اعتماد وتوقيعات موقع الحفر", "7. Formal Rig-Site Sign-Off Block"))
        table(
            listOf(
                "Driller / الحفار" to "${wellCase.metadata.drillerName.ifBlank { "____________________" }}  Sign: __________",
                "Toolpusher / رئيس الحفارة" to "${wellCase.metadata.toolpusherName.ifBlank { "____________________" }}  Sign: __________",
                "Drilling Engineer / مهندس الحفر" to "${wellCase.metadata.drillingEngineerName.ifBlank { "____________________" }}  Sign: __________",
                "Company Man / ممثل الشركة" to "${wellCase.metadata.companyManName.ifBlank { "____________________" }}  Sign: __________"
            )
        )

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"
            xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <w:body>
    $body
    <w:sectPr>
      <w:pgSz w:w="11906" w:h="16838"/>
      <w:pgMar w:top="900" w:right="900" w:bottom="900" w:left="900"/>
    </w:sectPr>
  </w:body>
</w:document>"""

        val contentTypesXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Default Extension="png" ContentType="image/png"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rootRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val docRelsXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/chart1.png"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/chart2.png"/>
  <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/chart3.png"/>
  <Relationship Id="rId4" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/image" Target="media/chart4.png"/>
</Relationships>"""

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val safeName = wellCase.metadata.wellName.replace(Regex("[^A-Za-z0-9_-]"), "_")
        val outFile = File(dir, "StuckPipePro_${safeName}_${System.currentTimeMillis()}.docx")

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun addText(path: String, text: String) {
                zos.putNextEntry(ZipEntry(path))
                zos.write(text.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addText("[Content_Types].xml", contentTypesXml)
            addText("_rels/.rels", rootRelsXml)
            addText("word/_rels/document.xml.rels", docRelsXml)
            addText("word/document.xml", documentXml)
            for ((name, bytes) in pngs) {
                zos.putNextEntry(ZipEntry("word/media/$name"))
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return outFile
    }
}

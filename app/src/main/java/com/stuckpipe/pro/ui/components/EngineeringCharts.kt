package com.stuckpipe.pro.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.domain.model.BackOffResult
import com.stuckpipe.pro.domain.model.EnvelopePoint
import com.stuckpipe.pro.domain.model.FreePointInput
import com.stuckpipe.pro.domain.model.FreePointResult
import com.stuckpipe.pro.domain.model.MappedStringSection
import com.stuckpipe.pro.domain.model.PillResult
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.SafetyLimitResult
import com.stuckpipe.pro.domain.model.WellboreGeometry
import kotlin.math.max

/**
 * Interactive zoomable & pannable container for all 4 Compose engineering charts.
 */
@Composable
fun ZoomableChartCard(
    title: String,
    subtitle: String = "",
    height: Dp = 280.dp,
    content: @Composable () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (scale > 1.02f || offset != Offset.Zero) {
                    TextButton(onClick = { scale = 1f; offset = Offset.Zero }) {
                        Text("Reset Zoom")
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFFAFAFC))
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                            scale = nextScale
                            offset = if (nextScale <= 1.01f) Offset.Zero else offset + pan
                        }
                    }
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                ) {
                    content()
                }
            }
        }
    }
}

private fun DrawScope.drawLabel(
    text: String,
    x: Float,
    y: Float,
    color: Color = Color(0xFF1E293B),
    sizePx: Float = 26f,
    bold: Boolean = false,
    align: Paint.Align = Paint.Align.LEFT
) {
    drawContext.canvas.nativeCanvas.drawText(
        text, x, y,
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color.toArgb()
            this.textSize = sizePx
            this.typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
            this.textAlign = align
        }
    )
}

@Composable
fun WellboreSchematicChart(
    wellbore: WellboreGeometry,
    mappedString: List<MappedStringSection>,
    freePoint: FreePointResult,
    pill: PillResult,
    backOff: BackOffResult,
    unitSystem: UnitSystem
) {
    ZoomableChartCard(
        title = "Wellbore & Drill String Schematic (Pinch to Zoom)",
        subtitle = "FP Band: ${UnitConverter.fmtDepth(freePoint.freePointPremiumFt, unitSystem)}–${UnitConverter.fmtDepth(freePoint.freePointNewFt, unitSystem)} | Pill: ${UnitConverter.fmtDepth(pill.pillTopMdFt, unitSystem)}–TD",
        height = 320.dp
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(8.dp)) {
            val topY = 24f
            val botY = size.height - 24f
            val spanY = (botY - topY).coerceAtLeast(10f)
            val td = wellbore.bitDepthMdFt.coerceAtLeast(500.0)
            fun yFor(md: Double) = topY + ((md / td).coerceIn(0.0, 1.0) * spanY).toFloat()

            val axisX = 115f
            val cx = size.width * 0.44f
            val csgW = 68f
            val ohW = 48f

            // Depth grid
            drawLine(Color(0xFF64748B), Offset(axisX, topY), Offset(axisX, botY), strokeWidth = 2f)
            for (i in 0..4) {
                val md = td * i / 4.0
                val y = yFor(md)
                drawLine(Color(0xFFE2E8F0), Offset(axisX, y), Offset(cx + csgW + 40f, y), strokeWidth = 1.5f)
                drawLabel(UnitConverter.fmtDepth(md, unitSystem, 0), axisX - 8f, y + 8f, sizePx = 22f, align = Paint.Align.RIGHT)
            }

            // Open hole & Casing
            val shoeY = yFor(wellbore.casingShoeMdFt)
            drawRect(Color(0xFFFEF3C7), Offset(cx - ohW, shoeY), Size(ohW * 2, botY - shoeY))
            drawRect(Color(0xFFB45309), Offset(cx - ohW, shoeY), Size(ohW * 2, botY - shoeY), style = Stroke(2.5f))

            drawRect(Color(0xFFE2E8F0), Offset(cx - csgW, topY), Size(csgW * 2, shoeY - topY))
            drawRect(Color(0xFF334155), Offset(cx - csgW, topY), Size(csgW * 2, shoeY - topY), style = Stroke(4f))

            // Spotting Pill Zone
            val pTopY = yFor(pill.pillTopMdFt)
            val pBotY = yFor(pill.pillBottomMdFt)
            drawRect(Color(0x700D9488), Offset(cx - ohW + 2f, pTopY), Size((ohW - 2f) * 2, max(pBotY - pTopY, 6f)))

            // Free Point Band
            val fp1 = yFor(minOf(freePoint.freePointPremiumFt, freePoint.freePointNewFt))
            val fp2 = yFor(maxOf(freePoint.freePointPremiumFt, freePoint.freePointNewFt))
            drawRect(Color(0x55EF4444), Offset(cx - csgW - 18f, fp1), Size((csgW + 18f) * 2, max(fp2 - fp1, 10f)))

            // Drill String Sections
            mappedString.forEach { ms ->
                val y1 = yFor(ms.topMdFt)
                val y2 = yFor(ms.bottomMdFt)
                val (hw, col) = when (ms.section.category) {
                    PipeCategory.DRILL_PIPE -> 13f to Color(0xFF2563EB)
                    PipeCategory.HWDP -> 19f to Color(0xFF7C3AED)
                    PipeCategory.DRILLING_JAR -> 25f to Color(0xFFEA580C)
                    PipeCategory.DRILL_COLLAR -> 26f to Color(0xFF334155)
                    else -> 20f to Color(0xFF475569)
                }
                drawRect(col, Offset(cx - hw, y1), Size(hw * 2, max(y2 - y1, 5f)))
            }

            // KOP & Target Back-Off lines
            val kopY = yFor(wellbore.kopOrWindowMdFt)
            drawLine(
                Color(0xFF9333EA), Offset(cx - csgW - 24f, kopY), Offset(cx + csgW + 30f, kopY),
                strokeWidth = 3f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f))
            )
            val boY = yFor(backOff.targetMdFt)
            drawLine(
                Color(0xFFDC2626), Offset(cx - csgW - 24f, boY), Offset(cx + csgW + 30f, boY),
                strokeWidth = 3.5f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 6f))
            )

            // Right-side callout labels
            val lx = cx + csgW + 42f
            drawLabel("KOP: ${UnitConverter.fmtDepth(wellbore.kopOrWindowMdFt, unitSystem)}", lx, kopY + 6f, Color(0xFF7E22CE), 22f, true)
            drawLabel("Shoe: ${UnitConverter.fmtDepth(wellbore.casingShoeMdFt, unitSystem)}", lx, shoeY + 6f, Color(0xFF1E293B), 22f, true)
            drawLabel("FP Band", lx, (fp1 + fp2) / 2f, Color(0xFFDC2626), 22f, true)
            drawLabel("Back-Off", lx, boY + 24f, Color(0xFFB91C1C), 21f, true)
            drawLabel("Pill Zone", lx, (pTopY + pBotY) / 2f + 16f, Color(0xFF0F766E), 22f, true)
        }
    }
}

@Composable
fun StretchRegressionChart(
    input: FreePointInput,
    result: FreePointResult,
    unitSystem: UnitSystem
) {
    ZoomableChartCard(
        title = "Multi-Point Stretch Regression (ΔL vs. Hookload)",
        subtitle = "Slope = ${UnitConverter.fmt(UnitConverter.stretchSlopeFromUs(result.slopeInPerKlb, unitSystem), 4)} ${UnitConverter.slopeUnit(unitSystem)} | R² = ${UnitConverter.fmt(result.rSquared, 4)}",
        height = 240.dp
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val left = 84f
            val right = size.width - 26f
            val top = 22f
            val bottom = size.height - 48f

            val pts = input.readings.sortedBy { it.hookloadKlb }
            val minF = (pts.minOfOrNull { it.hookloadKlb } ?: 100.0) - 15.0
            val maxF = (pts.maxOfOrNull { it.hookloadKlb } ?: 400.0) + 15.0
            val maxL = ((pts.maxOfOrNull { it.stretchIn } ?: 50.0) * 1.15).coerceAtLeast(10.0)

            fun xFor(f: Double) = left + (((f - minF) / (maxF - minF).coerceAtLeast(1.0)) * (right - left)).toFloat()
            fun yFor(l: Double) = bottom - ((l / maxL) * (bottom - top)).toFloat()

            for (i in 0..4) {
                val l = maxL * i / 4.0
                val y = yFor(l)
                drawLine(Color(0xFFE2E8F0), Offset(left, y), Offset(right, y), 1.5f)
                drawLabel(UnitConverter.fmt(UnitConverter.smallLenFromUs(l, unitSystem), 0), left - 10f, y + 6f, sizePx = 22f, align = Paint.Align.RIGHT)

                val f = minF + (maxF - minF) * i / 4.0
                val x = xFor(f)
                drawLine(Color(0xFFE2E8F0), Offset(x, top), Offset(x, bottom), 1.5f)
                drawLabel(UnitConverter.fmt(UnitConverter.forceFromUs(f, unitSystem), 0), x, bottom + 28f, sizePx = 22f, align = Paint.Align.CENTER)
            }

            drawLine(Color(0xFF1E293B), Offset(left, top), Offset(left, bottom), 2.5f)
            drawLine(Color(0xFF1E293B), Offset(left, bottom), Offset(right, bottom), 2.5f)

            if (pts.size >= 2) {
                val f1 = pts.first().hookloadKlb
                val f2 = pts.last().hookloadKlb
                drawLine(
                    Color(0xFF0F766E),
                    Offset(xFor(f1), yFor(result.slopeInPerKlb * f1 + result.interceptIn)),
                    Offset(xFor(f2), yFor(result.slopeInPerKlb * f2 + result.interceptIn)),
                    strokeWidth = 4f
                )
            }
            pts.forEach { p ->
                drawCircle(Color(0xFF1D4ED8), 8f, Offset(xFor(p.hookloadKlb), yFor(p.stretchIn)))
                drawCircle(Color.White, 3.5f, Offset(xFor(p.hookloadKlb), yFor(p.stretchIn)))
            }
        }
    }
}

@Composable
fun TensionTorqueEnvelopeChart(
    input: FreePointInput,
    safety: SafetyLimitResult,
    unitSystem: UnitSystem
) {
    ZoomableChartCard(
        title = "API RP 7G Combined Tension–Torque Envelope",
        subtitle = "Curves: 80% / 85% / 90% / 100% Premium Yield  |  Status: ${safety.status.name}",
        height = 250.dp
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val left = 86f
            val right = size.width - 26f
            val top = 24f
            val bottom = size.height - 48f

            val maxQ = (safety.curve100.maxOfOrNull { it.torqueFtLbs } ?: 50_000.0).coerceAtLeast(input.appliedSurfaceTorqueFtLbs * 1.15).coerceAtLeast(10_000.0)
            val maxT = (safety.curve100.maxOfOrNull { it.tensionKlb } ?: 600.0).coerceAtLeast(safety.actualTopTensionKlb * 1.15).coerceAtLeast(100.0)

            fun xFor(q: Double) = left + ((q / maxQ) * (right - left)).toFloat()
            fun yFor(t: Double) = bottom - ((t / maxT) * (bottom - top)).toFloat()

            for (i in 0..4) {
                val t = maxT * i / 4.0
                val y = yFor(t)
                drawLine(Color(0xFFE2E8F0), Offset(left, y), Offset(right, y), 1.5f)
                drawLabel(UnitConverter.fmt(UnitConverter.forceFromUs(t, unitSystem), 0), left - 10f, y + 6f, sizePx = 21f, align = Paint.Align.RIGHT)

                val q = maxQ * i / 4.0
                val x = xFor(q)
                drawLine(Color(0xFFE2E8F0), Offset(x, top), Offset(x, bottom), 1.5f)
                drawLabel(UnitConverter.fmt(UnitConverter.torqueFromUs(q, unitSystem) / 1000.0, 0) + "k", x, bottom + 28f, sizePx = 21f, align = Paint.Align.CENTER)
            }
            drawLine(Color(0xFF1E293B), Offset(left, top), Offset(left, bottom), 2.5f)
            drawLine(Color(0xFF1E293B), Offset(left, bottom), Offset(right, bottom), 2.5f)

            fun plotCurve(pts: List<EnvelopePoint>, color: Color, dashed: Boolean) {
                if (pts.isEmpty()) return
                val path = Path()
                pts.forEachIndexed { idx, p ->
                    val x = xFor(p.torqueFtLbs)
                    val y = yFor(p.tensionKlb)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path, color,
                    style = Stroke(
                        width = 3.5f,
                        pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 6f)) else null
                    )
                )
            }

            plotCurve(safety.curve100, Color(0xFFDC2626), false)
            plotCurve(safety.curve90, Color(0xFFEA580C), true)
            plotCurve(safety.curve85, Color(0xFFD97706), true)
            plotCurve(safety.curve80, Color(0xFF16A34A), false)

            val ox = xFor(input.appliedSurfaceTorqueFtLbs)
            val oy = yFor(safety.actualTopTensionKlb)
            drawCircle(Color(0xFF1D4ED8), 10f, Offset(ox, oy))
            drawCircle(Color.White, 4f, Offset(ox, oy))
            drawLabel("OP", ox + 12f, oy + 6f, Color(0xFF1D4ED8), 22f, true)
        }
    }
}

@Composable
fun HydrostaticProfileChart(
    pill: PillResult,
    unitSystem: UnitSystem
) {
    ZoomableChartCard(
        title = "Hydrostatic Pressure vs. TVD (Before / After Pill)",
        subtitle = "ΔPh = ${UnitConverter.fmtPressure(pill.deltaHydrostaticPsi, unitSystem)} | Overbalance = ${UnitConverter.fmtPressure(pill.overbalanceAfterPillPsi, unitSystem)}",
        height = 250.dp
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(12.dp)) {
            val left = 88f
            val right = size.width - 24f
            val top = 20f
            val bottom = size.height - 46f

            val pts = pill.pressureProfile
            val maxZ = (pts.maxOfOrNull { it.tvdFt } ?: 10_000.0).coerceAtLeast(1000.0)
            val maxP = (pts.maxOfOrNull { maxOf(it.originalHydrostaticPsi, it.pillHydrostaticPsi, it.porePressurePsi) } ?: 6000.0) * 1.1

            fun xFor(p: Double) = left + ((p / maxP) * (right - left)).toFloat()
            fun yFor(z: Double) = top + ((z / maxZ) * (bottom - top)).toFloat()

            for (i in 0..4) {
                val z = maxZ * i / 4.0
                val y = yFor(z)
                drawLine(Color(0xFFE2E8F0), Offset(left, y), Offset(right, y), 1.5f)
                drawLabel(UnitConverter.fmtDepth(z, unitSystem, 0), left - 8f, y + 6f, sizePx = 20f, align = Paint.Align.RIGHT)

                val p = maxP * i / 4.0
                val x = xFor(p)
                drawLine(Color(0xFFE2E8F0), Offset(x, top), Offset(x, bottom), 1.5f)
                drawLabel(UnitConverter.fmt(UnitConverter.pressureFromUs(p, unitSystem), 0), x, bottom + 28f, sizePx = 20f, align = Paint.Align.CENTER)
            }
            drawLine(Color(0xFF1E293B), Offset(left, top), Offset(left, bottom), 2.5f)
            drawLine(Color(0xFF1E293B), Offset(left, bottom), Offset(right, bottom), 2.5f)

            fun plot(sel: (com.stuckpipe.pro.domain.model.PressureProfilePoint) -> Double, col: Color, dashed: Boolean) {
                if (pts.isEmpty()) return
                val path = Path()
                pts.forEachIndexed { idx, pt ->
                    val x = xFor(sel(pt))
                    val y = yFor(pt.tvdFt)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, col, style = Stroke(3.5f, pathEffect = if (dashed) PathEffect.dashPathEffect(floatArrayOf(10f, 6f)) else null))
            }

            plot({ it.originalHydrostaticPsi }, Color(0xFF1D4ED8), false)
            plot({ it.pillHydrostaticPsi }, Color(0xFF0D9488), false)
            plot({ it.porePressurePsi }, Color(0xFFDC2626), true)

            drawLabel("— Mud  — Pill  -- Pore P", right - 8f, top + 20f, Color(0xFF334155), 21f, true, Paint.Align.RIGHT)
        }
    }
}

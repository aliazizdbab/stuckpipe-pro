package com.stuckpipe.pro.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stuckpipe.pro.core.i18n.AppLanguage
import com.stuckpipe.pro.core.i18n.AppStrings
import com.stuckpipe.pro.core.theme.FormulaPalette
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.domain.engine.FreePointEngine
import com.stuckpipe.pro.domain.model.IncidentEventType
import com.stuckpipe.pro.domain.model.SafetyStatus
import com.stuckpipe.pro.domain.model.StretchReading
import com.stuckpipe.pro.ui.components.KpiTile
import com.stuckpipe.pro.ui.components.NumericField
import com.stuckpipe.pro.ui.components.SafetyStatusBanner
import com.stuckpipe.pro.ui.components.SectionCard
import com.stuckpipe.pro.ui.components.WeightIndicatorVerificationCard
import com.stuckpipe.pro.ui.viewmodel.MainUiState
import com.stuckpipe.pro.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dedicated Rig-Floor Fast Field Entry Screen:
 * Glove-friendly +/- steppers, instant Traffic-Light safety dashboard,
 * Standalone + Combined Tension/Torque limits, Wireline FPIT comparison,
 * Jar Blow Counter & Incident Timeline, Pipe Tally, and Quick Unit Converter.
 */
@Composable
fun FieldModeScreen(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val lang = state.language
    val units = state.unitSystem
    val well = state.activeWell
    val wb = well.wellbore
    val fpIn = well.freePointInput
    val comp = state.computed ?: return

    val firstReading = fpIn.readings.firstOrNull() ?: StretchReading("r1", 200.0, 0.0)
    val lastReading = fpIn.readings.lastOrNull() ?: StretchReading("r2", 300.0, 50.0)
    val overpullKlb = (lastReading.hookloadKlb - firstReading.hookloadKlb).coerceAtLeast(10.0)
    val stretchIn = (lastReading.stretchIn - firstReading.stretchIn).coerceAtLeast(1.0)

    var newNoteText by remember { mutableStateOf("") }
    var tallyStands by remember { mutableIntStateOf(100) }
    var tallySingles by remember { mutableIntStateOf(2) }
    var convCategory by remember { mutableIntStateOf(0) } // 0=MW, 1=Vol, 2=Force, 3=Torque
    var convInput by remember { mutableDoubleStateOf(12.0) }

    val timeFmt = remember { SimpleDateFormat("HH:mm (dd/MM)", Locale.US) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Traffic-Light Live Safety & Sanity Validator Header
        item {
            SafetyStatusBanner(
                status = comp.safety.status,
                title = AppStrings.t(
                    lang,
                    "لوحة البريمة الحية — السلامة: ${comp.safety.status.name} | التحكم في البئر: ${comp.pill.wellControlRisk.name}",
                    "RIG-FLOOR LIVE — MOP: ${comp.safety.status.name} | Well Control: ${comp.pill.wellControlRisk.name}"
                ),
                detail = AppStrings.t(
                    lang,
                    "الشد الفعلي: ${UnitConverter.fmtForce(comp.safety.actualTopTensionKlb, units)} (${UnitConverter.fmt(comp.safety.percentOfYield, 0)}%) | العزم المطبق: ${UnitConverter.fmtTorque(fpIn.appliedSurfaceTorqueFtLbs, units)} | أقصى عزم متبقٍ 90%: ${UnitConverter.fmtTorque(comp.safety.maxAllowableTorqueAtTension90FtLbs, units)}",
                    "Top Tension: ${UnitConverter.fmtForce(comp.safety.actualTopTensionKlb, units)} (${UnitConverter.fmt(comp.safety.percentOfYield, 0)}%) | Torque: ${UnitConverter.fmtTorque(fpIn.appliedSurfaceTorqueFtLbs, units)} | Max Rem. Torque 90%: ${UnitConverter.fmtTorque(comp.safety.maxAllowableTorqueAtTension90FtLbs, units)}"
                )
            )
        }

        if (comp.validationIssues.isNotEmpty()) {
            item {
                val topIssue = comp.validationIssues.first()
                Surface(
                    color = FormulaPalette.WarningAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, FormulaPalette.WarningAmber),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                AppStrings.t(lang, "حارس صحة المدخلات (${comp.validationIssues.size} تنبيه)", "Sanity Validator (${comp.validationIssues.size} alert)"),
                                style = MaterialTheme.typography.labelLarge,
                                color = FormulaPalette.WarningAmber
                            )
                            Text(topIssue.message.get(lang), style = MaterialTheme.typography.bodySmall)
                        }
                        if (comp.validationIssues.any { it.autoFixable }) {
                            Button(onClick = viewModel::autoFixWellGeometry) {
                                Text(AppStrings.t(lang, "إصلاح تلقائي", "Auto-Fix"))
                            }
                        }
                    }
                }
            }
        }

        // 1B. Full Drill String Weight & Weight Indicator Verification Card
        item {
            WeightIndicatorVerificationCard(
                summary = comp.stringWeight,
                language = lang,
                unitSystem = units,
                showEquations = false,
                onObservedHookloadChanged = { klb ->
                    viewModel.updateActiveWell { it.copy(observedRotatingHookloadKlb = klb) }
                }
            )
        }

        // 2. Glove-Friendly Fast Field Entry Steppers
        item {
            SectionCard(
                title = AppStrings.t(lang, "إدخال سريع على البريمة (أزرار كبيرة للقفازات)", "Fast Rig-Floor Entry (Glove-Friendly Steppers)"),
                subtitle = AppStrings.t(lang, "أي تعديل هنا يحدّث جميع الحاسبات والرسوم والتقارير لحظياً", "Updates all calculators, charts & reports in real time")
            ) {
                FastStepperRow(
                    label = AppStrings.t(lang, "أعلى حمل خطاف (Max HL)", "Max Hookload"),
                    displayValue = UnitConverter.fmtForce(lastReading.hookloadKlb, units),
                    onMinus = {
                        val next = (lastReading.hookloadKlb - 10.0).coerceAtLeast(firstReading.hookloadKlb + 10.0)
                        viewModel.updateActiveWell { w ->
                            val scaled = FreePointEngine.rescaleReadings(
                                w.freePointInput.readings, next, lastReading.stretchIn
                            )
                            w.copy(freePointInput = w.freePointInput.copy(readings = scaled))
                        }
                    },
                    onPlus = {
                        val next = lastReading.hookloadKlb + 10.0
                        viewModel.updateActiveWell { w ->
                            val scaled = FreePointEngine.rescaleReadings(
                                w.freePointInput.readings, next, lastReading.stretchIn
                            )
                            w.copy(freePointInput = w.freePointInput.copy(readings = scaled))
                        }
                    }
                )

                FastStepperRow(
                    label = AppStrings.t(lang, "قراءة الاستطالة الكلية (ΔL)", "Total Stretch ΔL"),
                    displayValue = "${UnitConverter.fmt(UnitConverter.smallLenFromUs(stretchIn, units), 1)} ${UnitConverter.smallLenUnit(units)} (ΔF=${UnitConverter.fmt(overpullKlb, 0)} klb)",
                    onMinus = {
                        val next = (lastReading.stretchIn - 2.0).coerceAtLeast(firstReading.stretchIn + 1.0)
                        viewModel.updateActiveWell { w ->
                            val scaled = FreePointEngine.rescaleReadings(
                                w.freePointInput.readings, lastReading.hookloadKlb, next
                            )
                            w.copy(freePointInput = w.freePointInput.copy(readings = scaled))
                        }
                    },
                    onPlus = {
                        val next = lastReading.stretchIn + 2.0
                        viewModel.updateActiveWell { w ->
                            val scaled = FreePointEngine.rescaleReadings(
                                w.freePointInput.readings, lastReading.hookloadKlb, next
                            )
                            w.copy(freePointInput = w.freePointInput.copy(readings = scaled))
                        }
                    }
                )

                FastStepperRow(
                    label = AppStrings.t(lang, "العزم السطحي المطبق (Torque)", "Applied Surface Torque"),
                    displayValue = UnitConverter.fmtTorque(fpIn.appliedSurfaceTorqueFtLbs, units),
                    onMinus = {
                        val next = (fpIn.appliedSurfaceTorqueFtLbs - 1_000.0).coerceAtLeast(0.0)
                        viewModel.updateActiveWell { w ->
                            w.copy(freePointInput = w.freePointInput.copy(appliedSurfaceTorqueFtLbs = next))
                        }
                    },
                    onPlus = {
                        val next = fpIn.appliedSurfaceTorqueFtLbs + 1_000.0
                        viewModel.updateActiveWell { w ->
                            w.copy(freePointInput = w.freePointInput.copy(appliedSurfaceTorqueFtLbs = next))
                        }
                    }
                )

                FastStepperRow(
                    label = AppStrings.t(lang, "كثافة الطين (Mud Weight)", "Mud Weight"),
                    displayValue = "${UnitConverter.fmtMud(wb.mudWeightPpg, units)}  (BF=${UnitConverter.fmt(wb.buoyancyFactor, 3)})",
                    onMinus = {
                        val next = (wb.mudWeightPpg - 0.2).coerceAtLeast(8.3)
                        viewModel.updateActiveWell { w -> w.copy(wellbore = w.wellbore.copy(mudWeightPpg = next)) }
                    },
                    onPlus = {
                        val next = (wb.mudWeightPpg + 0.2).coerceAtMost(22.0)
                        viewModel.updateActiveWell { w -> w.copy(wellbore = w.wellbore.copy(mudWeightPpg = next)) }
                    }
                )

                FastStepperRow(
                    label = AppStrings.t(lang, "عمق الدقاق (Bit Depth MD)", "Bit Depth MD"),
                    displayValue = UnitConverter.fmtDepth(wb.bitDepthMdFt, units),
                    onMinus = {
                        val nextMd = (wb.bitDepthMdFt - 100.0).coerceAtLeast(500.0)
                        viewModel.updateActiveWell { w ->
                            val sorted = w.drillString.sortedBy { it.orderFromBit }
                            val lowerSum = sorted.dropLast(1).sumOf { it.lengthFt }
                            val adjusted = if (sorted.isNotEmpty()) {
                                sorted.dropLast(1) + sorted.last().copy(lengthFt = (nextMd - lowerSum).coerceAtLeast(30.0))
                            } else sorted
                            w.copy(
                                wellbore = w.wellbore.copy(bitDepthMdFt = nextMd),
                                drillString = adjusted
                            )
                        }
                    },
                    onPlus = {
                        val nextMd = wb.bitDepthMdFt + 100.0
                        viewModel.updateActiveWell { w ->
                            val sorted = w.drillString.sortedBy { it.orderFromBit }
                            val lowerSum = sorted.dropLast(1).sumOf { it.lengthFt }
                            val adjusted = if (sorted.isNotEmpty()) {
                                sorted.dropLast(1) + sorted.last().copy(lengthFt = (nextMd - lowerSum).coerceAtLeast(30.0))
                            } else sorted
                            w.copy(
                                wellbore = w.wellbore.copy(bitDepthMdFt = nextMd),
                                drillString = adjusted
                            )
                        }
                    }
                )
            }
        }

        // 3. Standalone + Combined Tension & Torque Summary
        item {
            SectionCard(
                title = AppStrings.t(lang, "حدود الشد والعزم المسموحة (منفرداً ومجتمعاً — API RP 7G)", "Allowed Tension & Torque Limits (Standalone & Combined)")
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "الشد الصافي 90% (Q=0)", "Pure Tension 90%"),
                        value = UnitConverter.fmtForce(comp.safety.pureTensionLimit90Klb, units),
                        accent = FormulaPalette.VarBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "العزم الصافي (MUT/Body)", "Pure Torque Limit"),
                        value = UnitConverter.fmtTorque(comp.safety.governingPureTorqueFtLbs, units),
                        accent = FormulaPalette.VarPurple,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "أقصى شد مع العزم الحالي", "Max Tension @Torque"),
                        value = UnitConverter.fmtForce(comp.safety.combinedTensionLimit90Klb, units),
                        accent = FormulaPalette.VarAmber,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "أقصى عزم مع الشد الحالي", "Max Torque @Tension"),
                        value = UnitConverter.fmtTorque(comp.safety.maxAllowableTorqueAtTension90FtLbs, units),
                        accent = FormulaPalette.VarCrimson,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Free Point vs Wireline FPIT + 1-Tap Back-Off + Pill & Jar Instant Deck
        item {
            SectionCard(
                title = AppStrings.t(lang, "ملخص العمليات الحرج (Free Point / FPIT / Jar / Pill / Back-Off)", "Critical Operations Deck (FP / FPIT / Jar / Pill / Back-Off)")
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "نطاق نقطة التحرر", "Free Point Band"),
                        value = "${UnitConverter.fmt(UnitConverter.depthFromUs(comp.freePoint.freePointPremiumFt, units), 0)}–${UnitConverter.fmtDepth(comp.freePoint.freePointNewFt, units)}",
                        accent = FormulaPalette.VarCrimson,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "نقطة التعادل Back-Off", "Back-Off Neutral HL"),
                        value = UnitConverter.fmtForce(comp.backOff.neutralPointHookloadKlb, units),
                        accent = FormulaPalette.VarBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "ضربات الـ Pill / الإزاحة", "Pill / Disp Strokes"),
                        value = "${comp.pill.pillPumpStrokes} / ${comp.pill.displacementStrokes} stk",
                        accent = FormulaPalette.VarTeal,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "إطلاق الـ Jar (UP / DN)", "Jar Fire (UP / DN)"),
                        value = if (comp.jar.jarFound)
                            "${UnitConverter.fmt(UnitConverter.forceFromUs(comp.jar.surfaceHookloadToFireUpKlb, units), 0)} / ${UnitConverter.fmt(UnitConverter.forceFromUs(comp.jar.surfaceHookloadToFireDownKlb, units), 0)} ${UnitConverter.forceUnit(units)}"
                        else "No Jar",
                        accent = FormulaPalette.VarAmber,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Wireline FPIT Depth comparison & 1-Tap Back-Off Sync
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    NumericField(
                        label = AppStrings.t(lang, "عمق Wireline FPIT (اختياري)", "Wireline FPIT MD"),
                        value = UnitConverter.depthFromUs(well.wirelineFpitMdFt ?: 0.0, units),
                        unit = UnitConverter.depthUnit(units),
                        decimals = 0,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        val ft = UnitConverter.depthToUs(v, units)
                        viewModel.updateActiveWell { it.copy(wirelineFpitMdFt = if (ft > 0.0) ft else null) }
                    }
                    Button(onClick = viewModel::setBackOffTwoJointsAboveFreePoint) {
                        Icon(Icons.Default.GpsFixed, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(lang, "ضبط Back-Off (+2 Jts)", "Set Back-Off (-2 Jts)"))
                    }
                }
                well.wirelineFpitMdFt?.let { fpit ->
                    val diff = fpit - comp.freePoint.freePointActiveFt
                    Text(
                        text = AppStrings.t(
                            lang,
                            "مقارنة FPIT مع الاستطالة: FPIT = ${UnitConverter.fmtDepth(fpit, units)} | الفارق عن الحساب = ${UnitConverter.fmtDepth(diff, units)}",
                            "FPIT vs. Stretch Comparison: FPIT = ${UnitConverter.fmtDepth(fpit, units)} | Δ = ${UnitConverter.fmtDepth(diff, units)}"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 5. Jar Blow Counter & Stuck Pipe Incident Timeline
        item {
            val now = System.currentTimeMillis()
            val stuckHours = well.stuckStartTimeMillis?.let { (now - it) / 3600_000.0 }
            val soakHours = well.pillSpottedTimeMillis?.let { (now - it) / 3600_000.0 }

            SectionCard(
                title = AppStrings.t(lang, "عداد ضربات الـ Jar وسجل أحداث الاستعصاء (Shift Log)", "Jar Blow Counter & Incident Timeline (Shift Log)"),
                subtitle = AppStrings.t(
                    lang,
                    "إجمالي الضربات: UP=${well.jarBlowsUp} | DOWN=${well.jarBlowsDown}" +
                        (stuckHours?.let { " | مدة الاستعصاء: ${UnitConverter.fmt(it, 1)}h" } ?: "") +
                        (soakHours?.let { " | نقع الـ Pill: ${UnitConverter.fmt(it, 1)}h" } ?: ""),
                    "Total Blows: UP=${well.jarBlowsUp} | DOWN=${well.jarBlowsDown}" +
                        (stuckHours?.let { " | Stuck: ${UnitConverter.fmt(it, 1)}h" } ?: "") +
                        (soakHours?.let { " | Pill Soak: ${UnitConverter.fmt(it, 1)}h" } ?: "")
                )
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { viewModel.recordJarBlow(isUp = true) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = FormulaPalette.VarBlue)
                    ) {
                        Text(AppStrings.t(lang, "+1 ضربة Jar لأعلى (${well.jarBlowsUp})", "+1 Jar UP (${well.jarBlowsUp})"))
                    }
                    Button(
                        onClick = { viewModel.recordJarBlow(isUp = false) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = FormulaPalette.VarPurple)
                    ) {
                        Text(AppStrings.t(lang, "+1 ضربة Jar لأسفل (${well.jarBlowsDown})", "+1 Jar DOWN (${well.jarBlowsDown})"))
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        IncidentEventType.STUCK_OCCURRED,
                        IncidentEventType.PILL_SPOTTED,
                        IncidentEventType.STRETCH_TEST,
                        IncidentEventType.WIRELINE_FPIT,
                        IncidentEventType.BACK_OFF
                    ).forEach { evType ->
                        FilledTonalButton(
                            onClick = { viewModel.addIncidentEvent(evType, if (lang == AppLanguage.AR) evType.labelAr else evType.labelEn) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("+ ${if (lang == AppLanguage.AR) evType.labelAr else evType.labelEn}", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newNoteText,
                        onValueChange = { newNoteText = it },
                        label = { Text(AppStrings.t(lang, "أضف ملاحظة للوردية...", "Add shift / event note...")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        if (newNoteText.isNotBlank()) {
                            viewModel.addIncidentEvent(IncidentEventType.GENERAL_NOTE, newNoteText)
                            newNoteText = ""
                        }
                    }) {
                        Text(AppStrings.t(lang, "تسجيل", "Log"))
                    }
                }

                well.incidentLog.take(6).forEach { ev ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    "${timeFmt.format(Date(ev.timestampMillis))} — ${if (lang == AppLanguage.AR) ev.type.labelAr else ev.type.labelEn}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(ev.note, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { viewModel.deleteIncidentEvent(ev.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // 6. Quick Pipe Tally (Stands x 93 ft / Joints x 31 ft)
        item {
            val avgJt = well.avgJointLengthFt.coerceIn(20.0, 45.0)
            val tallyLengthFt = (tallyStands * 3 + tallySingles) * avgJt
            SectionCard(
                title = AppStrings.t(lang, "حاسبة التالّي السريعة (Stands & Joints Tally)", "Quick Pipe Tally Calculator (Stands & Joints)")
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField(
                        label = AppStrings.t(lang, "عدد الـ Stands (3 Jts)", "Stands (×3)"),
                        value = tallyStands.toDouble(),
                        decimals = 0,
                        modifier = Modifier.weight(1f)
                    ) { tallyStands = it.toInt().coerceAtLeast(0) }
                    NumericField(
                        label = AppStrings.t(lang, "مواسير مفردة Singles", "Singles"),
                        value = tallySingles.toDouble(),
                        decimals = 0,
                        modifier = Modifier.weight(1f)
                    ) { tallySingles = it.toInt().coerceAtLeast(0) }
                    NumericField(
                        label = AppStrings.t(lang, "طول الماسورة", "Avg Joint"),
                        value = avgJt,
                        unit = "ft",
                        decimals = 1,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { it.copy(avgJointLengthFt = v.coerceIn(20.0, 45.0)) }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "= ${UnitConverter.fmtDepth(tallyLengthFt, units, 1)}  (${tallyStands * 3 + tallySingles} joints)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = FormulaPalette.VarTeal
                    )
                    OutlinedButton(onClick = {
                        viewModel.updateActiveWell { it.copy(backOffInput = it.backOffInput.copy(targetBackOffMdFt = tallyLengthFt)) }
                    }) {
                        Text(AppStrings.t(lang, "استخدام كعمق Back-Off", "Use as Back-Off MD"))
                    }
                }
            }
        }

        // 7. Quick Drilling Unit Converter Widget
        item {
            SectionCard(
                title = AppStrings.t(lang, "محوّل وحدات الحفر السريع", "Quick Oilfield Unit Converter")
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        AppStrings.t(lang, "كثافة الطين (ppg)", "Mud Wt (ppg)"),
                        AppStrings.t(lang, "الحجم (bbl)", "Volume (bbl)"),
                        AppStrings.t(lang, "القوة/الوزن (klb)", "Force (klb)"),
                        AppStrings.t(lang, "العزم (ft-lbs)", "Torque (ft-lbs)")
                    ).forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = convCategory == idx,
                            onClick = {
                                convCategory = idx
                                convInput = when (idx) {
                                    0 -> 12.0
                                    1 -> 100.0
                                    2 -> 250.0
                                    else -> 20_000.0
                                }
                            },
                            label = { Text(lbl) }
                        )
                    }
                }
                NumericField(
                    label = AppStrings.t(lang, "أدخل القيمة للتحويل", "Input Value"),
                    value = convInput,
                    decimals = 2,
                    modifier = Modifier.fillMaxWidth()
                ) { convInput = it }

                val summary = when (convCategory) {
                    0 -> "${UnitConverter.fmt(convInput, 2)} ppg  =  ${UnitConverter.fmt(convInput * UnitConverter.PPG_TO_SG, 3)} sg  =  ${UnitConverter.fmt(convInput * 0.052, 4)} psi/ft  =  ${UnitConverter.fmt(convInput * 119.826, 0)} kg/m³"
                    1 -> "${UnitConverter.fmt(convInput, 1)} bbl  =  ${UnitConverter.fmt(convInput * 42.0, 0)} US gal  =  ${UnitConverter.fmt(convInput * UnitConverter.BBL_TO_M3, 2)} m³  =  ${UnitConverter.fmt(convInput * 158.987, 0)} L"
                    2 -> "${UnitConverter.fmt(convInput, 1)} klb  =  ${UnitConverter.fmt(convInput * 0.453592, 2)} Metric Tons  =  ${UnitConverter.fmt(convInput * UnitConverter.KLB_TO_KN, 1)} kN"
                    else -> "${UnitConverter.fmt(convInput, 0)} ft-lbs  =  ${UnitConverter.fmt(convInput * UnitConverter.FTLBS_TO_NM, 0)} N·m  =  ${UnitConverter.fmt(convInput * 0.0013558, 2)} kN·m"
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FastStepperRow(
    label: String,
    displayValue: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(displayValue, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalIconButton(onClick = onMinus) {
                    Icon(Icons.Default.Remove, contentDescription = "Decrease")
                }
                FilledTonalIconButton(onClick = onPlus) {
                    Icon(Icons.Default.Add, contentDescription = "Increase")
                }
            }
        }
    }
}

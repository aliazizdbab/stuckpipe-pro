package com.stuckpipe.pro.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stuckpipe.pro.core.i18n.AppLanguage
import com.stuckpipe.pro.core.i18n.AppStrings
import com.stuckpipe.pro.core.theme.FormulaPalette
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.domain.engine.BackOffEngine
import com.stuckpipe.pro.domain.model.PillChemicalType
import com.stuckpipe.pro.domain.model.SafetyStatus
import com.stuckpipe.pro.domain.model.StretchReading
import com.stuckpipe.pro.ui.components.HydrostaticProfileChart
import com.stuckpipe.pro.ui.components.KpiTile
import com.stuckpipe.pro.ui.components.LiveEquationPanel
import com.stuckpipe.pro.ui.components.NumericField
import com.stuckpipe.pro.ui.components.SafetyStatusBanner
import com.stuckpipe.pro.ui.components.SectionCard
import com.stuckpipe.pro.ui.components.StretchRegressionChart
import com.stuckpipe.pro.ui.components.TensionTorqueEnvelopeChart
import com.stuckpipe.pro.ui.viewmodel.MainUiState
import com.stuckpipe.pro.ui.viewmodel.MainViewModel
import java.util.UUID

@Composable
fun CalculatorsScreen(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val lang = state.language
    val subTab = state.selectedCalcSubTab

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = subTab) {
            Tab(
                selected = subTab == 0,
                onClick = { viewModel.selectCalcSubTab(0) },
                text = { Text(AppStrings.calcFreePoint.get(lang), maxLines = 1) }
            )
            Tab(
                selected = subTab == 1,
                onClick = { viewModel.selectCalcSubTab(1) },
                text = { Text(AppStrings.calcPillJar.get(lang), maxLines = 1) }
            )
            Tab(
                selected = subTab == 2,
                onClick = { viewModel.selectCalcSubTab(2) },
                text = { Text(AppStrings.calcBackOff.get(lang), maxLines = 1) }
            )
        }

        when (subTab) {
            0 -> FreePointAndMopTab(state, viewModel)
            1 -> PillAndJarTab(state, viewModel)
            else -> BackOffTab(state, viewModel)
        }
    }
}

@Composable
private fun FreePointAndMopTab(state: MainUiState, viewModel: MainViewModel) {
    val lang = state.language
    val units = state.unitSystem
    val fpIn = state.activeWell.freePointInput
    val comp = state.computed ?: return
    val fp = comp.freePoint
    val safety = comp.safety

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Real-time Safety Banner
        item {
            SafetyStatusBanner(
                status = safety.status,
                title = AppStrings.t(
                    lang,
                    "حالة السلامة API RP 7G: ${safety.status.name} (شد ${UnitConverter.fmt(safety.percentOfYield, 1)}% | عزم ${UnitConverter.fmt(safety.torqueUtilizationPercent, 1)}%)",
                    "API RP 7G Safety Status: ${safety.status.name} (Tension ${UnitConverter.fmt(safety.percentOfYield, 1)}% | Torque ${UnitConverter.fmt(safety.torqueUtilizationPercent, 1)}%)"
                ),
                detail = AppStrings.t(
                    lang,
                    "الشد الفعلي بأعلى وصلة = ${UnitConverter.fmtForce(safety.actualTopTensionKlb, units)} | أقصى عزم متبقٍ 90% عند الشد الحالي = ${UnitConverter.fmtTorque(safety.maxAllowableTorqueAtTension90FtLbs, units)}",
                    "Actual Top Tension = ${UnitConverter.fmtForce(safety.actualTopTensionKlb, units)} | Remaining Safe Torque @90% = ${UnitConverter.fmtTorque(safety.maxAllowableTorqueAtTension90FtLbs, units)}"
                )
            )
        }

        // Dedicated Standalone vs Combined Tension & Torque Matrix Card
        item {
            SectionCard(
                title = AppStrings.t(lang, "حدود الشد والتورك المسموحة (منفرداً ومجتمعاً — API RP 7G)", "Allowed Tension & Torque Limits (Standalone & Combined)"),
                subtitle = AppStrings.t(
                    lang,
                    "يقارن قدرة الأنبوب للشد وحده، والتورك وحده (جسم الأنبوب مقابل MUT)، وتأثير تطبيق الشد والتورك معاً",
                    "Shows pure axial tension alone, pure torque alone (Body vs. MUT), and bidirectional combined limits"
                )
            ) {
                Text(AppStrings.t(lang, "1. الحدود منفردة (كلٌّ على حدة):", "1. Standalone Limits (Applied Individually):"), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "الشد الصافي 85% / 90%", "Pure Tension 85%/90%"),
                        value = "${UnitConverter.fmt(UnitConverter.forceFromUs(safety.pureTensionLimit85Klb, units), 0)} / ${UnitConverter.fmtForce(safety.pureTensionLimit90Klb, units)}",
                        accent = FormulaPalette.VarBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "التورك الصافي (جسم / MUT)", "Pure Torque (Body / MUT)"),
                        value = "${UnitConverter.fmt(UnitConverter.torqueFromUs(safety.purePipeBodyTorqueFtLbs, units) / 1000.0, 1)}k / ${UnitConverter.fmt(UnitConverter.torqueFromUs(safety.toolJointMutFtLbs, units) / 1000.0, 1)}k ${UnitConverter.torqueUnit(units)}",
                        accent = FormulaPalette.VarPurple,
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(AppStrings.t(lang, "2. الحدود مجتمعة (عند تطبيق الشد والتورك معاً):", "2. Combined Limits (Tension + Torque Simultaneously):"), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "أقصى شد عند التورك المطبق (85%/90%)", "Max Tension @Torque (85%/90%)"),
                        value = "${UnitConverter.fmt(UnitConverter.forceFromUs(safety.combinedTensionLimit85Klb, units), 0)} / ${UnitConverter.fmtForce(safety.combinedTensionLimit90Klb, units)}",
                        accent = FormulaPalette.VarAmber,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "أقصى تورك عند الشد الحالي (85%/90%)", "Max Torque @Tension (85%/90%)"),
                        value = "${UnitConverter.fmt(UnitConverter.torqueFromUs(safety.maxAllowableTorqueAtTension85FtLbs, units) / 1000.0, 1)}k / ${UnitConverter.fmt(UnitConverter.torqueFromUs(safety.maxAllowableTorqueAtTension90FtLbs, units) / 1000.0, 1)}k ${UnitConverter.torqueUnit(units)}",
                        accent = FormulaPalette.VarCrimson,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "أقصى حمل خطاف آمن مع التورك (90%)", "Safe Hookload @Torque (90%)"),
                        value = UnitConverter.fmtForce(safety.combinedMaxHookloadAtTorqueKlb, units),
                        accent = FormulaPalette.VarTeal,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "أقصى حمل خطاف آمن بدون تورك (90%)", "Safe Hookload Pure (90%)"),
                        value = UnitConverter.fmtForce(safety.maxSafeHookload90Klb, units),
                        accent = FormulaPalette.SafeGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Sensitivity Band KPIs
        item {
            SectionCard(
                title = AppStrings.t(lang, "نتائج نقطة التحرر ونطاق الحساسية (Free Point Band)", "Free Point Sensitivity Band (Composite Hooke's Law)"),
                subtitle = AppStrings.t(
                    lang,
                    "المقطع المتوقع عنده الاستعصاء: ${fp.stuckSectionName}  |  معامل الخطية R² = ${UnitConverter.fmt(fp.rSquared, 4)}",
                    "Estimated Stuck Section: ${fp.stuckSectionName}  |  Linearity R² = ${UnitConverter.fmt(fp.rSquared, 4)}"
                )
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "بريميوم 80%", "Premium 80%"),
                        value = UnitConverter.fmtDepth(fp.freePointPremiumFt, units),
                        accent = FormulaPalette.VarCrimson,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "متوسط 90%", "Avg Used 90%"),
                        value = UnitConverter.fmtDepth(fp.freePointAverageUsedFt, units),
                        accent = FormulaPalette.VarAmber,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "جديد 100%", "New 100%"),
                        value = UnitConverter.fmtDepth(fp.freePointNewFt, units),
                        accent = FormulaPalette.VarBlue,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Automatic Jar / Casing Shoe / KOP Flags
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    fp.aboveJar?.let { above ->
                        FilterChip(
                            selected = true,
                            onClick = {},
                            label = {
                                Text(
                                    if (above) AppStrings.t(lang, "⚠ نقطة التحرر أعلى الـ Jar (الـ Jar عالق!)", "⚠ Free Point ABOVE Jar (Jar Stuck)")
                                    else AppStrings.t(lang, "✓ نقطة التحرر أسفل الـ Jar (الـ Jar حر)", "✓ Free Point BELOW Jar (Jar Free)")
                                )
                            }
                        )
                    }
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = {
                            Text(
                                if (fp.aboveCasingShoe) AppStrings.t(lang, "داخل التغليف (أعلى Shoe)", "Inside Casing (Above Shoe)")
                                else AppStrings.t(lang, "في الحفرة المفتوحة (أسفل Shoe)", "In Open Hole (Below Shoe)")
                            )
                        }
                    )
                    FilterChip(
                        selected = true,
                        onClick = {},
                        label = {
                            Text(
                                if (fp.aboveKopWindow) AppStrings.t(lang, "أعلى KOP / النافذة", "Above KOP / Window")
                                else AppStrings.t(lang, "أسفل KOP / النافذة", "Below KOP / Window")
                            )
                        }
                    )
                }

                if (fp.dragOffsetWarning) {
                    SafetyStatusBanner(
                        status = SafetyStatus.CAUTION,
                        title = AppStrings.t(lang, "تنبيه: احتكاك أو انحراف خطي في قراءات الشد", "Drag / Non-Linearity Detected in Stretch Readings"),
                        detail = AppStrings.t(
                            lang,
                            "معامل الخطية R²=${UnitConverter.fmt(fp.rSquared, 3)} أو تغيّر الميل بين القراءات — يرجى أخذ قراءة أعلى لتجاوز احتكاك الحفرة (Slack/Drag Offset).",
                            "R²=${UnitConverter.fmt(fp.rSquared, 3)} or slope shift detected — pull higher increment to overcome hole drag offset."
                        )
                    )
                }
            }
        }

        // Multi-Point Stretch Input Table
        item {
            SectionCard(
                title = AppStrings.t(lang, "قراءات اختبار الاستطالة متعدد النقاط (F / ΔL)", "Multi-Point Stretch Test Readings (Hookload / Stretch)")
            ) {
                fpIn.readings.forEachIndexed { idx, r ->
                    key(r.id) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NumericField(
                                label = "F${idx + 1}",
                                value = UnitConverter.forceFromUs(r.hookloadKlb, units),
                                unit = UnitConverter.forceUnit(units),
                                decimals = 1,
                                minValue = 0.0,
                                modifier = Modifier.weight(1f)
                            ) { newF ->
                                val klb = UnitConverter.forceToUs(newF, units)
                                viewModel.updateActiveWell { w ->
                                    w.copy(freePointInput = w.freePointInput.copy(
                                        readings = w.freePointInput.readings.map { item ->
                                            if (item.id == r.id) item.copy(hookloadKlb = klb) else item
                                        }
                                    ))
                                }
                            }
                            NumericField(
                                label = "L${idx + 1}",
                                value = UnitConverter.smallLenFromUs(r.stretchIn, units),
                                unit = UnitConverter.smallLenUnit(units),
                                decimals = 2,
                                minValue = 0.0,
                                modifier = Modifier.weight(1f)
                            ) { newL ->
                                val inch = UnitConverter.smallLenToUs(newL, units)
                                viewModel.updateActiveWell { w ->
                                    w.copy(freePointInput = w.freePointInput.copy(
                                        readings = w.freePointInput.readings.map { item ->
                                            if (item.id == r.id) item.copy(stretchIn = inch) else item
                                        }
                                    ))
                                }
                            }
                            IconButton(onClick = {
                                if (fpIn.readings.size > 2) {
                                    viewModel.updateActiveWell { w ->
                                        w.copy(freePointInput = w.freePointInput.copy(
                                            readings = w.freePointInput.readings.filterNot { it.id == r.id }
                                        ))
                                    }
                                }
                            }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
                OutlinedButton(onClick = {
                    val last = fpIn.readings.lastOrNull()
                    val nextF = (last?.hookloadKlb ?: 200.0) + 40.0
                    val nextL = (last?.stretchIn ?: 0.0) + 25.0
                    viewModel.updateActiveWell { w ->
                        w.copy(freePointInput = w.freePointInput.copy(
                            readings = w.freePointInput.readings + StretchReading("r_${UUID.randomUUID().toString().take(5)}", nextF, nextL)
                        ))
                    }
                }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(AppStrings.t(lang, "إضافة قراءة شد جديدة", "Add Stretch Point"))
                }

                // Surface Torque & MOP Limits
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField(
                        label = AppStrings.t(lang, "العزم السطحي المطبق", "Surface Torque"),
                        value = UnitConverter.torqueFromUs(fpIn.appliedSurfaceTorqueFtLbs, units),
                        unit = UnitConverter.torqueUnit(units),
                        decimals = 0,
                        modifier = Modifier.weight(1.2f)
                    ) { v ->
                        viewModel.updateActiveWell { w ->
                            w.copy(freePointInput = w.freePointInput.copy(appliedSurfaceTorqueFtLbs = UnitConverter.torqueToUs(v, units)))
                        }
                    }
                    NumericField(
                        label = "Warn %",
                        value = fpIn.warningMopPercent,
                        decimals = 0,
                        minValue = 50.0,
                        maxValue = 95.0,
                        modifier = Modifier.weight(0.9f)
                    ) { v ->
                        viewModel.updateActiveWell { w ->
                            w.copy(freePointInput = w.freePointInput.copy(warningMopPercent = v))
                        }
                    }
                    NumericField(
                        label = "Max %",
                        value = fpIn.maxMopPercent,
                        decimals = 0,
                        minValue = 60.0,
                        maxValue = 100.0,
                        modifier = Modifier.weight(0.9f)
                    ) { v ->
                        viewModel.updateActiveWell { w ->
                            w.copy(freePointInput = w.freePointInput.copy(maxMopPercent = v))
                        }
                    }
                }
            }
        }

        // Live Equation Panels (Free Point + API RP 7G Safety)
        item { LiveEquationPanel(sheet = fp.equationSheet, language = lang, initiallyExpanded = true) }
        item { LiveEquationPanel(sheet = safety.equationSheet, language = lang, initiallyExpanded = false) }

        // Interactive Charts
        item { StretchRegressionChart(input = fpIn, result = fp, unitSystem = units) }
        item { TensionTorqueEnvelopeChart(input = fpIn, safety = safety, unitSystem = units) }
    }
}

@Composable
private fun PillAndJarTab(state: MainUiState, viewModel: MainViewModel) {
    val lang = state.language
    val units = state.unitSystem
    val pIn = state.activeWell.pillAndJarInput
    val comp = state.computed ?: return
    val pill = comp.pill
    val jar = comp.jar

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Well Control Banner
        item {
            SafetyStatusBanner(
                status = pill.wellControlRisk,
                title = AppStrings.t(
                    lang,
                    "فحص التحكم في البئر (Well Control): ${pill.wellControlRisk.name}",
                    "Well Control Hydrostatic Check: ${pill.wellControlRisk.name}"
                ),
                detail = AppStrings.t(
                    lang,
                    "انخفاض الضغط ΔPh = ${UnitConverter.fmtPressure(pill.deltaHydrostaticPsi, units)} | هامش الأمان المتبقي فوق ضغط المسام = ${UnitConverter.fmtPressure(pill.overbalanceAfterPillPsi, units)}",
                    "Hydrostatic Drop ΔPh = ${UnitConverter.fmtPressure(pill.deltaHydrostaticPsi, units)} | Remaining Overbalance = ${UnitConverter.fmtPressure(pill.overbalanceAfterPillPsi, units)}"
                )
            )
        }

        pill.mudCompatibilityWarning?.let { warn ->
            item {
                SafetyStatusBanner(
                    status = SafetyStatus.CRITICAL,
                    title = AppStrings.t(lang, "تحذير توافق طين الحفر", "Mud Compatibility Alert"),
                    detail = warn.get(lang)
                )
            }
        }

        // Pill KPIs
        item {
            SectionCard(title = AppStrings.t(lang, "ملخص السائل المحرر والإزاحة (Spotting Pill)", "Spotting Pill & Displacement Summary")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "حجم الـ Pill الكلي", "Total Pill Vol"),
                        value = UnitConverter.fmtVolume(pill.totalPillVolumeBbl, units),
                        accent = FormulaPalette.VarTeal,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "ضربات الـ Pill", "Pill Strokes"),
                        value = "${pill.pillPumpStrokes} stk",
                        accent = FormulaPalette.VarBlue,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "حجم الإزاحة", "Displacement Vol"),
                        value = UnitConverter.fmtVolume(pill.displacementVolumeBbl, units),
                        accent = FormulaPalette.VarPurple,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "ضربات الإزاحة", "Disp. Strokes"),
                        value = "${pill.displacementStrokes} stk",
                        accent = FormulaPalette.VarAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Pill Parameters Editor
        item {
            SectionCard(title = AppStrings.t(lang, "مدخلات السائل المحرر والمضخة", "Spotting Pill & Pump Inputs")) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PillChemicalType.entries.forEach { pt ->
                        FilterChip(
                            selected = pIn.pillType == pt,
                            onClick = { viewModel.updateActiveWell { w -> w.copy(pillAndJarInput = w.pillAndJarInput.copy(pillType = pt)) } },
                            label = { Text(if (lang == AppLanguage.AR) pt.labelAr else pt.labelEn) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField(
                        label = AppStrings.t(lang, "كثافة السائل Pill MW", "Pill Density"),
                        value = UnitConverter.mudWeightFromUs(pIn.pillDensityPpg, units),
                        unit = UnitConverter.mudUnit(units),
                        decimals = 2,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { w -> w.copy(pillAndJarInput = w.pillAndJarInput.copy(pillDensityPpg = UnitConverter.mudWeightToUs(v, units))) }
                    }
                    NumericField(
                        label = AppStrings.t(lang, "اتساع الحفرة Washout", "Washout Excess"),
                        value = pIn.washoutExcessPercent,
                        unit = "%",
                        decimals = 0,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { w -> w.copy(pillAndJarInput = w.pillAndJarInput.copy(washoutExcessPercent = v.coerceIn(0.0, 150.0))) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField(
                        label = AppStrings.t(lang, "تغطية فوق الاستعصاء", "Cover Above BHA/FP"),
                        value = UnitConverter.depthFromUs(pIn.coverAboveStuckOrBhaFt, units),
                        unit = UnitConverter.depthUnit(units),
                        decimals = 0,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { w -> w.copy(pillAndJarInput = w.pillAndJarInput.copy(coverAboveStuckOrBhaFt = UnitConverter.depthToUs(v, units))) }
                    }
                    NumericField(
                        label = AppStrings.t(lang, "احتياطي داخل الأنبوب", "Pipe Reserve"),
                        value = UnitConverter.volumeFromUs(pIn.pipeReserveBbl, units),
                        unit = UnitConverter.volumeUnit(units),
                        decimals = 1,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { w -> w.copy(pillAndJarInput = w.pillAndJarInput.copy(pipeReserveBbl = UnitConverter.volumeToUs(v, units))) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val isSi = units == com.stuckpipe.pro.core.units.UnitSystem.METRIC_SI
                    val pumpDisplay = if (isSi) pIn.pumpOutputBblPerStroke * 158.9873 else pIn.pumpOutputBblPerStroke
                    NumericField(
                        label = AppStrings.t(lang, "إنتاجية المضخة", "Pump Output"),
                        value = pumpDisplay,
                        unit = if (isSi) "L/stk" else "bbl/stk",
                        decimals = if (isSi) 2 else 3,
                        minValue = if (isSi) 1.0 else 0.01,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        val bblPerStk = if (isSi) v / 158.9873 else v
                        viewModel.updateActiveWell { w -> w.copy(pillAndJarInput = w.pillAndJarInput.copy(pumpOutputBblPerStroke = bblPerStk.coerceAtLeast(0.01))) }
                    }
                    NumericField(
                        label = AppStrings.t(lang, "خطوط السطح", "Surface Lines"),
                        value = UnitConverter.volumeFromUs(pIn.surfaceLineVolumeBbl, units),
                        unit = UnitConverter.volumeUnit(units),
                        decimals = 1,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { w -> w.copy(pillAndJarInput = w.pillAndJarInput.copy(surfaceLineVolumeBbl = UnitConverter.volumeToUs(v, units))) }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(AppStrings.t(lang, "تغطية حتى نقطة التحرر Free Point المحسوبة", "Extend Pill Coverage to Calculated Free Point"))
                    Switch(
                        checked = pIn.coverToFreePoint,
                        onCheckedChange = { checked ->
                            viewModel.updateActiveWell { w -> w.copy(pillAndJarInput = w.pillAndJarInput.copy(coverToFreePoint = checked)) }
                        }
                    )
                }
            }
        }

        // Live Equations & Hydrostatic Chart
        item { LiveEquationPanel(sheet = pill.equationSheet, language = lang, initiallyExpanded = true) }
        item { HydrostaticProfileChart(pill = pill, unitSystem = units) }

        // Jar Firing Helper
        if (jar.jarFound) {
            item {
                SectionCard(
                    title = AppStrings.t(lang, "مساعد تشغيل مطرقة التحرير (Jar Firing Helper)", "Drilling Jar Firing & Cocking Advisor"),
                    subtitle = AppStrings.t(
                        lang,
                        "عمق الـ Jar: ${UnitConverter.fmtDepth(jar.jarTopMdFt, units)} | الوزن المغمور فوقه: ${UnitConverter.fmtForce(jar.buoyedWeightAboveJarKlb, units)} | الاحتكاك المقدر: ${UnitConverter.fmtForce(jar.estimatedDragKlb, units)}",
                        "Jar Depth: ${UnitConverter.fmtDepth(jar.jarTopMdFt, units)} | Buoyed Above: ${UnitConverter.fmtForce(jar.buoyedWeightAboveJarKlb, units)} | Drag: ${UnitConverter.fmtForce(jar.estimatedDragKlb, units)}"
                    )
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiTile(
                            label = AppStrings.t(lang, "الضرب لأعلى Fire UP", "HL Fire UP"),
                            value = UnitConverter.fmtForce(jar.surfaceHookloadToFireUpKlb, units),
                            accent = if (jar.exceedsMopWarning) FormulaPalette.DangerRed else FormulaPalette.VarBlue,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = AppStrings.t(lang, "تعمير بعد UP", "Reset / Cock"),
                            value = UnitConverter.fmtForce(jar.surfaceHookloadToCockUpKlb, units),
                            accent = FormulaPalette.VarTeal,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KpiTile(
                            label = AppStrings.t(lang, "الضرب لأسفل Fire DOWN", "HL Fire DOWN"),
                            value = UnitConverter.fmtForce(jar.surfaceHookloadToFireDownKlb, units),
                            accent = FormulaPalette.VarPurple,
                            modifier = Modifier.weight(1f)
                        )
                        KpiTile(
                            label = AppStrings.t(lang, "تعمير بعد DOWN", "Re-Cock"),
                            value = UnitConverter.fmtForce(jar.surfaceHookloadToCockDownKlb, units),
                            accent = FormulaPalette.VarAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            item { LiveEquationPanel(sheet = jar.equationSheet, language = lang, initiallyExpanded = false) }
        }
    }
}

@Composable
private fun BackOffTab(state: MainUiState, viewModel: MainViewModel) {
    val lang = state.language
    val units = state.unitSystem
    val boIn = state.activeWell.backOffInput
    val comp = state.computed ?: return
    val bo = comp.backOff

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (bo.exceedsSafeLht) {
            item {
                SafetyStatusBanner(
                    status = SafetyStatus.CRITICAL,
                    title = AppStrings.t(lang, "تحذير: العزم اليساري يتجاوز الحد الآمن (80% MUT)!", "CRITICAL: LHT Exceeds 80% of Weakest MUT Above Target!"),
                    detail = AppStrings.t(
                        lang,
                        "أضعف وصلة فوق الهدف: ${bo.weakestJointName} (MUT=${UnitConverter.fmtTorque(bo.weakestMakeUpTorqueAboveFtLbs, units)}). الحد الآمن = ${UnitConverter.fmtTorque(bo.maxSafeLeftHandTorqueFtLbs, units)}.",
                        "Weakest joint above target: ${bo.weakestJointName} (MUT=${UnitConverter.fmtTorque(bo.weakestMakeUpTorqueAboveFtLbs, units)}). Max Safe LHT = ${UnitConverter.fmtTorque(bo.maxSafeLeftHandTorqueFtLbs, units)}."
                    )
                )
            }
        }

        item {
            SectionCard(title = AppStrings.t(lang, "حاسبة الفك العكسي ونقطة التعادل (Module 4)", "Back-Off Neutral Point & Torsional Twist (Module 4)")) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "حمل نقطة التعادل (0 lbs)", "Neutral Point HL"),
                        value = UnitConverter.fmtForce(bo.neutralPointHookloadKlb, units),
                        accent = FormulaPalette.VarBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "لفات العزم اليساري", "LHT Twist Turns"),
                        value = "${UnitConverter.fmt(bo.twistTurns, 2)} rev",
                        accent = FormulaPalette.VarCrimson,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    KpiTile(
                        label = AppStrings.t(lang, "نطاق الحمل ± الاحتكاك", "Neutral ± Drag Window"),
                        value = "${UnitConverter.fmt(UnitConverter.forceFromUs(bo.neutralHookloadLowDragKlb, units), 1)}–${UnitConverter.fmt(UnitConverter.forceFromUs(bo.neutralHookloadHighDragKlb, units), 1)} ${UnitConverter.forceUnit(units)}",
                        accent = FormulaPalette.VarTeal,
                        modifier = Modifier.weight(1f)
                    )
                    KpiTile(
                        label = AppStrings.t(lang, "أقصى عزم يساري آمن", "Max Safe LHT (80% MUT)"),
                        value = UnitConverter.fmtTorque(bo.maxSafeLeftHandTorqueFtLbs, units),
                        accent = FormulaPalette.VarAmber,
                        modifier = Modifier.weight(1f)
                    )
                }

                NumericField(
                    label = AppStrings.t(lang, "عمق الوصلة المستهدفة للفك", "Target Back-Off Joint MD"),
                    value = UnitConverter.depthFromUs(boIn.targetBackOffMdFt, units),
                    unit = UnitConverter.depthUnit(units),
                    decimals = 0,
                    modifier = Modifier.fillMaxWidth()
                ) { v ->
                    viewModel.updateActiveWell { w -> w.copy(backOffInput = w.backOffInput.copy(targetBackOffMdFt = UnitConverter.depthToUs(v, units))) }
                }

                OutlinedButton(
                    onClick = viewModel::setBackOffTwoJointsAboveFreePoint,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(AppStrings.t(lang, "ضبط تلقائي: أعلى نقطة التحرر / FPIT بـ 2 Joint (~62 ft)", "Auto-Set: 2 Joints (~62 ft) Above Free Point / FPIT"))
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        AppStrings.t(lang, "حساب احتكاك الـ Back-Off تلقائياً من المسار (μ)", "Auto-Compute Back-Off Drag from Survey (μ)"),
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = boIn.useAutoDragFromWellbore,
                        onCheckedChange = { checked ->
                            viewModel.updateActiveWell { w -> w.copy(backOffInput = w.backOffInput.copy(useAutoDragFromWellbore = checked)) }
                        }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField(
                        label = AppStrings.t(lang, "العزم اليساري المطلوب LHT", "Desired LHT"),
                        value = UnitConverter.torqueFromUs(boIn.desiredLeftHandTorqueFtLbs, units),
                        unit = UnitConverter.torqueUnit(units),
                        decimals = 0,
                        minValue = 0.0,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { w -> w.copy(backOffInput = w.backOffInput.copy(desiredLeftHandTorqueFtLbs = UnitConverter.torqueToUs(v, units))) }
                    }
                    if (!boIn.useAutoDragFromWellbore) {
                        NumericField(
                            label = AppStrings.t(lang, "سماحية الاحتكاك اليدوية", "Manual Drag"),
                            value = UnitConverter.forceFromUs(boIn.dragAllowanceKlb, units),
                            unit = UnitConverter.forceUnit(units),
                            decimals = 1,
                            minValue = 0.0,
                            modifier = Modifier.weight(1f)
                        ) { v ->
                            viewModel.updateActiveWell { w -> w.copy(backOffInput = w.backOffInput.copy(dragAllowanceKlb = UnitConverter.forceToUs(v, units))) }
                        }
                    }
                }

                // Auto-calculated Left-Hand Torque Presets from Weakest MUT Above Target
                Text(
                    text = AppStrings.t(
                        lang,
                        "ضبط تلقائي للعزم اليساري (بناءً على أضعف وصلة فوق الهدف: ${bo.weakestJointName} — MUT ${UnitConverter.fmtTorque(bo.weakestMakeUpTorqueAboveFtLbs, units)}):",
                        "Auto-Set LHT from Weakest Connection Above Target (${bo.weakestJointName} — MUT ${UnitConverter.fmtTorque(bo.weakestMakeUpTorqueAboveFtLbs, units)}):"
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = kotlin.math.abs(boIn.desiredLeftHandTorqueFtLbs - bo.conservativeLht50FtLbs) < 250.0,
                        onClick = {
                            viewModel.updateActiveWell { w ->
                                w.copy(backOffInput = w.backOffInput.copy(desiredLeftHandTorqueFtLbs = bo.conservativeLht50FtLbs))
                            }
                        },
                        label = { Text("50% MUT (${UnitConverter.fmt(UnitConverter.torqueFromUs(bo.conservativeLht50FtLbs, units), 0)})") }
                    )
                    FilterChip(
                        selected = kotlin.math.abs(boIn.desiredLeftHandTorqueFtLbs - bo.recommendedLht65FtLbs) < 250.0,
                        onClick = {
                            viewModel.updateActiveWell { w ->
                                w.copy(backOffInput = w.backOffInput.copy(desiredLeftHandTorqueFtLbs = bo.recommendedLht65FtLbs))
                            }
                        },
                        label = {
                            Text(
                                AppStrings.t(
                                    lang,
                                    "65% موصى به (${UnitConverter.fmt(UnitConverter.torqueFromUs(bo.recommendedLht65FtLbs, units), 0)})",
                                    "65% Rec. (${UnitConverter.fmt(UnitConverter.torqueFromUs(bo.recommendedLht65FtLbs, units), 0)})"
                                )
                            )
                        }
                    )
                    FilterChip(
                        selected = kotlin.math.abs(boIn.desiredLeftHandTorqueFtLbs - bo.maxSafeLeftHandTorqueFtLbs) < 250.0,
                        onClick = {
                            viewModel.updateActiveWell { w ->
                                w.copy(backOffInput = w.backOffInput.copy(desiredLeftHandTorqueFtLbs = bo.maxSafeLeftHandTorqueFtLbs))
                            }
                        },
                        label = {
                            Text(
                                AppStrings.t(
                                    lang,
                                    "80% الحد الأقصى (${UnitConverter.fmt(UnitConverter.torqueFromUs(bo.maxSafeLeftHandTorqueFtLbs, units), 0)})",
                                    "80% Max (${UnitConverter.fmt(UnitConverter.torqueFromUs(bo.maxSafeLeftHandTorqueFtLbs, units), 0)})"
                                )
                            )
                        }
                    )
                }

                Text(
                    text = bo.alternativeCuttingAdvice.get(lang),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Live Equation Panel
        item { LiveEquationPanel(sheet = bo.equationSheet, language = lang, initiallyExpanded = true) }

        // String Shot Procedural Checklist
        item {
            SectionCard(
                title = AppStrings.t(lang, "قائمة التحقق الميدانية لـ String Shot Back-Off", "String Shot Back-Off Procedural Checklist")
            ) {
                BackOffEngine.stringShotChecklist.forEach { item ->
                    val checked = boIn.checklistStates[item.id] == true
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = { c ->
                                viewModel.updateActiveWell { w ->
                                    w.copy(backOffInput = w.backOffInput.copy(checklistStates = w.backOffInput.checklistStates + (item.id to c)))
                                }
                            }
                        )
                        Text(
                            text = item.title.get(lang),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = if (checked) FontWeight.Normal else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

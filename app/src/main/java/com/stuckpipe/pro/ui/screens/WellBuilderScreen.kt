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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.stuckpipe.pro.data.local.ApiCatalogSeed
import com.stuckpipe.pro.domain.model.MudType
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.SurveyStation
import com.stuckpipe.pro.domain.model.WearClass
import com.stuckpipe.pro.ui.components.KpiTile
import com.stuckpipe.pro.ui.components.NumericField
import com.stuckpipe.pro.ui.components.SectionCard
import com.stuckpipe.pro.ui.components.WellboreSchematicChart
import com.stuckpipe.pro.ui.viewmodel.MainUiState
import com.stuckpipe.pro.ui.viewmodel.MainViewModel
import java.util.UUID

@Composable
fun WellBuilderScreen(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val lang = state.language
    val units = state.unitSystem
    val well = state.activeWell
    val wb = well.wellbore
    val computed = state.computed

    var showNewWellDialog by remember { mutableStateOf(false) }
    var showAddSectionDialog by remember { mutableStateOf(false) }
    var showAddSurveyDialog by remember { mutableStateOf(false) }
    var showSaveBhaDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Well Case Selector (Pre-loaded 3 Field Scenarios + Custom)
        item {
            SectionCard(
                title = AppStrings.t(lang, "حالات الآبار المحفوظة (Offline)", "Saved Well Cases (Offline)"),
                subtitle = AppStrings.t(lang, "اختر بئراً أو أنشئ حالة جديدة — الحفظ التلقائي مفعل دائماً", "Switch wells or create a new case — auto-save & Undo/Redo active")
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.wellCases.forEach { c ->
                        FilterChip(
                            selected = c.id == well.id,
                            onClick = { viewModel.selectWell(c) },
                            label = { Text(c.name) }
                        )
                    }
                    OutlinedButton(onClick = { showNewWellDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(lang, "بئر جديد", "New Well"))
                    }
                }
            }
        }

        // 2. Wellbore Geometry & Mud System
        item {
            SectionCard(
                title = AppStrings.t(lang, "هندسة البئر ونظام الطين (Module 1)", "Wellbore Geometry & Mud System (Module 1)")
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField(
                        label = AppStrings.t(lang, "عمق الدقاق MD", "Bit Depth MD"),
                        value = UnitConverter.depthFromUs(wb.bitDepthMdFt, units),
                        unit = UnitConverter.depthUnit(units),
                        decimals = 0,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(bitDepthMdFt = UnitConverter.depthToUs(v, units))) }
                    }
                    NumericField(
                        label = AppStrings.t(lang, "حذاء التغليف Shoe", "Casing Shoe"),
                        value = UnitConverter.depthFromUs(wb.casingShoeMdFt, units),
                        unit = UnitConverter.depthUnit(units),
                        decimals = 0,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(casingShoeMdFt = UnitConverter.depthToUs(v, units))) }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField(
                        label = AppStrings.t(lang, "عمق KOP / النافذة", "KOP / Window MD"),
                        value = UnitConverter.depthFromUs(wb.kopOrWindowMdFt, units),
                        unit = UnitConverter.depthUnit(units),
                        decimals = 0,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(kopOrWindowMdFt = UnitConverter.depthToUs(v, units))) }
                    }
                    NumericField(
                        label = AppStrings.t(lang, "قطر الحفرة المفتوحة", "Open Hole Dia"),
                        value = UnitConverter.smallLenFromUs(wb.openHoleSizeIn, units),
                        unit = UnitConverter.smallLenUnit(units),
                        decimals = 3,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(openHoleSizeIn = UnitConverter.smallLenToUs(v, units))) }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField(
                        label = AppStrings.t(lang, "قطر التغليف الداخلي", "Casing ID"),
                        value = UnitConverter.smallLenFromUs(wb.casingIdIn, units),
                        unit = UnitConverter.smallLenUnit(units),
                        decimals = 3,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(casingIdIn = UnitConverter.smallLenToUs(v, units))) }
                    }
                    NumericField(
                        label = AppStrings.t(lang, "وزن الكتلة المتحركة", "Traveling Block"),
                        value = UnitConverter.forceFromUs(wb.travelingBlockWeightKlb, units),
                        unit = UnitConverter.forceUnit(units),
                        decimals = 1,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(travelingBlockWeightKlb = UnitConverter.forceToUs(v, units))) }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumericField(
                        label = AppStrings.t(lang, "كثافة الطين MW", "Mud Weight"),
                        value = UnitConverter.mudWeightFromUs(wb.mudWeightPpg, units),
                        unit = UnitConverter.mudUnit(units),
                        decimals = 2,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(mudWeightPpg = UnitConverter.mudWeightToUs(v, units))) }
                    }
                    NumericField(
                        label = AppStrings.t(lang, "ضغط المسام المكافئ", "Pore Pressure EMW"),
                        value = UnitConverter.mudWeightFromUs(wb.porePressurePpg, units),
                        unit = UnitConverter.mudUnit(units),
                        decimals = 2,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(porePressurePpg = UnitConverter.mudWeightToUs(v, units))) }
                    }
                }

                // Mud type selector
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MudType.entries.forEach { mt ->
                        FilterChip(
                            selected = wb.mudType == mt,
                            onClick = { viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(mudType = mt)) } },
                            label = { Text(mt.name) }
                        )
                    }
                }

                // Friction Factor & Drag Mode
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        AppStrings.t(lang, "تقدير الاحتكاك تلقائياً من معامل الاحتكاك (μ)", "Auto-estimate Hole Drag from Friction μ"),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = wb.useAutoDragFromMu,
                        onCheckedChange = { checked ->
                            viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(useAutoDragFromMu = checked)) }
                        }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (wb.useAutoDragFromMu) {
                        NumericField(
                            label = AppStrings.t(lang, "معامل الاحتكاك μ", "Friction Factor μ"),
                            value = wb.frictionFactorMu,
                            decimals = 2,
                            modifier = Modifier.weight(1f)
                        ) { v ->
                            viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(frictionFactorMu = v.coerceIn(0.05, 0.6))) }
                        }
                    } else {
                        NumericField(
                            label = AppStrings.t(lang, "احتكاك الحفرة اليدوي", "Manual Hole Drag"),
                            value = UnitConverter.forceFromUs(wb.manualHoleDragKlb, units),
                            unit = UnitConverter.forceUnit(units),
                            decimals = 1,
                            modifier = Modifier.weight(1f)
                        ) { v ->
                            viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(manualHoleDragKlb = UnitConverter.forceToUs(v, units))) }
                        }
                    }
                    KpiTile(
                        label = AppStrings.t(lang, "معامل الطفو BF", "Buoyancy Factor BF"),
                        value = UnitConverter.fmt(wb.buoyancyFactor, 4),
                        accent = FormulaPalette.VarTeal,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 3. Minimum Curvature Directional Survey Table
        item {
            SectionCard(
                title = AppStrings.t(lang, "المسح الاتجاهي (Minimum Curvature)", "Directional Survey (Minimum Curvature)"),
                subtitle = computed?.let {
                    val tdTvd = it.trajectory.lastOrNull()?.tvdFt ?: wb.bitDepthMdFt
                    AppStrings.t(
                        lang,
                        "العمق الرأسي TVD عند القاع: ${UnitConverter.fmtDepth(tdTvd, units)} | أقصى DLS: ${UnitConverter.fmt(it.maxDlsDegPer100Ft, 2)}°/100ft",
                        "Bottom TVD: ${UnitConverter.fmtDepth(tdTvd, units)} | Max DLS: ${UnitConverter.fmt(it.maxDlsDegPer100Ft, 2)}°/100ft"
                    )
                }
            ) {
                val traj = computed?.trajectory ?: emptyList()
                traj.forEach { pt ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "MD ${UnitConverter.fmtDepth(pt.mdFt, units)} → TVD ${UnitConverter.fmtDepth(pt.tvdFt, units)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "Inc ${UnitConverter.fmt(pt.inclinationDeg, 1)}° | Azm ${UnitConverter.fmt(pt.azimuthDeg, 0)}° | DLS ${UnitConverter.fmt(pt.dlsDegPer100Ft, 1)}°",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                OutlinedButton(onClick = { showAddSurveyDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(AppStrings.t(lang, "إضافة نقطة مسح MD/Inc/Azm", "Add Survey Station"))
                }
            }
        }

        // 4. Composite Drill String Builder (Bit to Surface)
        item {
            SectionCard(
                title = AppStrings.t(lang, "بناء عمود الحفر المركب (من الدقاق للسطح)", "Composite Drill String Builder (Bit → Surface)"),
                subtitle = AppStrings.t(lang, "خرائط الأعماق التلقائية From MD – To MD لكل مقطع", "Automatic depth mapping (From MD – To MD) across DP, HWDP, Jar & DC")
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = { showAddSectionDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(lang, "إضافة مقطع من API", "Add API Section"))
                    }
                    OutlinedButton(onClick = { showSaveBhaDialog = true }) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(lang, "حفظ كقالب BHA", "Save BHA Template"))
                    }
                }

                // Quick Apply BHA Templates
                if (state.bhaTemplates.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.bhaTemplates.forEach { tpl ->
                            FilterChip(
                                selected = false,
                                onClick = { viewModel.applyBhaTemplate(tpl) },
                                label = { Text("${AppStrings.t(lang, "تطبيق", "Apply")}: ${tpl.name}") }
                            )
                        }
                    }
                }

                computed?.mappedString?.forEach { ms ->
                    Surface(
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ms.section.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${UnitConverter.fmtDepth(ms.topMdFt, units)} – ${UnitConverter.fmtDepth(ms.bottomMdFt, units)}  |  OD ${ms.section.odIn}\" ID ${ms.section.idIn}\"  |  ${ms.section.nominalWeightPpf} ppf",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (well.drillString.size > 1) {
                                            viewModel.updateActiveWell { w ->
                                                w.copy(drillString = w.drillString.filterNot { it.id == ms.section.id })
                                            }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                NumericField(
                                    label = AppStrings.t(lang, "الطول", "Length"),
                                    value = UnitConverter.depthFromUs(ms.section.lengthFt, units),
                                    unit = UnitConverter.depthUnit(units),
                                    decimals = 0,
                                    modifier = Modifier.weight(1f)
                                ) { newLen ->
                                    val ft = UnitConverter.depthToUs(newLen, units).coerceAtLeast(10.0)
                                    viewModel.updateActiveWell { w ->
                                        w.copy(drillString = w.drillString.map { s ->
                                            if (s.id == ms.section.id) s.copy(lengthFt = ft) else s
                                        })
                                    }
                                }
                                FilterChip(
                                    selected = true,
                                    onClick = {
                                        val nextWear = when (ms.section.wearClass) {
                                            WearClass.NEW_100 -> WearClass.PREMIUM_80
                                            WearClass.PREMIUM_80 -> WearClass.CLASS_2_70
                                            else -> WearClass.NEW_100
                                        }
                                        viewModel.updateActiveWell { w ->
                                            w.copy(drillString = w.drillString.map { s ->
                                                if (s.id == ms.section.id) s.copy(wearClass = nextWear) else s
                                            })
                                        }
                                    },
                                    label = { Text(if (lang == AppLanguage.AR) ms.section.wearClass.labelAr else ms.section.wearClass.labelEn) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Live Interactive Wellbore Schematic
        if (computed != null) {
            item {
                WellboreSchematicChart(
                    wellbore = wb,
                    mappedString = computed.mappedString,
                    freePoint = computed.freePoint,
                    pill = computed.pill,
                    backOff = computed.backOff,
                    unitSystem = units
                )
            }
        }
    }

    // Dialog: New Well
    if (showNewWellDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewWellDialog = false },
            title = { Text(AppStrings.t(lang, "إنشاء حالة بئر جديدة", "Create New Well Case")) },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(AppStrings.t(lang, "اسم البئر / الحالة", "Well / Case Name")) },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.createNewWell(name)
                    showNewWellDialog = false
                }) { Text(AppStrings.t(lang, "إنشاء", "Create")) }
            },
            dismissButton = { TextButton(onClick = { showNewWellDialog = false }) { Text(AppStrings.t(lang, "إلغاء", "Cancel")) } }
        )
    }

    // Dialog: Add Survey Station
    if (showAddSurveyDialog) {
        var mdText by remember { mutableStateOf("10000") }
        var incText by remember { mutableStateOf("25.0") }
        var azmText by remember { mutableStateOf("120.0") }
        AlertDialog(
            onDismissRequest = { showAddSurveyDialog = false },
            title = { Text(AppStrings.t(lang, "إضافة نقطة مسح اتجاهي", "Add Survey Station")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(mdText, { mdText = it }, label = { Text("MD (${UnitConverter.depthUnit(units)})") })
                    OutlinedTextField(incText, { incText = it }, label = { Text("Inclination (°)") })
                    OutlinedTextField(azmText, { azmText = it }, label = { Text("Azimuth (°)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val md = UnitConverter.depthToUs(mdText.toDoubleOrNull() ?: 5000.0, units)
                    val inc = (incText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 120.0)
                    val azm = (azmText.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 360.0)
                    viewModel.updateActiveWell { w ->
                        w.copy(surveys = w.surveys + SurveyStation("sv_${UUID.randomUUID().toString().take(6)}", md, inc, azm))
                    }
                    showAddSurveyDialog = false
                }) { Text(AppStrings.t(lang, "إضافة", "Add")) }
            },
            dismissButton = { TextButton(onClick = { showAddSurveyDialog = false }) { Text(AppStrings.t(lang, "إلغاء", "Cancel")) } }
        )
    }

    // Dialog: Add Section from API Catalog
    if (showAddSectionDialog) {
        val selectable = state.tubularCatalog.filter {
            it.category in listOf(PipeCategory.DRILL_PIPE, PipeCategory.HWDP, PipeCategory.DRILL_COLLAR, PipeCategory.DRILLING_JAR)
        }
        var lengthText by remember { mutableStateOf("300") }
        AlertDialog(
            onDismissRequest = { showAddSectionDialog = false },
            title = { Text(AppStrings.t(lang, "اختر مقطعاً من كتالوج API", "Add Section from API Catalog")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = lengthText,
                        onValueChange = { lengthText = it },
                        label = { Text(AppStrings.t(lang, "طول المقطع (${UnitConverter.depthUnit(units)})", "Section Length (${UnitConverter.depthUnit(units)})")) }
                    )
                    LazyColumn(modifier = Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(selectable) { spec ->
                            Surface(
                                onClick = {
                                    val lenFt = UnitConverter.depthToUs(lengthText.toDoubleOrNull() ?: 300.0, units)
                                    viewModel.updateActiveWell { w ->
                                        val nextOrd = (w.drillString.maxOfOrNull { it.orderFromBit } ?: -1) + 1
                                        val sec = ApiCatalogSeed.toSection(spec, nextOrd, lenFt)
                                            .copy(id = "${spec.id}_${UUID.randomUUID().toString().take(5)}")
                                        w.copy(drillString = w.drillString + sec)
                                    }
                                    showAddSectionDialog = false
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(spec.name, style = MaterialTheme.typography.labelLarge)
                                    Text("OD ${spec.odIn}\" | ID ${spec.idIn}\" | ${spec.nominalWeightPpf} ppf | ${spec.toolJointType}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showAddSectionDialog = false }) { Text(AppStrings.t(lang, "إغلاق", "Close")) } }
        )
    }

    // Dialog: Save BHA Template
    if (showSaveBhaDialog) {
        var tplName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSaveBhaDialog = false },
            title = { Text(AppStrings.t(lang, "حفظ قالب BHA قابل لإعادة الاستخدام", "Save Reusable BHA Template")) },
            text = {
                OutlinedTextField(tplName, { tplName = it }, label = { Text(AppStrings.t(lang, "اسم القالب", "Template Name")) })
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.saveBhaTemplateFromCurrent(tplName)
                    showSaveBhaDialog = false
                }) { Text(AppStrings.t(lang, "حفظ", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showSaveBhaDialog = false }) { Text(AppStrings.t(lang, "إلغاء", "Cancel")) } }
        )
    }
}

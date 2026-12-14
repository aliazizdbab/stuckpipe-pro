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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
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
import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.MudType
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.SurveyStation
import com.stuckpipe.pro.domain.model.WearClass
import com.stuckpipe.pro.ui.components.KpiTile
import com.stuckpipe.pro.ui.components.NumericField
import com.stuckpipe.pro.ui.components.SectionCard
import com.stuckpipe.pro.ui.components.WeightIndicatorVerificationCard
import com.stuckpipe.pro.ui.components.WellboreSchematicChart
import com.stuckpipe.pro.ui.components.parseLocalizedDoubleOrNull
import com.stuckpipe.pro.ui.viewmodel.MainUiState
import com.stuckpipe.pro.ui.viewmodel.MainViewModel
import java.util.UUID
import kotlin.math.PI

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
    var showDeleteWellDialog by remember { mutableStateOf(false) }
    var showAddSectionDialog by remember { mutableStateOf(false) }
    var replacingSectionId by remember { mutableStateOf<String?>(null) }
    var editingSection by remember { mutableStateOf<DrillStringSection?>(null) }
    var showAddSurveyDialog by remember { mutableStateOf(false) }
    var editingSurvey by remember { mutableStateOf<SurveyStation?>(null) }
    var showSaveBhaDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Well Case Selector
        item {
            SectionCard(
                title = AppStrings.t(lang, "حالات الآبار المحفوظة (Offline)", "Saved Well Cases (Offline)"),
                subtitle = AppStrings.t(lang, "اختر بئراً أو أنشئ حالة جديدة — الحفظ التلقائي و Undo/Redo مفعلان", "Switch wells or create a new case — auto-save & Undo/Redo active")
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
                    if (state.wellCases.size > 1) {
                        IconButton(onClick = { showDeleteWellDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete Well", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }

        // Validation Sanity Banner if any issues exist
        if (computed != null && computed.validationIssues.isNotEmpty()) {
            item {
                Surface(
                    color = FormulaPalette.WarningAmber.copy(alpha = 0.14f),
                    border = BorderStroke(1.5.dp, FormulaPalette.WarningAmber),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                AppStrings.t(lang, "تنبيهات التحقق الهندسي (${computed.validationIssues.size})", "Engineering Sanity Alerts (${computed.validationIssues.size})"),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = FormulaPalette.WarningAmber
                            )
                            if (computed.validationIssues.any { it.autoFixable }) {
                                Button(onClick = viewModel::autoFixWellGeometry) {
                                    Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                                    Spacer(Modifier.width(4.dp))
                                    Text(AppStrings.t(lang, "ضبط تلقائي", "Auto-Fix"))
                                }
                            }
                        }
                        computed.validationIssues.forEach { issue ->
                            Text("• ${issue.message.get(lang)}", style = MaterialTheme.typography.bodySmall)
                        }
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
                        minValue = 50.0,
                        modifier = Modifier.weight(1f)
                    ) { v ->
                        viewModel.updateBitDepthSynced(UnitConverter.depthToUs(v, units))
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

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MudType.entries.forEach { mt ->
                        FilterChip(
                            selected = wb.mudType == mt,
                            onClick = { viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(mudType = mt)) } },
                            label = { Text(mt.name) }
                        )
                    }
                }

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
                            minValue = 0.05,
                            maxValue = 0.60,
                            modifier = Modifier.weight(1f)
                        ) { v ->
                            viewModel.updateActiveWell { it.copy(wellbore = it.wellbore.copy(frictionFactorMu = v)) }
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

        // 3. Minimum Curvature Survey Table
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
                val rawByMd = well.surveys.associateBy { it.mdFt }
                traj.forEach { pt ->
                    val matchingRaw = rawByMd[pt.mdFt]
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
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
                            if (matchingRaw != null) {
                                Row {
                                    IconButton(onClick = { editingSurvey = matchingRaw }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit Survey", tint = MaterialTheme.colorScheme.primary)
                                    }
                                    if (well.surveys.size > 1) {
                                        IconButton(onClick = { viewModel.deleteSurveyStation(matchingRaw.id) }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Delete Survey", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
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

        // 4. Full String Weight & Weight Indicator Verification Card
        if (computed != null) {
            item {
                WeightIndicatorVerificationCard(
                    summary = computed.stringWeight,
                    language = lang,
                    unitSystem = units,
                    showEquations = true,
                    onObservedHookloadChanged = { klb ->
                        viewModel.updateActiveWell { it.copy(observedRotatingHookloadKlb = klb) }
                    }
                )
            }
        }

        // 5. Full Composite Drill String & BHA Editor (Add w/ Search, Reorder, Edit, Replace, Templates)
        item {
            val totalStrLen = well.drillString.sumOf { it.lengthFt }
            SectionCard(
                title = AppStrings.t(lang, "محرر عمود الحفر والـ BHA الكامل (تعديل / استبدال / ترتيب)", "Full Composite Drill String & BHA Editor"),
                subtitle = AppStrings.t(
                    lang,
                    "إجمالي الطول: ${UnitConverter.fmtDepth(totalStrLen, units)} | عمق الدقاق: ${UnitConverter.fmtDepth(wb.bitDepthMdFt, units)} | (${well.drillString.size} مقاطع)",
                    "Total Length: ${UnitConverter.fmtDepth(totalStrLen, units)} | Bit MD: ${UnitConverter.fmtDepth(wb.bitDepthMdFt, units)} | (${well.drillString.size} sections)"
                )
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(onClick = { replacingSectionId = null; showAddSectionDialog = true }) {
                        Icon(Icons.Default.Search, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(lang, "بحث وإضافة قطعة BHA/DP", "Search & Add Piece"))
                    }
                    OutlinedButton(onClick = viewModel::autoFixWellGeometry) {
                        Icon(Icons.Default.AutoFixHigh, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(lang, "ضبط الطول مع عمق الدقاق", "Match Bit Depth"))
                    }
                    OutlinedButton(onClick = { showSaveBhaDialog = true }) {
                        Icon(Icons.Default.BookmarkAdd, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(lang, "حفظ كقالب BHA", "Save BHA Template"))
                    }
                }

                // Saved BHA Templates with Apply & Delete
                if (state.bhaTemplates.isNotEmpty()) {
                    Text(AppStrings.t(lang, "قوالب الـ BHA المحفوظة:", "Saved BHA Templates:"), style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.bhaTemplates.forEach { tpl ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                                ) {
                                    TextButton(onClick = { viewModel.applyBhaTemplate(tpl) }) {
                                        Text("${AppStrings.t(lang, "تطبيق", "Apply")}: ${tpl.name}", style = MaterialTheme.typography.labelMedium)
                                    }
                                    IconButton(onClick = { viewModel.deleteBhaTemplate(tpl.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete Template", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }

                // Sections ordered Surface → Bit
                computed?.mappedString?.forEachIndexed { idx, ms ->
                    val isTop = idx == 0
                    val isBottom = idx == computed.mappedString.lastIndex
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
                                        "${UnitConverter.fmtDepth(ms.topMdFt, units)} – ${UnitConverter.fmtDepth(ms.bottomMdFt, units)} | OD ${ms.section.odIn}\" ID ${ms.section.idIn}\" | ${ms.section.nominalWeightPpf} ppf | MUT ${UnitConverter.fmt(ms.section.makeUpTorqueFtLbs, 0)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    // Reorder Towards Surface (Up)
                                    IconButton(
                                        onClick = { viewModel.moveSectionTowardsSurface(ms.section.id) },
                                        enabled = !isTop
                                    ) {
                                        Icon(Icons.Default.ArrowUpward, contentDescription = "Move Up")
                                    }
                                    // Reorder Towards Bit (Down)
                                    IconButton(
                                        onClick = { viewModel.moveSectionTowardsBit(ms.section.id) },
                                        enabled = !isBottom
                                    ) {
                                        Icon(Icons.Default.ArrowDownward, contentDescription = "Move Down")
                                    }
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                NumericField(
                                    label = AppStrings.t(lang, "الطول", "Length"),
                                    value = UnitConverter.depthFromUs(ms.section.lengthFt, units),
                                    unit = UnitConverter.depthUnit(units),
                                    decimals = 1,
                                    modifier = Modifier.weight(1f)
                                ) { newLen ->
                                    val ft = UnitConverter.depthToUs(newLen, units).coerceAtLeast(0.5)
                                    viewModel.updateSection(ms.section.copy(lengthFt = ft))
                                }
                                IconButton(onClick = { editingSection = ms.section }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit Details", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = {
                                    replacingSectionId = ms.section.id
                                    showAddSectionDialog = true
                                }) {
                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Replace from Catalog", tint = MaterialTheme.colorScheme.secondary)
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

    // Dialog: Delete Well Confirmation
    if (showDeleteWellDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteWellDialog = false },
            title = { Text(AppStrings.t(lang, "حذف حالة البئر", "Delete Well Case")) },
            text = { Text(AppStrings.t(lang, "هل أنت متأكد من حذف «${well.name}»؟", "Are you sure you want to delete '${well.name}'?")) },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteWell(well.id)
                    showDeleteWellDialog = false
                }) { Text(AppStrings.t(lang, "حذف", "Delete")) }
            },
            dismissButton = { TextButton(onClick = { showDeleteWellDialog = false }) { Text(AppStrings.t(lang, "إلغاء", "Cancel")) } }
        )
    }

    // Dialog: Add or Edit Survey Station (Arabic & English numerals supported)
    if (showAddSurveyDialog || editingSurvey != null) {
        val existing = editingSurvey
        var mdText by remember(existing?.id) {
            mutableStateOf(UnitConverter.fmt(UnitConverter.depthFromUs(existing?.mdFt ?: 10000.0, units), 0))
        }
        var incText by remember(existing?.id) {
            mutableStateOf(UnitConverter.fmt(existing?.inclinationDeg ?: 25.0, 1))
        }
        var azmText by remember(existing?.id) {
            mutableStateOf(UnitConverter.fmt(existing?.azimuthDeg ?: 120.0, 1))
        }
        AlertDialog(
            onDismissRequest = { showAddSurveyDialog = false; editingSurvey = null },
            title = {
                Text(
                    if (existing != null) AppStrings.t(lang, "تعديل نقطة المسح الاتجاهي", "Edit Survey Station")
                    else AppStrings.t(lang, "إضافة نقطة مسح اتجاهي", "Add Survey Station")
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(mdText, { mdText = it }, label = { Text("MD (${UnitConverter.depthUnit(units)})") }, singleLine = true)
                    OutlinedTextField(incText, { incText = it }, label = { Text("Inclination (°)") }, singleLine = true)
                    OutlinedTextField(azmText, { azmText = it }, label = { Text("Azimuth (°)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val md = UnitConverter.depthToUs(mdText.parseLocalizedDoubleOrNull() ?: (existing?.mdFt ?: 5000.0), units).coerceAtLeast(0.0)
                    val inc = (incText.parseLocalizedDoubleOrNull() ?: (existing?.inclinationDeg ?: 0.0)).coerceIn(0.0, 120.0)
                    val azm = (azmText.parseLocalizedDoubleOrNull() ?: (existing?.azimuthDeg ?: 0.0)).coerceIn(0.0, 360.0)
                    if (existing != null) {
                        viewModel.updateSurveyStation(existing.copy(mdFt = md, inclinationDeg = inc, azimuthDeg = azm))
                    } else {
                        viewModel.updateActiveWell { w ->
                            w.copy(surveys = (w.surveys + SurveyStation("sv_${UUID.randomUUID().toString().take(6)}", md, inc, azm)).sortedBy { it.mdFt })
                        }
                    }
                    showAddSurveyDialog = false
                    editingSurvey = null
                }) { Text(AppStrings.t(lang, if (existing != null) "حفظ" else "إضافة", if (existing != null) "Save" else "Add")) }
            },
            dismissButton = { TextButton(onClick = { showAddSurveyDialog = false; editingSurvey = null }) { Text(AppStrings.t(lang, "إلغاء", "Cancel")) } }
        )
    }

    // Dialog: Smart Searchable Add / Replace Section Picker + Instant "Add Missing Pipe to DB"
    if (showAddSectionDialog) {
        var searchQuery by remember { mutableStateOf("") }
        var weightFilter by remember { mutableStateOf("") }
        var catFilter by remember { mutableStateOf<PipeCategory?>(null) }
        var sizeFilter by remember { mutableStateOf<String?>(null) }
        var lengthText by remember { mutableStateOf("300") }
        var showCreateMissingDialog by remember { mutableStateOf(false) }

        val bhaPool = state.tubularCatalog.filter { it.category != PipeCategory.CASING }
        val filtered = filterTubularCatalog(bhaPool, searchQuery, catFilter, sizeFilter, weightFilter)
        val quickSizes = listOf("3-1/2\"", "4-1/2\"", "4-3/4\"", "5\"", "5-1/2\"", "6-1/2\"", "8\"", "8-1/2\"")

        AlertDialog(
            onDismissRequest = { showAddSectionDialog = false; replacingSectionId = null },
            title = {
                Text(
                    if (replacingSectionId != null)
                        AppStrings.t(lang, "استبدال قطعة الـ BHA من قاعدة البيانات", "Replace BHA Piece from Database")
                    else
                        AppStrings.t(lang, "بحث وإضافة قطعة لعمود الحفر / BHA", "Search & Add Drill String / BHA Piece")
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            label = { Text(AppStrings.t(lang, "اسم / قطر / رتبة...", "Name / OD / Grade...")) },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = weightFilter,
                            onValueChange = { weightFilter = it },
                            label = { Text("ppf") },
                            singleLine = true,
                            modifier = Modifier.weight(0.6f)
                        )
                    }

                    if (replacingSectionId == null) {
                        OutlinedTextField(
                            value = lengthText,
                            onValueChange = { lengthText = it },
                            label = { Text(AppStrings.t(lang, "طول المقطع (${UnitConverter.depthUnit(units)})", "Section Length (${UnitConverter.depthUnit(units)})")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // Filter by Equipment Type
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(selected = catFilter == null, onClick = { catFilter = null }, label = { Text(AppStrings.t(lang, "الكل", "All")) })
                        listOf(PipeCategory.DRILL_PIPE, PipeCategory.HWDP, PipeCategory.DRILL_COLLAR, PipeCategory.DRILLING_JAR, PipeCategory.BHA_SUB, PipeCategory.BIT_HOLE).forEach { cat ->
                            FilterChip(
                                selected = catFilter == cat,
                                onClick = { catFilter = if (catFilter == cat) null else cat },
                                label = { Text(if (lang == AppLanguage.AR) cat.labelAr else cat.labelEn) }
                            )
                        }
                    }

                    // Filter by Diameter / Size (3-1/2", 5", etc.)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(selected = sizeFilter == null, onClick = { sizeFilter = null }, label = { Text(AppStrings.t(lang, "كل الأقطار", "All OD")) })
                        quickSizes.forEach { sz ->
                            FilterChip(
                                selected = sizeFilter == sz,
                                onClick = { sizeFilter = if (sizeFilter == sz) null else sz },
                                label = { Text(sz) }
                            )
                        }
                    }

                    // Results list
                    LazyColumn(modifier = Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filtered, key = { it.id }) { spec ->
                            Surface(
                                onClick = {
                                    val repId = replacingSectionId
                                    if (repId != null) {
                                        viewModel.replaceSectionWithSpec(repId, spec)
                                    } else {
                                        val lenFt = UnitConverter.depthToUs(lengthText.parseLocalizedDoubleOrNull() ?: 300.0, units).coerceAtLeast(1.0)
                                        viewModel.updateActiveWell { w ->
                                            val nextOrd = (w.drillString.maxOfOrNull { it.orderFromBit } ?: -1) + 1
                                            val sec = ApiCatalogSeed.toSection(spec, nextOrd, lenFt)
                                                .copy(id = "${spec.id}_${UUID.randomUUID().toString().take(5)}")
                                            w.copy(drillString = w.drillString + sec)
                                        }
                                    }
                                    showAddSectionDialog = false
                                    replacingSectionId = null
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(spec.name, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    Text(
                                        "OD ${spec.odIn}\" | ID ${spec.idIn}\" | ${spec.nominalWeightPpf} ppf | ${spec.toolJointType} | MUT ${UnitConverter.fmt(spec.makeUpTorqueFtLbs, 0)}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    // Always allow adding a missing pipe/tool right from the BHA Picker!
                    OutlinedButton(
                        onClick = { showCreateMissingDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(AppStrings.t(lang, "القطعة غير موجودة؟ أضفها للقاعدة وادرجها فوراً", "Not found? Add new pipe to DB & insert"))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showAddSectionDialog = false; replacingSectionId = null }) {
                    Text(AppStrings.t(lang, "إغلاق", "Close"))
                }
            }
        )

        if (showCreateMissingDialog) {
            CustomTubularDialog(
                language = lang,
                initialName = searchQuery.ifBlank { "5\" Custom Pipe" },
                onDismiss = { showCreateMissingDialog = false },
                onSave = { newSpec ->
                    viewModel.saveCustomTubular(newSpec)
                    val repId = replacingSectionId
                    if (repId != null) {
                        viewModel.replaceSectionWithSpec(repId, newSpec)
                    } else {
                        val lenFt = UnitConverter.depthToUs(lengthText.toDoubleOrNull() ?: 300.0, units).coerceAtLeast(1.0)
                        viewModel.updateActiveWell { w ->
                            val nextOrd = (w.drillString.maxOfOrNull { it.orderFromBit } ?: -1) + 1
                            val sec = ApiCatalogSeed.toSection(newSpec, nextOrd, lenFt)
                                .copy(id = "${newSpec.id}_${UUID.randomUUID().toString().take(5)}")
                            w.copy(drillString = w.drillString + sec)
                        }
                    }
                    showCreateMissingDialog = false
                    showAddSectionDialog = false
                    replacingSectionId = null
                }
            )
        }
    }

    // Dialog: Full BHA Section Details Editor (OD/ID/Weight/Joints×AvgLen/Wear/MUT/Jar specs)
    editingSection?.let { sec ->
        var name by remember(sec.id) { mutableStateOf(sec.name) }
        var lenText by remember(sec.id) { mutableStateOf(UnitConverter.fmt(sec.lengthFt, 1)) }
        var jointsText by remember(sec.id) { mutableStateOf(UnitConverter.fmt(sec.lengthFt / well.avgJointLengthFt.coerceAtLeast(1.0), 1)) }
        var odText by remember(sec.id) { mutableStateOf(UnitConverter.fmt(sec.odIn, 3)) }
        var idText by remember(sec.id) { mutableStateOf(UnitConverter.fmt(sec.idIn, 3)) }
        var wtText by remember(sec.id) { mutableStateOf(UnitConverter.fmt(sec.nominalWeightPpf, 2)) }
        var mutText by remember(sec.id) { mutableStateOf(UnitConverter.fmt(sec.makeUpTorqueFtLbs, 0)) }
        var wear by remember(sec.id) { mutableStateOf(sec.wearClass) }
        var jarUpText by remember(sec.id) { mutableStateOf(UnitConverter.fmt(sec.jarUpTripKlb, 0)) }
        var jarDnText by remember(sec.id) { mutableStateOf(UnitConverter.fmt(sec.jarDownTripKlb, 0)) }
        var jarRstText by remember(sec.id) { mutableStateOf(UnitConverter.fmt(sec.jarResetLoadKlb, 0)) }

        AlertDialog(
            onDismissRequest = { editingSection = null },
            title = { Text(AppStrings.t(lang, "تعديل مواصفات قطعة الـ BHA / الأنبوب", "Edit Drill String / BHA Section")) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(name, { name = it }, label = { Text(AppStrings.t(lang, "الاسم", "Name")) }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = lenText,
                            onValueChange = {
                                lenText = it
                                it.parseLocalizedDoubleOrNull()?.let { l ->
                                    jointsText = UnitConverter.fmt(l / well.avgJointLengthFt.coerceAtLeast(1.0), 1)
                                }
                            },
                            label = { Text("Length (ft)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = jointsText,
                            onValueChange = {
                                jointsText = it
                                it.parseLocalizedDoubleOrNull()?.let { jts ->
                                    lenText = UnitConverter.fmt(jts * well.avgJointLengthFt, 1)
                                }
                            },
                            label = { Text("Joints (×${UnitConverter.fmt(well.avgJointLengthFt, 0)}ft)") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(odText, { odText = it }, label = { Text("OD (in)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(idText, { idText = it }, label = { Text("ID (in)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(wtText, { wtText = it }, label = { Text("Weight (ppf)") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(mutText, { mutText = it }, label = { Text("MUT (ft-lbs)") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(WearClass.NEW_100, WearClass.PREMIUM_80, WearClass.CLASS_2_70).forEach { wc ->
                            FilterChip(
                                selected = wear == wc,
                                onClick = { wear = wc },
                                label = { Text(if (lang == AppLanguage.AR) wc.labelAr else wc.labelEn) }
                            )
                        }
                    }
                    if (sec.category == PipeCategory.DRILLING_JAR) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(jarUpText, { jarUpText = it }, label = { Text("Up klb") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(jarDnText, { jarDnText = it }, label = { Text("Dn klb") }, modifier = Modifier.weight(1f), singleLine = true)
                            OutlinedTextField(jarRstText, { jarRstText = it }, label = { Text("Rst klb") }, modifier = Modifier.weight(1f), singleLine = true)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val odVal = (odText.parseLocalizedDoubleOrNull() ?: sec.odIn).coerceAtLeast(0.5)
                    val idVal = (idText.parseLocalizedDoubleOrNull() ?: sec.idIn).coerceIn(0.1, odVal - 0.1)
                    val wall = (odVal - idVal) / 2.0
                    val aNew = (PI / 4.0) * (odVal * odVal - idVal * idVal)
                    val odPrem = idVal + 2.0 * wall * 0.80
                    val aPrem = (PI / 4.0) * (odPrem * odPrem - idVal * idVal)
                    val odC2 = idVal + 2.0 * wall * 0.70
                    val aC2 = (PI / 4.0) * (odC2 * odC2 - idVal * idVal)
                    viewModel.updateSection(
                        sec.copy(
                            name = name.ifBlank { sec.name },
                            lengthFt = (lenText.parseLocalizedDoubleOrNull() ?: sec.lengthFt).coerceAtLeast(0.5),
                            odIn = odVal,
                            idIn = idVal,
                            nominalWeightPpf = (wtText.parseLocalizedDoubleOrNull() ?: sec.nominalWeightPpf).coerceAtLeast(0.0),
                            makeUpTorqueFtLbs = (mutText.parseLocalizedDoubleOrNull() ?: sec.makeUpTorqueFtLbs).coerceAtLeast(0.0),
                            wearClass = wear,
                            areaNewSqIn = aNew,
                            areaPremiumSqIn = aPrem,
                            areaClass2SqIn = aC2,
                            tensilePremiumLbs = aPrem * sec.minYieldPsi,
                            jarUpTripKlb = jarUpText.parseLocalizedDoubleOrNull() ?: sec.jarUpTripKlb,
                            jarDownTripKlb = jarDnText.parseLocalizedDoubleOrNull() ?: sec.jarDownTripKlb,
                            jarResetLoadKlb = jarRstText.parseLocalizedDoubleOrNull() ?: sec.jarResetLoadKlb
                        )
                    )
                    editingSection = null
                }) { Text(AppStrings.t(lang, "حفظ التعديلات", "Save Changes")) }
            },
            dismissButton = { TextButton(onClick = { editingSection = null }) { Text(AppStrings.t(lang, "إلغاء", "Cancel")) } }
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

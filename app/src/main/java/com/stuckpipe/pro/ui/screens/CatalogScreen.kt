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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.stuckpipe.pro.core.units.UnitConverter
import com.stuckpipe.pro.domain.model.PipeCategory
import com.stuckpipe.pro.domain.model.TubularSpec
import com.stuckpipe.pro.ui.components.parseLocalizedDoubleOrNull
import com.stuckpipe.pro.ui.viewmodel.MainUiState
import com.stuckpipe.pro.ui.viewmodel.MainViewModel
import java.util.UUID
import kotlin.math.PI

/**
 * Shared smart filter helper used by both CatalogScreen and BHA Add/Replace Picker:
 * Filters by free-text query (name, grade, tool joint, size, numeric weight), category, OD size, and weight.
 */
fun filterTubularCatalog(
    catalog: List<TubularSpec>,
    query: String,
    category: PipeCategory?,
    sizeFilter: String?,
    weightQuery: String
): List<TubularSpec> {
    val q = query.trim()
    val wq = weightQuery.trim()
    return catalog.filter { spec ->
        val catOk = category == null || spec.category == category
        val sizeOk = sizeFilter == null || spec.sizeLabel == sizeFilter ||
            spec.odIn.toString().startsWith(sizeFilter.replace("\"", ""))
        val wtOk = wq.isBlank() ||
            UnitConverter.fmt(spec.nominalWeightPpf, 2).contains(wq, ignoreCase = true) ||
            spec.nominalWeightPpf.toString().contains(wq, ignoreCase = true)
        val qOk = q.isBlank() ||
            spec.name.contains(q, ignoreCase = true) ||
            spec.grade.contains(q, ignoreCase = true) ||
            spec.toolJointType.contains(q, ignoreCase = true) ||
            spec.sizeLabel.contains(q, ignoreCase = true) ||
            spec.odIn.toString().contains(q, ignoreCase = true) ||
            spec.nominalWeightPpf.toString().contains(q, ignoreCase = true)
        catOk && sizeOk && wtOk && qOk
    }
}

@Composable
fun CatalogScreen(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val lang = state.language
    var query by remember { mutableStateOf("") }
    var weightQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<PipeCategory?>(null) }
    var selectedSize by remember { mutableStateOf<String?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val quickSizes = listOf("3-1/2\"", "4-1/2\"", "4-3/4\"", "5\"", "5-1/2\"", "6-1/2\"", "8\"", "8-1/2\"")
    val filtered = filterTubularCatalog(state.tubularCatalog, query, selectedCategory, selectedSize, weightQuery)

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    label = { Text(AppStrings.t(lang, "ابحث بالاسم / القطر / الرتبة / NC...", "Search name, OD, grade, NC...")) },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = weightQuery,
                    onValueChange = { weightQuery = it },
                    label = { Text(AppStrings.t(lang, "الوزن ppf", "Wt ppf")) },
                    singleLine = true,
                    modifier = Modifier.weight(0.75f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    AppStrings.t(lang, "النتائج: ${filtered.size} من ${state.tubularCatalog.size}", "Showing ${filtered.size} of ${state.tubularCatalog.size} items"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = { showCustomDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(AppStrings.t(lang, "إضافة ماسورة/أداة جديدة", "Add Missing Pipe/Tool"))
                }
            }

            // Category filter row
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text(AppStrings.t(lang, "كل الأنواع", "All Types")) }
                )
                PipeCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(if (lang == AppLanguage.AR) cat.labelAr else cat.labelEn) }
                    )
                }
            }

            // Quick OD / Size filter row (3-1/2", 5", etc.)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedSize == null,
                    onClick = { selectedSize = null },
                    label = { Text(AppStrings.t(lang, "كل المقاسات", "All Sizes")) }
                )
                quickSizes.forEach { sz ->
                    FilterChip(
                        selected = selectedSize == sz,
                        onClick = { selectedSize = if (selectedSize == sz) null else sz },
                        label = { Text(sz) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (filtered.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                AppStrings.t(lang, "لم يتم العثور على هذه الماسورة في القاعدة — يمكنك إضافتها فوراً!", "Pipe/tool not found in catalog — add it right now!"),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(onClick = { showCustomDialog = true }) {
                                Icon(Icons.Default.Add, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(AppStrings.t(lang, "إضافة إلى قاعدة البيانات", "Add to Database"))
                            }
                        }
                    }
                }
            }

            items(filtered, key = { it.id }) { spec ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = spec.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            if (spec.isCustom) {
                                IconButton(onClick = { viewModel.deleteCustomTubular(spec.id) }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                        Text(
                            text = "OD: ${UnitConverter.fmt(spec.odIn, 3)}\"  |  ID: ${UnitConverter.fmt(spec.idIn, 3)}\"  |  Wall: ${UnitConverter.fmt(spec.wallThicknessIn, 3)}\"  |  Wt: ${UnitConverter.fmt(spec.nominalWeightPpf, 2)} ppf  |  Grade: ${spec.grade}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (spec.category == PipeCategory.DRILL_PIPE || spec.category == PipeCategory.HWDP) {
                            Text(
                                text = "Area (New/Prem/C2): ${UnitConverter.fmt(spec.areaNewSqIn, 2)} / ${UnitConverter.fmt(spec.areaPremiumSqIn, 2)} / ${UnitConverter.fmt(spec.areaClass2SqIn, 2)} in²",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "Pt Prem: ${UnitConverter.fmt(spec.tensilePremiumLbs / 1000.0, 1)} klb  |  Q Prem: ${UnitConverter.fmt(spec.torsionalPremiumFtLbs, 0)} ft-lbs  |  TJ: ${spec.toolJointType} (MUT ${UnitConverter.fmt(spec.makeUpTorqueFtLbs, 0)} ft-lbs)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (spec.category == PipeCategory.DRILLING_JAR) {
                            Text(
                                text = "Type: ${spec.jarType}  |  Up Trip: ${spec.jarUpTripKlb} klb  |  Down Trip: ${spec.jarDownTripKlb} klb  |  Reset: ${spec.jarResetLoadKlb} klb",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                        if (spec.category == PipeCategory.CASING) {
                            Text(
                                text = "Drift ID: ${UnitConverter.fmt(spec.driftIdIn, 3)}\"  |  Internal Cap: ${UnitConverter.fmt(spec.internalCapBblPerFt, 5)} bbl/ft",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = "Cap: ${UnitConverter.fmt(spec.internalCapBblPerFt, 5)} bbl/ft  |  Disp (Closed/Open): ${UnitConverter.fmt(spec.closedEndDispBblPerFt, 5)} / ${UnitConverter.fmt(spec.openEndDispBblPerFt, 5)} bbl/ft",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        CustomTubularDialog(
            language = lang,
            initialName = query.ifBlank { "5\" Custom S-135 DP" },
            onDismiss = { showCustomDialog = false },
            onSave = { spec ->
                viewModel.saveCustomTubular(spec)
                showCustomDialog = false
            }
        )
    }
}

@Composable
fun CustomTubularDialog(
    language: AppLanguage,
    initialName: String = "5\" Custom S-135 DP",
    onDismiss: () -> Unit,
    onSave: (TubularSpec) -> Unit
) {
    var category by remember { mutableStateOf(PipeCategory.DRILL_PIPE) }
    var name by remember { mutableStateOf(initialName) }
    var sizeLabel by remember { mutableStateOf("5\"") }
    var od by remember { mutableStateOf("5.000") }
    var id by remember { mutableStateOf("4.214") }
    var wt by remember { mutableStateOf("20.5") }
    var grade by remember { mutableStateOf("S-135") }
    var yieldPsi by remember { mutableStateOf("135000") }
    var mut by remember { mutableStateOf("31000") }
    var tj by remember { mutableStateOf("NC50") }
    var jarUp by remember { mutableStateOf("115") }
    var jarDown by remember { mutableStateOf("65") }
    var jarReset by remember { mutableStateOf("18") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(AppStrings.t(language, "إضافة ماسورة / أداة جديدة لقاعدة البيانات", "Add Missing Pipe / BHA Tool to Database")) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PipeCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(if (language == AppLanguage.AR) cat.labelAr else cat.labelEn) }
                        )
                    }
                }
                OutlinedTextField(name, { name = it }, label = { Text(AppStrings.t(language, "الاسم الكامل", "Full Name")) }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(sizeLabel, { sizeLabel = it }, label = { Text("Size (e.g. 5\")") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(tj, { tj = it }, label = { Text("Tool Joint") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(od, { od = it }, label = { Text("OD (in)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(id, { id = it }, label = { Text("ID (in)") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(wt, { wt = it }, label = { Text("Wt (ppf)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(grade, { grade = it }, label = { Text("Grade") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(yieldPsi, { yieldPsi = it }, label = { Text("Yield (psi)") }, modifier = Modifier.weight(1f), singleLine = true)
                    OutlinedTextField(mut, { mut = it }, label = { Text("MUT (ft-lbs)") }, modifier = Modifier.weight(1f), singleLine = true)
                }
                if (category == PipeCategory.DRILLING_JAR) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(jarUp, { jarUp = it }, label = { Text("Up klb") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(jarDown, { jarDown = it }, label = { Text("Dn klb") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(jarReset, { jarReset = it }, label = { Text("Rst klb") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val odVal = (od.parseLocalizedDoubleOrNull() ?: 5.0).coerceAtLeast(0.5)
                val idVal = (id.parseLocalizedDoubleOrNull() ?: 4.2).coerceIn(0.1, odVal - 0.1)
                val wtVal = (wt.parseLocalizedDoubleOrNull() ?: 19.5).coerceAtLeast(0.0)
                val yVal = (yieldPsi.parseLocalizedDoubleOrNull() ?: 135_000.0).coerceAtLeast(30_000.0)
                val mutVal = (mut.parseLocalizedDoubleOrNull() ?: 29_000.0).coerceAtLeast(0.0)
                val wall = ((odVal - idVal) / 2.0).coerceAtLeast(0.05)
                val aNew = (PI / 4.0) * (odVal * odVal - idVal * idVal)
                val odPrem = idVal + 2.0 * wall * 0.80
                val aPrem = (PI / 4.0) * (odPrem * odPrem - idVal * idVal)
                val odC2 = idVal + 2.0 * wall * 0.70
                val aC2 = (PI / 4.0) * (odC2 * odC2 - idVal * idVal)
                val jPrem = (PI / 32.0) * (odPrem * odPrem * odPrem * odPrem - idVal * idVal * idVal * idVal)
                val qPrem = 0.096167 * (jPrem / odPrem) * yVal
                val cap = (idVal * idVal) / 1029.4
                val disp = (odVal * odVal) / 1029.4

                onSave(
                    TubularSpec(
                        id = "custom_${UUID.randomUUID().toString().take(8)}",
                        category = category,
                        name = name.ifBlank { "$sizeLabel Custom" },
                        sizeLabel = sizeLabel.ifBlank { "${odVal}\"" },
                        nominalWeightPpf = wtVal,
                        grade = grade.ifBlank { "S-135" },
                        minYieldPsi = yVal,
                        odIn = odVal,
                        idIn = idVal,
                        wallThicknessIn = wall,
                        areaNewSqIn = aNew,
                        areaPremiumSqIn = aPrem,
                        areaClass2SqIn = aC2,
                        tensileNewLbs = aNew * yVal,
                        tensilePremiumLbs = aPrem * yVal,
                        tensileClass2Lbs = aC2 * yVal,
                        torsionalNewFtLbs = qPrem * 1.2,
                        torsionalPremiumFtLbs = qPrem,
                        internalCapBblPerFt = cap,
                        closedEndDispBblPerFt = disp,
                        openEndDispBblPerFt = (disp - cap).coerceAtLeast(0.0),
                        toolJointType = tj,
                        makeUpTorqueFtLbs = mutVal,
                        jarUpTripKlb = if (category == PipeCategory.DRILLING_JAR) jarUp.parseLocalizedDoubleOrNull() ?: 115.0 else 0.0,
                        jarDownTripKlb = if (category == PipeCategory.DRILLING_JAR) jarDown.parseLocalizedDoubleOrNull() ?: 65.0 else 0.0,
                        jarResetLoadKlb = if (category == PipeCategory.DRILLING_JAR) jarReset.parseLocalizedDoubleOrNull() ?: 18.0 else 0.0,
                        jarType = if (category == PipeCategory.DRILLING_JAR) "Custom" else "",
                        isCustom = true
                    )
                )
            }) { Text(AppStrings.t(language, "حفظ في القاعدة", "Save to DB")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(AppStrings.t(language, "إلغاء", "Cancel")) } }
    )
}

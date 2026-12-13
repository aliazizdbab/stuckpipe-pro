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
import com.stuckpipe.pro.ui.viewmodel.MainUiState
import com.stuckpipe.pro.ui.viewmodel.MainViewModel
import java.util.UUID
import kotlin.math.PI

@Composable
fun CatalogScreen(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val lang = state.language
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<PipeCategory?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }

    val filtered = state.tubularCatalog.filter { spec ->
        val catOk = selectedCategory == null || spec.category == selectedCategory
        val qOk = query.isBlank() ||
            spec.name.contains(query, ignoreCase = true) ||
            spec.grade.contains(query, ignoreCase = true) ||
            spec.toolJointType.contains(query, ignoreCase = true) ||
            spec.sizeLabel.contains(query, ignoreCase = true)
        catOk && qOk
    }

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
                    label = { Text(AppStrings.t(lang, "ابحث بالمقاس أو الرتبة أو NC...", "Search size, grade, NC...")) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = { showCustomDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text(AppStrings.t(lang, "مخصص", "Custom"))
                }
            }

            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text(AppStrings.t(lang, "الكل (${state.tubularCatalog.size})", "All (${state.tubularCatalog.size})")) }
                )
                PipeCategory.entries.filter { it != PipeCategory.BHA_SUB }.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(if (lang == AppLanguage.AR) cat.labelAr else cat.labelEn) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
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
                                color = MaterialTheme.colorScheme.primary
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
        var name by remember { mutableStateOf("5-1/2\" Custom S-135 DP") }
        var od by remember { mutableStateOf("5.500") }
        var id by remember { mutableStateOf("4.670") }
        var wt by remember { mutableStateOf("24.7") }
        var grade by remember { mutableStateOf("S-135") }
        var yieldPsi by remember { mutableStateOf("135000") }
        var mut by remember { mutableStateOf("38000") }
        var tj by remember { mutableStateOf("XT57") }

        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text(AppStrings.t(lang, "إضافة أنبوب مخصص (Non-API)", "Add Custom Non-API Tubular")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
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
                    OutlinedTextField(tj, { tj = it }, label = { Text("Tool Joint Type") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val odVal = od.toDoubleOrNull() ?: 5.0
                    val idVal = id.toDoubleOrNull() ?: 4.276
                    val wtVal = wt.toDoubleOrNull() ?: 19.5
                    val yVal = yieldPsi.toDoubleOrNull() ?: 135_000.0
                    val mutVal = mut.toDoubleOrNull() ?: 29_000.0
                    val wall = ((odVal - idVal) / 2.0).coerceAtLeast(0.1)
                    val aNew = (PI / 4.0) * (odVal * odVal - idVal * idVal)
                    val odPrem = idVal + 2.0 * wall * 0.80
                    val aPrem = (PI / 4.0) * (odPrem * odPrem - idVal * idVal)
                    val odC2 = idVal + 2.0 * wall * 0.70
                    val aC2 = (PI / 4.0) * (odC2 * odC2 - idVal * idVal)
                    val jPrem = (PI / 32.0) * (odPrem * odPrem * odPrem * odPrem - idVal * idVal * idVal * idVal)
                    val qPrem = 0.096167 * (jPrem / odPrem) * yVal
                    val cap = (idVal * idVal) / 1029.4
                    val disp = (odVal * odVal) / 1029.4

                    viewModel.saveCustomTubular(
                        TubularSpec(
                            id = "custom_${UUID.randomUUID().toString().take(8)}",
                            category = PipeCategory.DRILL_PIPE,
                            name = name,
                            sizeLabel = "${odVal}\"",
                            nominalWeightPpf = wtVal,
                            grade = grade,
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
                            openEndDispBblPerFt = disp - cap,
                            toolJointType = tj,
                            makeUpTorqueFtLbs = mutVal,
                            isCustom = true
                        )
                    )
                    showCustomDialog = false
                }) { Text(AppStrings.t(lang, "حفظ", "Save")) }
            },
            dismissButton = { TextButton(onClick = { showCustomDialog = false }) { Text(AppStrings.t(lang, "إلغاء", "Cancel")) } }
        )
    }
}

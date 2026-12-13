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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.stuckpipe.pro.BuildConfig
import com.stuckpipe.pro.core.i18n.AppLanguage
import com.stuckpipe.pro.core.i18n.AppStrings
import com.stuckpipe.pro.core.i18n.ReportLanguageMode
import com.stuckpipe.pro.core.theme.FormulaPalette
import com.stuckpipe.pro.domain.model.CirculationStatus
import com.stuckpipe.pro.domain.model.FormationType
import com.stuckpipe.pro.domain.model.LastOperation
import com.stuckpipe.pro.domain.model.RotationStatus
import com.stuckpipe.pro.ui.components.SectionCard
import com.stuckpipe.pro.ui.viewmodel.MainUiState
import com.stuckpipe.pro.ui.viewmodel.MainViewModel

@Composable
fun DiagnosticsReportScreen(
    state: MainUiState,
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val lang = state.language
    val well = state.activeWell
    val dIn = well.diagnosticInput
    val meta = well.metadata
    val comp = state.computed

    var showImportDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Stuck Pipe Diagnostic Inputs
        item {
            SectionCard(
                title = AppStrings.t(lang, "محرك تشخيص سبب الاستعصاء (Module 3)", "Stuck Pipe Diagnostic Engine (Module 3)"),
                subtitle = AppStrings.t(lang, "أدخل مؤشرات الحفارة لترتيب الأسباب المحتملة وخطة الاستجابة", "Enter rig-floor symptoms to rank probable sticking mechanisms")
            ) {
                Text(AppStrings.t(lang, "حالة دوران الطين (Circulation):", "Circulation Status:"), style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CirculationStatus.entries.forEach { cs ->
                        FilterChip(
                            selected = dIn.circulation == cs,
                            onClick = { viewModel.updateActiveWell { it.copy(diagnosticInput = it.diagnosticInput.copy(circulation = cs)) } },
                            label = { Text(if (lang == AppLanguage.AR) cs.labelAr else cs.labelEn) }
                        )
                    }
                }

                Text(AppStrings.t(lang, "حالة الدوران والعزم (Rotation/Torque):", "Rotation / Torque:"), style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RotationStatus.entries.forEach { rs ->
                        FilterChip(
                            selected = dIn.rotation == rs,
                            onClick = { viewModel.updateActiveWell { it.copy(diagnosticInput = it.diagnosticInput.copy(rotation = rs)) } },
                            label = { Text(if (lang == AppLanguage.AR) rs.labelAr else rs.labelEn) }
                        )
                    }
                }

                Text(AppStrings.t(lang, "آخر عملية قبل الاستعصاء:", "Last Operation Before Sticking:"), style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    LastOperation.entries.forEach { op ->
                        FilterChip(
                            selected = dIn.lastOperation == op,
                            onClick = { viewModel.updateActiveWell { it.copy(diagnosticInput = it.diagnosticInput.copy(lastOperation = op)) } },
                            label = { Text(if (lang == AppLanguage.AR) op.labelAr else op.labelEn) }
                        )
                    }
                }

                Text(AppStrings.t(lang, "نوع التكوين الصخري:", "Formation Type:"), style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FormationType.entries.forEach { fm ->
                        FilterChip(
                            selected = dIn.formation == fm,
                            onClick = { viewModel.updateActiveWell { it.copy(diagnosticInput = it.diagnosticInput.copy(formation = fm)) } },
                            label = { Text(if (lang == AppLanguage.AR) fm.labelAr else fm.labelEn) }
                        )
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(AppStrings.t(lang, "فرق ضغط موجب مرتفع (High Overbalance)", "High Overbalance Present"))
                    Switch(dIn.highOverbalance, { v -> viewModel.updateActiveWell { it.copy(diagnosticInput = it.diagnosticInput.copy(highOverbalance = v)) } })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(AppStrings.t(lang, "وجود انحناء شديد (High Dogleg / Keyseat)", "High Dogleg Severity Present"))
                    Switch(dIn.highDoglegPresent, { v -> viewModel.updateActiveWell { it.copy(diagnosticInput = it.diagnosticInput.copy(highDoglegPresent = v)) } })
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(AppStrings.t(lang, "زيادة فتات / سقوط صخري على الهزازات", "Increased Cavings / Cuttings at Shakers"))
                    Switch(dIn.cuttingsIncreaseObserved, { v -> viewModel.updateActiveWell { it.copy(diagnosticInput = it.diagnosticInput.copy(cuttingsIncreaseObserved = v)) } })
                }
            }
        }

        // 2. Ranked Mechanisms & Tailored Action Plan
        if (comp != null) {
            item {
                SectionCard(
                    title = AppStrings.t(lang, "التشخيص المرجّح وخطة العمل الفورية", "Ranked Diagnosis & Operational Action Plan"),
                    subtitle = comp.diagnostics.summary.get(lang)
                ) {
                    comp.diagnostics.rankedMechanisms.forEachIndexed { idx, m ->
                        val col = when (idx) {
                            0 -> FormulaPalette.DangerRed
                            1 -> FormulaPalette.WarningAmber
                            else -> FormulaPalette.VarBlue
                        }
                        Surface(
                            border = BorderStroke(if (idx == 0) 1.5.dp else 1.dp, col.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(m.title.get(lang), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = col, modifier = Modifier.weight(1f))
                                    Text("${m.probabilityPercent}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = col)
                                }
                                LinearProgressIndicator(
                                    progress = { m.probabilityPercent / 100f },
                                    color = col,
                                    modifier = Modifier.fillMaxWidth().height(6.dp)
                                )
                                Text(m.rationale.get(lang), style = MaterialTheme.typography.bodySmall)
                                if (idx == 0) {
                                    Text(AppStrings.t(lang, "خطوات الاستجابة الفورية:", "Immediate Action Plan:"), style = MaterialTheme.typography.labelLarge, color = FormulaPalette.SafeGreen)
                                    m.immediateActions.forEach { act ->
                                        Text("• ${act.get(lang)}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(AppStrings.t(lang, "تحذيرات — ممنوع القيام بـ:", "DO NOT DO:"), style = MaterialTheme.typography.labelLarge, color = FormulaPalette.DangerRed)
                                    m.doNotDo.forEach { dnt ->
                                        Text("✖ ${dnt.get(lang)}", style = MaterialTheme.typography.bodySmall, color = FormulaPalette.DangerRed, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Report Header, Sign-Off Metadata & One-Tap Export (PDF / Word .docx / JSON Backup)
        item {
            SectionCard(
                title = AppStrings.t(lang, "تصدير التقرير الهندسي الكامل (PDF و Word .docx)", "Engineering Report Generator (PDF & Word .docx)"),
                subtitle = AppStrings.t(lang, "يشمل الجداول والمعادلات بالتعويض الحي والرسوم بدقة 300 DPI وخانات التوقيع", "Includes tables, live substituted equations, 300 DPI diagrams & rig-site sign-off")
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = meta.companyName,
                        onValueChange = { v -> viewModel.updateActiveWell { it.copy(metadata = it.metadata.copy(companyName = v)) } },
                        label = { Text(AppStrings.t(lang, "اسم الشركة", "Company")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = meta.rigName,
                        onValueChange = { v -> viewModel.updateActiveWell { it.copy(metadata = it.metadata.copy(rigName = v)) } },
                        label = { Text(AppStrings.t(lang, "اسم الحفارة", "Rig")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = meta.wellName,
                        onValueChange = { v -> viewModel.updateActiveWell { it.copy(metadata = it.metadata.copy(wellName = v)) } },
                        label = { Text(AppStrings.t(lang, "اسم البئر", "Well Name")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = meta.fieldName,
                        onValueChange = { v -> viewModel.updateActiveWell { it.copy(metadata = it.metadata.copy(fieldName = v)) } },
                        label = { Text(AppStrings.t(lang, "الحقل", "Field")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = meta.drillerName,
                        onValueChange = { v -> viewModel.updateActiveWell { it.copy(metadata = it.metadata.copy(drillerName = v)) } },
                        label = { Text(AppStrings.t(lang, "الحفار Driller", "Driller")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = meta.toolpusherName,
                        onValueChange = { v -> viewModel.updateActiveWell { it.copy(metadata = it.metadata.copy(toolpusherName = v)) } },
                        label = { Text(AppStrings.t(lang, "رئيس الحفارة Toolpusher", "Toolpusher")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = meta.drillingEngineerName,
                        onValueChange = { v -> viewModel.updateActiveWell { it.copy(metadata = it.metadata.copy(drillingEngineerName = v)) } },
                        label = { Text(AppStrings.t(lang, "مهندس الحفر", "Drilling Eng.")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = meta.companyManName,
                        onValueChange = { v -> viewModel.updateActiveWell { it.copy(metadata = it.metadata.copy(companyManName = v)) } },
                        label = { Text(AppStrings.t(lang, "ممثل الشركة", "Company Man")) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Report Language Selector (Arabic / English / Bilingual)
                Text(AppStrings.t(lang, "لغة التقرير المُصدَّر:", "Export Report Language:"), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReportLanguageMode.entries.forEach { mode ->
                        val lbl = when (mode) {
                            ReportLanguageMode.ARABIC -> AppStrings.t(lang, "عربي RTL", "Arabic RTL")
                            ReportLanguageMode.ENGLISH -> AppStrings.t(lang, "إنجليزي LTR", "English LTR")
                            ReportLanguageMode.BILINGUAL -> AppStrings.t(lang, "ثنائي اللغة", "Bilingual")
                        }
                        FilterChip(
                            selected = meta.languageMode == mode,
                            onClick = { viewModel.updateActiveWell { it.copy(metadata = it.metadata.copy(languageMode = mode)) } },
                            label = { Text(lbl) }
                        )
                    }
                }

                if (state.isExporting) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text(AppStrings.t(lang, "جاري توليد التقرير والرسوم بدقة 300 DPI...", "Rendering 300 DPI diagrams & generating report..."))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { viewModel.exportPdfReport(context) },
                        enabled = !state.isExporting,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.t(lang, "تصدير PDF", "Export PDF"))
                    }
                    Button(
                        onClick = { viewModel.exportDocxReport(context) },
                        enabled = !state.isExporting,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.t(lang, "تصدير Word .docx", "Export .docx"))
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { viewModel.exportBackupJson(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.t(lang, "نسخ احتياطي JSON", "Backup JSON"))
                    }
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CloudDownload, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(AppStrings.t(lang, "استعادة JSON", "Restore JSON"))
                    }
                }
            }
        }

        // 4. GitHub Releases Auto-Update Card
        item {
            SectionCard(
                title = AppStrings.t(lang, "التحديثات التلقائية عبر GitHub", "GitHub Releases Auto-Updater"),
                subtitle = "v${BuildConfig.VERSION_NAME}  |  github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}"
            ) {
                Text(
                    text = AppStrings.t(
                        lang,
                        "يعمل التطبيق 100% بدون إنترنت على البريمة، وعند توفر الإنترنت يمكنك استقبال وتثبيت أحدث الإصدارات مباشرة من مستودع GitHub.",
                        "App works 100% offline on the rig floor. Whenever internet is available, fetch and install new APK releases directly from GitHub."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { viewModel.checkForUpdates(silent = false) },
                        enabled = !state.isCheckingUpdate,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            AppStrings.t(
                                lang,
                                if (state.isCheckingUpdate) "جاري الفحص..." else "التحقق من التحديثات",
                                if (state.isCheckingUpdate) "Checking..." else "Check for Updates"
                            )
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.openUpdateOnGitHub(context) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(AppStrings.t(lang, "فتح Releases", "Open Releases"))
                    }
                }
            }
        }
    }

    if (showImportDialog) {
        var rawJson by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(AppStrings.t(lang, "استعادة نسخة احتياطية JSON", "Restore Offline JSON Backup")) },
            text = {
                OutlinedTextField(
                    value = rawJson,
                    onValueChange = { rawJson = it },
                    label = { Text("Paste Backup JSON") },
                    minLines = 5,
                    maxLines = 8
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.importBackupJsonText(rawJson)
                    showImportDialog = false
                }) { Text(AppStrings.t(lang, "استيراد", "Import")) }
            },
            dismissButton = { TextButton(onClick = { showImportDialog = false }) { Text(AppStrings.t(lang, "إلغاء", "Cancel")) } }
        )
    }
}

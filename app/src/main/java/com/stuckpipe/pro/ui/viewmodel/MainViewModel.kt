package com.stuckpipe.pro.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.stuckpipe.pro.BuildConfig
import com.stuckpipe.pro.core.i18n.AppLanguage
import com.stuckpipe.pro.core.state.UndoRedoHistory
import com.stuckpipe.pro.core.theme.AppThemeMode
import com.stuckpipe.pro.core.units.UnitSystem
import com.stuckpipe.pro.core.updater.AppUpdateInfo
import com.stuckpipe.pro.core.updater.GitHubUpdateManager
import com.stuckpipe.pro.data.local.ApiCatalogSeed
import com.stuckpipe.pro.data.repository.StuckPipeRepository
import com.stuckpipe.pro.domain.engine.BackOffEngine
import com.stuckpipe.pro.domain.engine.DiagnosticsEngine
import com.stuckpipe.pro.domain.engine.FreePointEngine
import com.stuckpipe.pro.domain.engine.MinimumCurvatureEngine
import com.stuckpipe.pro.domain.engine.PillHydraulicsEngine
import com.stuckpipe.pro.domain.engine.SafetyLimitEngine
import com.stuckpipe.pro.domain.engine.ValidationIssue
import com.stuckpipe.pro.domain.engine.WellValidatorEngine
import com.stuckpipe.pro.domain.model.BackOffResult
import com.stuckpipe.pro.domain.model.BhaTemplate
import com.stuckpipe.pro.domain.model.ComputedSurveyPoint
import com.stuckpipe.pro.domain.model.DiagnosticResult
import com.stuckpipe.pro.domain.model.DrillStringSection
import com.stuckpipe.pro.domain.model.FreePointResult
import com.stuckpipe.pro.domain.model.IncidentEvent
import com.stuckpipe.pro.domain.model.IncidentEventType
import com.stuckpipe.pro.domain.model.JarResult
import com.stuckpipe.pro.domain.model.MappedStringSection
import com.stuckpipe.pro.domain.model.PillResult
import com.stuckpipe.pro.domain.model.SafetyLimitResult
import com.stuckpipe.pro.domain.model.StringWeightSummary
import com.stuckpipe.pro.domain.model.TubularSpec
import com.stuckpipe.pro.domain.model.WellCaseState
import com.stuckpipe.pro.reporting.DocxReportExporter
import com.stuckpipe.pro.reporting.PdfReportExporter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import javax.inject.Inject

data class ComputedSnapshot(
    val trajectory: List<ComputedSurveyPoint>,
    val maxDlsDegPer100Ft: Double,
    val mappedString: List<MappedStringSection>,
    val stringWeight: StringWeightSummary,
    val freePoint: FreePointResult,
    val safety: SafetyLimitResult,
    val pill: PillResult,
    val jar: JarResult,
    val backOff: BackOffResult,
    val diagnostics: DiagnosticResult,
    val validationIssues: List<ValidationIssue>
)

data class MainUiState(
    val language: AppLanguage = AppLanguage.AR,
    val unitSystem: UnitSystem = UnitSystem.US_OILFIELD,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val selectedTab: Int = 0,
    val selectedCalcSubTab: Int = 0,
    val wellCases: List<WellCaseState> = emptyList(),
    val tubularCatalog: List<TubularSpec> = emptyList(),
    val bhaTemplates: List<BhaTemplate> = emptyList(),
    val history: UndoRedoHistory<WellCaseState> = UndoRedoHistory(
        present = ApiCatalogSeed.defaultWellCases().first()
    ),
    val computed: ComputedSnapshot? = null,
    val statusMessage: String? = null,
    val isExporting: Boolean = false,
    val updateInfo: AppUpdateInfo? = null,
    val showUpdateDialog: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val isDownloadingUpdate: Boolean = false,
    val updateDownloadProgress: Float = 0f
) {
    val activeWell: WellCaseState get() = history.present
}

@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: StuckPipeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    private var autoSaveJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            recomputeCurrent()
            // Silent non-blocking GitHub release check on startup (never disrupts offline rig usage)
            checkForUpdates(silent = true)
        }
        viewModelScope.launch {
            repository.observeWellCases().collect { cases ->
                if (cases.isNotEmpty()) {
                    _uiState.update { st ->
                        val activeExists = cases.any { it.id == st.activeWell.id }
                        val nextHistory = if (!activeExists) {
                            st.history.resetTo(cases.first())
                        } else st.history
                        st.copy(wellCases = cases, history = nextHistory)
                    }
                    recomputeCurrent()
                }
            }
        }
        viewModelScope.launch {
            repository.observeTubularCatalog().collect { catalog ->
                _uiState.update { it.copy(tubularCatalog = catalog) }
            }
        }
        viewModelScope.launch {
            repository.observeBhaTemplates().collect { templates ->
                _uiState.update { it.copy(bhaTemplates = templates) }
            }
        }
    }

    private fun computeAll(well: WellCaseState, units: UnitSystem): ComputedSnapshot {
        val traj = MinimumCurvatureEngine.computeTrajectory(well.surveys, well.wellbore.bitDepthMdFt)
        val maxDls = MinimumCurvatureEngine.maxDoglegSeverity(traj)
        val mapped = MinimumCurvatureEngine.mapDrillString(well.drillString, well.wellbore.bitDepthMdFt)
        val stringWeight = MinimumCurvatureEngine.computeStringWeightSummary(
            mapped, traj, well.wellbore, well.observedRotatingHookloadKlb, units
        )
        val fp = FreePointEngine.calculate(well.freePointInput, mapped, well.wellbore, units)
        val safety = SafetyLimitEngine.calculate(well.freePointInput, mapped, well.wellbore, units)
        val pill = PillHydraulicsEngine.calculatePill(
            well.pillAndJarInput, mapped, traj, well.wellbore, fp.freePointActiveFt, units
        )
        val jar = PillHydraulicsEngine.calculateJar(
            mapped, traj, well.wellbore, safety.maxSafeHookload90Klb, units
        )
        val backOff = BackOffEngine.calculate(well.backOffInput, mapped, traj, well.wellbore, units)
        val diag = DiagnosticsEngine.diagnose(well.diagnosticInput, well.wellbore, maxDls)
        val issues = WellValidatorEngine.validate(well)
        return ComputedSnapshot(traj, maxDls, mapped, stringWeight, fp, safety, pill, jar, backOff, diag, issues)
    }

    private fun recomputeCurrent() {
        _uiState.update { st ->
            st.copy(computed = computeAll(st.activeWell, st.unitSystem))
        }
    }

    fun updateActiveWell(transform: (WellCaseState) -> WellCaseState) {
        _uiState.update { st ->
            val updated = transform(st.activeWell)
            val nextHist = st.history.push(updated)
            st.copy(
                history = nextHist,
                computed = computeAll(updated, st.unitSystem)
            )
        }
        scheduleAutoSave()
    }

    private fun scheduleAutoSave() {
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(1800)
            val current = _uiState.value.activeWell
            repository.saveWellCase(current)
            _uiState.update { it.copy(history = it.history.markSaved()) }
        }
    }

    fun saveNow() {
        autoSaveJob?.cancel()
        viewModelScope.launch {
            val current = _uiState.value.activeWell
            repository.saveWellCase(current)
            _uiState.update {
                it.copy(
                    history = it.history.markSaved(),
                    statusMessage = if (it.language == AppLanguage.AR) "تم حفظ بيانات البئر محلياً بنجاح" else "Well case saved offline"
                )
            }
        }
    }

    fun undo() {
        _uiState.update { st ->
            val next = st.history.undo()
            st.copy(
                history = next,
                computed = computeAll(next.present, st.unitSystem)
            )
        }
        scheduleAutoSave()
    }

    fun redo() {
        _uiState.update { st ->
            val next = st.history.redo()
            st.copy(
                history = next,
                computed = computeAll(next.present, st.unitSystem)
            )
        }
        scheduleAutoSave()
    }

    fun selectWell(wellCase: WellCaseState) {
        _uiState.update { st ->
            st.copy(
                history = st.history.resetTo(wellCase),
                computed = computeAll(wellCase, st.unitSystem)
            )
        }
    }

    fun createNewWell(name: String) {
        val base = ApiCatalogSeed.defaultWellCases().first()
        val newWell = base.copy(
            id = "well_${UUID.randomUUID().toString().take(8)}",
            name = name.ifBlank { "New Well Case" },
            metadata = base.metadata.copy(wellName = name.ifBlank { "New Well" }),
            lastModifiedMillis = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.saveWellCase(newWell)
            selectWell(newWell)
        }
    }

    fun deleteWell(id: String) {
        viewModelScope.launch {
            if (_uiState.value.wellCases.size > 1) {
                repository.deleteWellCase(id)
            }
        }
    }

    fun selectTab(idx: Int) = _uiState.update { it.copy(selectedTab = idx) }
    fun selectCalcSubTab(idx: Int) = _uiState.update { it.copy(selectedCalcSubTab = idx) }

    fun toggleLanguage() = _uiState.update {
        it.copy(language = if (it.language == AppLanguage.AR) AppLanguage.EN else AppLanguage.AR)
    }

    fun toggleUnitSystem() = _uiState.update { st ->
        val next = if (st.unitSystem == UnitSystem.US_OILFIELD) UnitSystem.METRIC_SI else UnitSystem.US_OILFIELD
        st.copy(unitSystem = next, computed = computeAll(st.activeWell, next))
    }

    fun cycleTheme() = _uiState.update { st ->
        val next = when (st.themeMode) {
            AppThemeMode.LIGHT -> AppThemeMode.DARK
            AppThemeMode.DARK -> AppThemeMode.RIG_FLOOR_HIGH_CONTRAST
            AppThemeMode.RIG_FLOOR_HIGH_CONTRAST -> AppThemeMode.LIGHT
        }
        st.copy(themeMode = next)
    }

    fun clearStatusMessage() = _uiState.update { it.copy(statusMessage = null) }

    // GitHub Releases In-App Auto-Updater
    fun checkForUpdates(silent: Boolean = false) {
        if (_uiState.value.isCheckingUpdate) return
        _uiState.update { it.copy(isCheckingUpdate = true) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                GitHubUpdateManager.checkForUpdate(
                    currentVersion = BuildConfig.VERSION_NAME,
                    owner = BuildConfig.GITHUB_OWNER,
                    repo = BuildConfig.GITHUB_REPO
                )
            }
            _uiState.update { st ->
                val lang = st.language
                res.fold(
                    onSuccess = { info ->
                        st.copy(
                            isCheckingUpdate = false,
                            updateInfo = info,
                            showUpdateDialog = info.isUpdateAvailable,
                            statusMessage = when {
                                info.isUpdateAvailable && !silent ->
                                    if (lang == AppLanguage.AR) "يتوفر إصدار جديد v${info.latestVersion} على GitHub!" else "New version v${info.latestVersion} available on GitHub!"
                                !info.isUpdateAvailable && !silent ->
                                    if (lang == AppLanguage.AR) "التطبيق محدّث لأحدث إصدار (v${info.currentVersion})" else "App is up to date (v${info.currentVersion})"
                                else -> st.statusMessage
                            }
                        )
                    },
                    onFailure = { err ->
                        st.copy(
                            isCheckingUpdate = false,
                            statusMessage = if (silent) st.statusMessage else {
                                if (lang == AppLanguage.AR) "تعذر الاتصال بـ GitHub (الوضع بدون إنترنت): ${err.localizedMessage}"
                                else "Unable to reach GitHub (offline): ${err.localizedMessage}"
                            }
                        )
                    }
                )
            }
        }
    }

    fun downloadAndInstallUpdate(context: Context) {
        val info = _uiState.value.updateInfo ?: return
        val url = info.apkDownloadUrl ?: run {
            GitHubUpdateManager.openReleasePage(context, info.releasePageUrl)
            return
        }
        if (_uiState.value.isDownloadingUpdate) return

        _uiState.update { it.copy(isDownloadingUpdate = true, updateDownloadProgress = 0f) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                GitHubUpdateManager.downloadApk(
                    context = context,
                    downloadUrl = url,
                    fileName = info.apkFileName ?: "StuckPipePro-v${info.latestVersion}.apk"
                ) { progress ->
                    _uiState.update { it.copy(updateDownloadProgress = progress) }
                }
            }
            _uiState.update { it.copy(isDownloadingUpdate = false) }
            res.onSuccess { apkFile ->
                val launched = GitHubUpdateManager.launchApkInstaller(context, apkFile)
                _uiState.update { st ->
                    st.copy(
                        showUpdateDialog = false,
                        statusMessage = if (launched) {
                            if (st.language == AppLanguage.AR) "تم تنزيل التحديث وفتح مُثبّت أندرويد" else "Update downloaded — launching installer"
                        } else {
                            if (st.language == AppLanguage.AR) "يرجى تفعيل السماح بتثبيت التطبيقات ثم إعادة الضغط للتثبيت" else "Enable 'Install unknown apps' permission, then tap Install again"
                        }
                    )
                }
            }.onFailure { err ->
                _uiState.update { st ->
                    st.copy(
                        statusMessage = if (st.language == AppLanguage.AR) "فشل تحميل التحديث: ${err.localizedMessage}" else "Update download failed: ${err.localizedMessage}"
                    )
                }
            }
        }
    }

    fun openUpdateOnGitHub(context: Context) {
        val url = _uiState.value.updateInfo?.releasePageUrl
            ?: "https://github.com/${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}/releases"
        GitHubUpdateManager.openReleasePage(context, url)
    }

    fun dismissUpdateDialog() = _uiState.update { it.copy(showUpdateDialog = false) }

    // Catalog & BHA Templates
    fun saveCustomTubular(spec: TubularSpec) {
        viewModelScope.launch {
            repository.saveTubular(spec)
            _uiState.update {
                it.copy(
                    statusMessage = if (it.language == AppLanguage.AR) "تم حفظ الأنبوب في الكتالوج" else "Tubular saved to catalog"
                )
            }
        }
    }

    fun deleteCustomTubular(id: String) {
        viewModelScope.launch { repository.deleteTubular(id) }
    }

    fun saveBhaTemplateFromCurrent(name: String) {
        val bhaSections = _uiState.value.activeWell.drillString
            .sortedBy { it.orderFromBit }
            .takeWhile { it.category != com.stuckpipe.pro.domain.model.PipeCategory.DRILL_PIPE }
            .ifEmpty { _uiState.value.activeWell.drillString.take(3) }
        val template = BhaTemplate(
            id = "bha_${UUID.randomUUID().toString().take(8)}",
            name = name.ifBlank { "Custom BHA" },
            description = bhaSections.joinToString(" + ") { "${it.lengthFt.toInt()} ft ${it.name}" },
            sections = bhaSections
        )
        viewModelScope.launch {
            repository.saveBhaTemplate(template)
            _uiState.update {
                it.copy(
                    statusMessage = if (it.language == AppLanguage.AR) "تم حفظ قالب الـ BHA بنجاح" else "BHA template saved"
                )
            }
        }
    }

    fun deleteBhaTemplate(id: String) {
        viewModelScope.launch {
            repository.deleteBhaTemplate(id)
            _uiState.update {
                it.copy(statusMessage = if (it.language == AppLanguage.AR) "تم حذف قالب الـ BHA" else "BHA template deleted")
            }
        }
    }

    fun updateBhaTemplate(template: BhaTemplate) {
        viewModelScope.launch {
            repository.saveBhaTemplate(template)
            _uiState.update {
                it.copy(statusMessage = if (it.language == AppLanguage.AR) "تم تحديث قالب الـ BHA" else "BHA template updated")
            }
        }
    }

    // Full BHA Editor Actions: Reorder, Replace, Edit, Auto-Match Bit Depth
    fun moveSectionTowardsSurface(sectionId: String) {
        updateActiveWell { well ->
            val sorted = well.drillString.sortedBy { it.orderFromBit }.toMutableList()
            val idx = sorted.indexOfFirst { it.id == sectionId }
            if (idx >= 0 && idx < sorted.lastIndex) {
                val tmp = sorted[idx]
                sorted[idx] = sorted[idx + 1]
                sorted[idx + 1] = tmp
            }
            well.copy(drillString = sorted.mapIndexed { i, s -> s.copy(orderFromBit = i) })
        }
    }

    fun moveSectionTowardsBit(sectionId: String) {
        updateActiveWell { well ->
            val sorted = well.drillString.sortedBy { it.orderFromBit }.toMutableList()
            val idx = sorted.indexOfFirst { it.id == sectionId }
            if (idx > 0) {
                val tmp = sorted[idx]
                sorted[idx] = sorted[idx - 1]
                sorted[idx - 1] = tmp
            }
            well.copy(drillString = sorted.mapIndexed { i, s -> s.copy(orderFromBit = i) })
        }
    }

    fun updateSection(updated: DrillStringSection) {
        updateActiveWell { well ->
            well.copy(drillString = well.drillString.map { if (it.id == updated.id) updated else it })
        }
    }

    fun replaceSectionWithSpec(sectionId: String, spec: TubularSpec) {
        updateActiveWell { well ->
            well.copy(
                drillString = well.drillString.map { old ->
                    if (old.id == sectionId) {
                        ApiCatalogSeed.toSection(spec, old.orderFromBit, old.lengthFt, old.wearClass)
                            .copy(id = old.id)
                    } else old
                }
            )
        }
    }

    fun autoFixWellGeometry() {
        updateActiveWell { well -> WellValidatorEngine.autoFix(well) }
        _uiState.update {
            it.copy(statusMessage = if (it.language == AppLanguage.AR) "تم ضبط عمود الحفر والأعماق تلقائياً" else "Well geometry & string length auto-fixed")
        }
    }

    /**
     * Updates Bit Depth MD and keeps the topmost Drill Pipe section synchronized
     * so Full String Weight, Weight Indicator, and Free Point always reflect the new depth.
     */
    fun updateBitDepthSynced(newBitDepthMdFt: Double) {
        val safeMd = newBitDepthMdFt.coerceAtLeast(100.0)
        updateActiveWell { w ->
            val sorted = w.drillString.sortedBy { it.orderFromBit }
            val lowerSum = sorted.dropLast(1).sumOf { it.lengthFt }
            val adjusted = if (sorted.isNotEmpty()) {
                sorted.dropLast(1) + sorted.last().copy(lengthFt = (safeMd - lowerSum).coerceAtLeast(30.0))
            } else sorted
            w.copy(
                wellbore = w.wellbore.copy(bitDepthMdFt = safeMd),
                drillString = adjusted
            )
        }
    }

    fun updateSurveyStation(updated: com.stuckpipe.pro.domain.model.SurveyStation) {
        updateActiveWell { w ->
            w.copy(surveys = w.surveys.map { if (it.id == updated.id) updated else it }.sortedBy { it.mdFt })
        }
    }

    fun deleteSurveyStation(stationId: String) {
        updateActiveWell { w ->
            w.copy(surveys = w.surveys.filterNot { it.id == stationId })
        }
    }

    fun setBackOffTwoJointsAboveFreePoint() {
        val st = _uiState.value
        val comp = st.computed ?: return
        val refDepth = st.activeWell.wirelineFpitMdFt?.takeIf { it > 0.0 } ?: comp.freePoint.freePointActiveFt
        val twoJointsFt = (st.activeWell.avgJointLengthFt.coerceIn(20.0, 45.0)) * 2.0
        val target = (refDepth - twoJointsFt).coerceAtLeast(30.0)
        updateActiveWell { well ->
            well.copy(backOffInput = well.backOffInput.copy(targetBackOffMdFt = target))
        }
        _uiState.update {
            it.copy(
                statusMessage = if (it.language == AppLanguage.AR)
                    "تم ضبط هدف الـ Back-Off عند ${"%.0f".format(target)} ft (أعلى بـ 2 Joint)"
                else
                    "Back-Off target set to ${"%.0f".format(target)} ft (2 joints above Free Point)"
            )
        }
    }

    fun recordJarBlow(isUp: Boolean) {
        val now = System.currentTimeMillis()
        updateActiveWell { well ->
            val nextUp = if (isUp) well.jarBlowsUp + 1 else well.jarBlowsUp
            val nextDown = if (!isUp) well.jarBlowsDown + 1 else well.jarBlowsDown
            val ev = IncidentEvent(
                id = "ev_${UUID.randomUUID().toString().take(6)}",
                timestampMillis = now,
                type = if (isUp) IncidentEventType.JAR_UP else IncidentEventType.JAR_DOWN,
                note = if (isUp) "Jar fired UP (#$nextUp)" else "Jar fired DOWN (#$nextDown)"
            )
            well.copy(
                jarBlowsUp = nextUp,
                jarBlowsDown = nextDown,
                incidentLog = listOf(ev) + well.incidentLog
            )
        }
    }

    fun addIncidentEvent(type: IncidentEventType, note: String) {
        val now = System.currentTimeMillis()
        updateActiveWell { well ->
            val ev = IncidentEvent(
                id = "ev_${UUID.randomUUID().toString().take(6)}",
                timestampMillis = now,
                type = type,
                note = note.ifBlank { type.labelEn }
            )
            well.copy(
                stuckStartTimeMillis = if (type == IncidentEventType.STUCK_OCCURRED) now else well.stuckStartTimeMillis,
                pillSpottedTimeMillis = if (type == IncidentEventType.PILL_SPOTTED) now else well.pillSpottedTimeMillis,
                incidentLog = listOf(ev) + well.incidentLog
            )
        }
    }

    fun deleteIncidentEvent(id: String) {
        updateActiveWell { well ->
            well.copy(incidentLog = well.incidentLog.filterNot { it.id == id })
        }
    }

    fun applyBhaTemplate(template: BhaTemplate) {
        updateActiveWell { well ->
            val dpSections = well.drillString.filter {
                it.category == com.stuckpipe.pro.domain.model.PipeCategory.DRILL_PIPE
            }
            val bhaLen = template.sections.sumOf { it.lengthFt }
            val remDpLen = (well.wellbore.bitDepthMdFt - bhaLen).coerceAtLeast(100.0)
            val reindexed = mutableListOf<DrillStringSection>()
            template.sections.forEachIndexed { idx, s ->
                reindexed.add(s.copy(id = "${s.id}_${System.nanoTime()}", orderFromBit = idx))
            }
            val topDp = dpSections.lastOrNull() ?: ApiCatalogSeed.toSection(
                ApiCatalogSeed.defaultTubularCatalog().first { it.id == "dp_500_195_s135" },
                reindexed.size,
                remDpLen
            )
            reindexed.add(topDp.copy(orderFromBit = reindexed.size, lengthFt = remDpLen))
            well.copy(drillString = reindexed)
        }
    }

    // Export PDF / DOCX / JSON Backup via Android ShareSheet
    fun exportPdfReport(context: Context) {
        val st = _uiState.value
        val comp = st.computed ?: return
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    PdfReportExporter.export(
                        context = context,
                        wellCase = st.activeWell,
                        mappedString = comp.mappedString,
                        freePoint = comp.freePoint,
                        safety = comp.safety,
                        pill = comp.pill,
                        jar = comp.jar,
                        backOff = comp.backOff,
                        diagnostics = comp.diagnostics,
                        unitSystem = st.unitSystem
                    )
                }
            }
            _uiState.update { it.copy(isExporting = false) }
            res.onSuccess { file ->
                shareFile(context, file, "application/pdf", "Share StuckPipe Pro PDF Report")
                _uiState.update {
                    it.copy(statusMessage = if (it.language == AppLanguage.AR) "تم إنشاء تقرير PDF بنجاح: ${file.name}" else "PDF generated: ${file.name}")
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "PDF Error: ${err.localizedMessage}") }
            }
        }
    }

    fun exportDocxReport(context: Context) {
        val st = _uiState.value
        val comp = st.computed ?: return
        _uiState.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    DocxReportExporter.export(
                        context = context,
                        wellCase = st.activeWell,
                        mappedString = comp.mappedString,
                        freePoint = comp.freePoint,
                        safety = comp.safety,
                        pill = comp.pill,
                        jar = comp.jar,
                        backOff = comp.backOff,
                        diagnostics = comp.diagnostics,
                        unitSystem = st.unitSystem
                    )
                }
            }
            _uiState.update { it.copy(isExporting = false) }
            res.onSuccess { file ->
                shareFile(
                    context,
                    file,
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "Share StuckPipe Pro Word Report (.docx)"
                )
                _uiState.update {
                    it.copy(statusMessage = if (it.language == AppLanguage.AR) "تم إنشاء تقرير Word (.docx) بنجاح: ${file.name}" else "Word DOCX generated: ${file.name}")
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusMessage = "DOCX Error: ${err.localizedMessage}") }
            }
        }
    }

    fun exportBackupJson(context: Context) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = repository.exportBackupJson()
                    val dir = File(context.filesDir, "backups").apply { mkdirs() }
                    val f = File(dir, "StuckPipePro_Backup_${System.currentTimeMillis()}.json")
                    f.writeText(raw)
                    f
                }
            }
            res.onSuccess { file ->
                shareFile(context, file, "application/json", "Export StuckPipe Pro JSON Backup")
                _uiState.update {
                    it.copy(statusMessage = if (it.language == AppLanguage.AR) "تم تصدير النسخة الاحتياطية JSON" else "JSON backup exported")
                }
            }
        }
    }

    fun importBackupJsonText(rawJson: String) {
        viewModelScope.launch {
            val result = repository.importBackupJson(rawJson)
            result.onSuccess { count ->
                _uiState.update {
                    it.copy(statusMessage = if (it.language == AppLanguage.AR) "تم استيراد $count عنصر بنجاح" else "Imported $count items successfully")
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(statusMessage = "Import failed: ${e.localizedMessage}")
                }
            }
        }
    }

    private fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}

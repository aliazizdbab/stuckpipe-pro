package com.stuckpipe.pro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stuckpipe.pro.core.i18n.AppLanguage
import com.stuckpipe.pro.core.i18n.AppStrings
import com.stuckpipe.pro.core.i18n.BiText
import com.stuckpipe.pro.core.theme.StuckPipeTheme
import com.stuckpipe.pro.ui.components.GitHubUpdateDialog
import com.stuckpipe.pro.ui.components.TopControlBar
import com.stuckpipe.pro.ui.screens.AcademyScreen
import com.stuckpipe.pro.ui.screens.CalculatorsScreen
import com.stuckpipe.pro.ui.screens.CatalogScreen
import com.stuckpipe.pro.ui.screens.DiagnosticsReportScreen
import com.stuckpipe.pro.ui.screens.FieldModeScreen
import com.stuckpipe.pro.ui.screens.WellBuilderScreen
import com.stuckpipe.pro.ui.viewmodel.MainViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            StuckPipeProRoot()
        }
    }
}

private data class NavDest(val label: BiText, val icon: ImageVector)

@Composable
fun StuckPipeProRoot(
    viewModel: MainViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var catalogAcademySubTab by remember { mutableIntStateOf(0) }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // 5 crisp Material 3 tabs: Field Mode first for instant rig-floor access!
    val destinations = remember {
        listOf(
            NavDest(AppStrings.navField, Icons.Default.Speed),
            NavDest(AppStrings.navWell, Icons.Default.Build),
            NavDest(AppStrings.navCalculators, Icons.Default.Calculate),
            NavDest(AppStrings.navDiagnostics, Icons.Default.MedicalServices),
            NavDest(AppStrings.navTools, Icons.Default.School)
        )
    }

    val layoutDir = if (state.language == AppLanguage.AR) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
        StuckPipeTheme(mode = state.themeMode) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isTablet = maxWidth >= 720.dp

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopControlBar(
                            wellTitle = state.activeWell.metadata.wellName.ifBlank { state.activeWell.name },
                            language = state.language,
                            unitSystem = state.unitSystem,
                            themeMode = state.themeMode,
                            canUndo = state.history.canUndo,
                            canRedo = state.history.canRedo,
                            hasUnsavedChanges = state.history.hasUnsavedChanges,
                            onSave = viewModel::saveNow,
                            onUndo = viewModel::undo,
                            onRedo = viewModel::redo,
                            onToggleLanguage = viewModel::toggleLanguage,
                            onToggleUnits = viewModel::toggleUnitSystem,
                            onCycleTheme = viewModel::cycleTheme
                        )
                    },
                    bottomBar = {
                        if (!isTablet) {
                            NavigationBar {
                                destinations.forEachIndexed { index, dest ->
                                    NavigationBarItem(
                                        selected = state.selectedTab == index,
                                        onClick = { viewModel.selectTab(index) },
                                        icon = { Icon(dest.icon, contentDescription = dest.label.get(state.language)) },
                                        label = { Text(dest.label.get(state.language), maxLines = 1) }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (isTablet) {
                            NavigationRail {
                                destinations.forEachIndexed { index, dest ->
                                    NavigationRailItem(
                                        selected = state.selectedTab == index,
                                        onClick = { viewModel.selectTab(index) },
                                        icon = { Icon(dest.icon, contentDescription = dest.label.get(state.language)) },
                                        label = { Text(dest.label.get(state.language)) }
                                    )
                                }
                            }
                        }
                        when (state.selectedTab) {
                            0 -> FieldModeScreen(state = state, viewModel = viewModel)
                            1 -> WellBuilderScreen(state = state, viewModel = viewModel)
                            2 -> CalculatorsScreen(state = state, viewModel = viewModel)
                            3 -> DiagnosticsReportScreen(state = state, viewModel = viewModel)
                            else -> Column(modifier = Modifier.fillMaxSize()) {
                                TabRow(selectedTabIndex = catalogAcademySubTab) {
                                    Tab(
                                        selected = catalogAcademySubTab == 0,
                                        onClick = { catalogAcademySubTab = 0 },
                                        text = { Text(AppStrings.navCatalog.get(state.language)) }
                                    )
                                    Tab(
                                        selected = catalogAcademySubTab == 1,
                                        onClick = { catalogAcademySubTab = 1 },
                                        text = { Text(AppStrings.navAcademy.get(state.language)) }
                                    )
                                }
                                if (catalogAcademySubTab == 0) {
                                    CatalogScreen(state = state, viewModel = viewModel)
                                } else {
                                    AcademyScreen(language = state.language)
                                }
                            }
                        }
                    }

                    if (state.showUpdateDialog && state.updateInfo != null) {
                        GitHubUpdateDialog(
                            language = state.language,
                            info = state.updateInfo!!,
                            isDownloading = state.isDownloadingUpdate,
                            downloadProgress = state.updateDownloadProgress,
                            onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(context) },
                            onOpenGitHub = { viewModel.openUpdateOnGitHub(context) },
                            onDismiss = viewModel::dismissUpdateDialog
                        )
                    }
                }
            }
        }
    }
}

package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProcessScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AutoClipTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.AutoClipViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: AutoClipViewModel = viewModel()
            val settings by vm.settings.collectAsStateWithLifecycle()

            AutoClipTheme(themeMode = settings.themeMode) {
                AutoClipAppShell(vm = vm)
            }
        }
    }
}

private data class TabItem(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val appTabs = listOf(
    TabItem(AppTab.HOME, R.string.tab_home, Icons.Filled.Home, Icons.Outlined.Home, "tab_home"),
    TabItem(AppTab.SETTINGS, R.string.tab_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "tab_settings"),
    TabItem(AppTab.HISTORY, R.string.tab_history, Icons.Filled.History, Icons.Outlined.History, "tab_history"),
    TabItem(AppTab.PROFILE, R.string.tab_profile, Icons.Filled.Person, Icons.Outlined.Person, "tab_profile"),
)

@Composable
private fun AutoClipAppShell(vm: AutoClipViewModel) {
    val currentTab by vm.currentTab.collectAsStateWithLifecycle()
    val showProcessScreen by vm.showProcessScreen.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val urlInput by vm.urlInput.collectAsStateWithLifecycle()
    val detectedPlatform by vm.detectedPlatform.collectAsStateWithLifecycle()
    val isAnalyzing by vm.isAnalyzing.collectAsStateWithLifecycle()
    val analyzeError by vm.analyzeError.collectAsStateWithLifecycle()
    val analyzedVideo by vm.analyzedVideo.collectAsStateWithLifecycle()
    val customSubName by vm.customSubtitleSourceName.collectAsStateWithLifecycle()
    val processingState by vm.processingState.collectAsStateWithLifecycle()
    val allClips by vm.allClips.collectAsStateWithLifecycle()
    val filteredClips by vm.filteredClips.collectAsStateWithLifecycle()
    val historyFilters by vm.historyFilters.collectAsStateWithLifecycle()
    val isTestingBackend by vm.isTestingBackend.collectAsStateWithLifecycle()
    val backendTestStatus by vm.backendTestStatus.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(vm) {
        vm.snackbarMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail && !showProcessScreen) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        appTabs.forEach { item ->
                            val selected = currentTab == item.tab
                            val label = stringResource(item.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { vm.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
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
                if (useRail && !showProcessScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets(0))
                    ) {
                        appTabs.forEach { item ->
                            val selected = currentTab == item.tab
                            val label = stringResource(item.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { vm.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1) },
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    if (showProcessScreen) {
                        ProcessScreen(
                            processingState = processingState,
                            onBack = vm::closeProcessScreen,
                            onCancel = vm::cancelProcessing,
                            onSaveClipToGallery = vm::saveGeneratedClipToGallery,
                            onShareClip = { clip ->
                                vm.shareClip(clip.localPath, clip.galleryUri, clip.title)
                            },
                            onOpenHistory = { vm.selectTab(AppTab.HISTORY) }
                        )
                    } else {
                        Crossfade(targetState = currentTab, label = "tab_crossfade") { tab ->
                            when (tab) {
                                AppTab.HOME -> HomeScreen(
                                    urlInput = urlInput,
                                    detectedPlatform = detectedPlatform,
                                    isAnalyzing = isAnalyzing,
                                    analyzeError = analyzeError,
                                    analyzedVideo = analyzedVideo,
                                    settings = settings,
                                    customSubtitleSourceName = customSubName,
                                    onUrlChange = vm::onUrlChanged,
                                    onAnalyzeClick = vm::analyzeUrl,
                                    onLocalVideoPicked = vm::onLocalVideoPicked,
                                    onClearVideo = vm::clearAnalyzedVideo,
                                    onStartAutoClip = vm::startAutoClip,
                                    onOpenSettings = { vm.selectTab(AppTab.SETTINGS) },
                                    onSrtPicked = vm::onSrtFilePicked,
                                    onSaveManualSubtitle = vm::setSingleCustomSubtitle,
                                    onClearCustomSubtitle = vm::clearCustomSubtitles,
                                )
                                AppTab.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    isTestingBackend = isTestingBackend,
                                    backendTestStatus = backendTestStatus,
                                    onUpdateSettings = vm::updateSettings,
                                    onTestBackend = vm::testBackend,
                                    onResetDefaults = vm::resetSettings,
                                )
                                AppTab.HISTORY -> HistoryScreen(
                                    clips = filteredClips,
                                    filters = historyFilters,
                                    onUpdateFilters = vm::updateHistoryFilters,
                                    onShareClip = { clip ->
                                        vm.shareClip(clip.localFilePath, clip.galleryUri, clip.title)
                                    },
                                    onDeleteClip = vm::deleteClip,
                                    onReEditClip = vm::reEditClip,
                                    onClearAll = vm::clearAllHistory,
                                )
                                AppTab.PROFILE -> ProfileScreen(
                                    allClips = allClips,
                                    settings = settings,
                                    onThemeChanged = { mode ->
                                        vm.updateSettings { it.copy(themeMode = mode) }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

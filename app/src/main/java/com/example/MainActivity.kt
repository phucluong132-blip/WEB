package com.example

import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.browser.BrowserSheet
import com.example.browser.BrowserTab
import com.example.browser.TabFilter
import com.example.ui.BrowserViewModel
import com.example.ui.components.AboutSettingsScreen
import com.example.ui.components.BookmarksScreen
import com.example.ui.components.BrowserMenuSheet
import com.example.ui.components.ChromeOsShelf
import com.example.ui.components.ChromeOsWindowBar
import com.example.ui.components.DownloadsScreen
import com.example.ui.components.FindInPageBar
import com.example.ui.components.HistoryScreen
import com.example.ui.components.HomeScreen
import com.example.ui.components.IncognitoPrivacyLockOverlay
import com.example.ui.components.IncognitoSplashOverlay
import com.example.ui.components.IncognitoTopStatusBar
import com.example.ui.components.OmniboxSheet
import com.example.ui.components.ReaderModeScreen
import com.example.ui.components.TabSwitcherSheet
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.theme.ProvideVeloResponsiveMetrics
import com.example.ui.theme.VeloBrowserTheme
import com.example.update.AppUpdater
import com.example.update.UpdateDownloadState
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.io.File

class MainActivity : ComponentActivity() {

    private val viewModel: BrowserViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
            val history by viewModel.history.collectAsStateWithLifecycle()
            val speedDials by viewModel.speedDials.collectAsStateWithLifecycle()
            val downloads by viewModel.downloads.collectAsStateWithLifecycle()
            val isBookmarked by viewModel.isCurrentPageBookmarked.collectAsStateWithLifecycle()

            val activeTab = uiState.activeTab
            val lifecycleOwner = LocalLifecycleOwner.current
            val snackbarHostState = remember { SnackbarHostState() }
            val context = LocalContext.current

            var canInstallPackages by remember {
                mutableStateOf(AppUpdater.canRequestPackageInstalls(context))
            }

            fun launchApkInstaller(apkFile: File) {
                if (AppUpdater.canRequestPackageInstalls(context)) {
                    val installIntent = AppUpdater.createInstallApkIntent(context, apkFile)
                    val launched = runCatching { context.startActivity(installIntent) }.isSuccess
                    if (!launched) {
                        viewModel.showMessage("Không thể mở trình cài đặt gói ứng dụng")
                    }
                } else {
                    viewModel.showMessage("Vui lòng cấp quyền cài đặt ứng dụng để tiếp tục")
                }
            }

            val installPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                val granted = AppUpdater.canRequestPackageInstalls(context)
                canInstallPackages = granted
                val readyState = viewModel.uiState.value.updateDownloadState
                if (granted && readyState is UpdateDownloadState.ReadyToInstall) {
                    launchApkInstaller(readyState.apkFile)
                }
            }

            fun requestInstallPermissionOrLaunch(apkFile: File?) {
                if (AppUpdater.canRequestPackageInstalls(context)) {
                    canInstallPackages = true
                    if (apkFile != null) {
                        launchApkInstaller(apkFile)
                    }
                } else {
                    val settingsIntent = AppUpdater.createUnknownSourcesIntent(context)
                    if (settingsIntent != null) {
                        installPermissionLauncher.launch(settingsIntent)
                    }
                }
            }

            // Live Android battery, network & clock updates for ChromeOS Shelf & Quick Settings
            LaunchedEffect(Unit) {
                while (isActive) {
                    viewModel.refreshSystemStatus()
                    delay(15_000L)
                }
            }

            LaunchedEffect(uiState.pendingAutoInstallFile) {
                val apkFile = uiState.pendingAutoInstallFile ?: return@LaunchedEffect
                viewModel.consumePendingAutoInstall()
                canInstallPackages = AppUpdater.canRequestPackageInstalls(context)
                if (canInstallPackages) {
                    launchApkInstaller(apkFile)
                } else {
                    requestInstallPermissionOrLaunch(apkFile)
                }
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_PAUSE -> viewModel.onAppPaused()
                        Lifecycle.Event.ON_RESUME -> {
                            canInstallPackages = AppUpdater.canRequestPackageInstalls(context)
                            viewModel.onAppResumed()
                        }
                        else -> Unit
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            LaunchedEffect(uiState.snackbarMessage) {
                val msg = uiState.snackbarMessage
                if (!msg.isNullOrBlank()) {
                    snackbarHostState.showSnackbar(msg)
                    viewModel.clearSnackbar()
                }
            }

            val isIncognitoContext = activeTab.isIncognito ||
                (uiState.activeSheet == BrowserSheet.TAB_SWITCHER && uiState.tabFilter == TabFilter.INCOGNITO)

            DisposableEffect(isIncognitoContext) {
                val currentlySecure =
                    (window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE) != 0
                if (isIncognitoContext && !currentlySecure) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else if (!isIncognitoContext && currentlySecure) {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
                onDispose {}
            }

            val density = LocalDensity.current
            val isImeVisible = WindowInsets.ime.getBottom(density) > 0
            val nightLightAlpha by animateFloatAsState(
                targetValue = if (uiState.isNightLightEnabled) 0.28f * uiState.nightLightIntensity else 0f,
                label = "night_light_alpha"
            )

            VeloBrowserTheme(
                isIncognito = activeTab.isIncognito,
                themeMode = uiState.themeMode
            ) {
                BackHandler(
                    enabled = uiState.isIncognitoPrivacyLocked ||
                        uiState.activeSheet != BrowserSheet.NONE ||
                        uiState.isFindInPageVisible ||
                        !activeTab.isHome
                ) {
                    if (!uiState.isIncognitoPrivacyLocked) {
                        viewModel.goBack()
                    }
                }

                ProvideVeloResponsiveMetrics {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        if (activeTab.isHome) {
                            HomeScreen(
                                isIncognito = activeTab.isIncognito,
                                themeMode = uiState.themeMode,
                                isNightLightEnabled = uiState.isNightLightEnabled,
                                isAdBlockEnabled = uiState.isAdBlockEnabled,
                                totalAdsBlocked = uiState.totalAdsBlocked,
                                speedDials = speedDials,
                                onOpenLauncher = { viewModel.openSheet(BrowserSheet.OMNIBOX) },
                                onOpenBookmarks = { viewModel.openSheet(BrowserSheet.BOOKMARKS) },
                                onOpenHistory = { viewModel.openSheet(BrowserSheet.HISTORY) },
                                onOpenDownloads = { viewModel.openSheet(BrowserSheet.DOWNLOADS) },
                                onOpenSettings = { viewModel.openSheet(BrowserSheet.ABOUT_SETTINGS) },
                                onSpeedDialClick = { dial -> viewModel.navigateTo(dial.url) },
                                onSaveSpeedDial = viewModel::saveSpeedDial,
                                onDeleteSpeedDial = viewModel::deleteSpeedDial,
                                onToggleIncognito = viewModel::toggleIncognitoOneTap
                            )
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .imePadding()
                            ) {
                                if (activeTab.isIncognito) {
                                    IncognitoTopStatusBar(
                                        incognitoTabCount = uiState.tabs.count { it.isIncognito },
                                        onWipeAllIncognito = viewModel::wipeAllIncognitoTabs
                                    )
                                }

                                ChromeOsWindowBar(
                                    tabs = uiState.tabs,
                                    activeTab = activeTab,
                                    isBookmarked = isBookmarked,
                                    pageZoomPercent = uiState.pageZoomPercent,
                                    isToolbarHidden = uiState.isToolbarHidden,
                                    applyStatusBarsPadding = !activeTab.isIncognito,
                                    onSelectTab = viewModel::selectTab,
                                    onCloseTab = viewModel::closeTab,
                                    onNewTab = { incognito -> viewModel.openNewTab(isIncognito = incognito) },
                                    onMinimizeToDesktop = viewModel::goHome,
                                    onBackClick = { viewModel.goBack() },
                                    onForwardClick = { viewModel.goForward() },
                                    onReloadOrStopClick = { viewModel.reloadOrStop() },
                                    onClearCacheAndReloadClick = { viewModel.clearCacheAndReloadActiveTab() },
                                    onOmniboxClick = { viewModel.openSheet(BrowserSheet.OMNIBOX) },
                                    onToggleBookmark = viewModel::toggleBookmarkForCurrentPage,
                                    onMenuClick = { viewModel.openSheet(BrowserSheet.MENU) }
                                )

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxWidth()
                                ) {
                                    WebPageContainer(
                                        activeTab = activeTab,
                                        viewModel = viewModel,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    if (uiState.isFindInPageVisible) {
                                        FindInPageBar(
                                            query = uiState.findQuery,
                                            activeMatchIndex = uiState.findActiveMatchIndex,
                                            totalMatches = uiState.findTotalMatches,
                                            onQueryChange = viewModel::updateFindQuery,
                                            onFindPrevious = { viewModel.findNextMatch(forward = false) },
                                            onFindNext = { viewModel.findNextMatch(forward = true) },
                                            onClose = viewModel::closeFindInPage,
                                            modifier = Modifier.align(Alignment.TopCenter)
                                        )
                                    }
                                }
                            }
                        }

                        // ChromeOS Bottom Shelf (Launcher + Pinned Apps + Live System Tray)
                        if (uiState.activeSheet == BrowserSheet.NONE && !isImeVisible) {
                            ChromeOsShelf(
                                activeTab = activeTab,
                                activeSheet = uiState.activeSheet,
                                tabCount = uiState.tabs.size,
                                isToolbarHidden = uiState.isToolbarHidden,
                                systemStatus = uiState.systemStatus,
                                onLauncherClick = { viewModel.openSheet(BrowserSheet.OMNIBOX) },
                                onTabsOverviewClick = { viewModel.openSheet(BrowserSheet.TAB_SWITCHER) },
                                onHomeClick = { viewModel.goHome() },
                                onBookmarksClick = { viewModel.openSheet(BrowserSheet.BOOKMARKS) },
                                onDownloadsClick = { viewModel.openSheet(BrowserSheet.DOWNLOADS) },
                                onQuickSettingsClick = {
                                    viewModel.refreshSystemStatus()
                                    viewModel.openSheet(BrowserSheet.MENU)
                                },
                                onRevealToolbarClick = { viewModel.revealToolbar() },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }

                        // Snackbar positioned safely at top
                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )

                        // Active ChromeOS Overlays & Sheets
                        when (uiState.activeSheet) {
                            BrowserSheet.TAB_SWITCHER -> {
                                TabSwitcherSheet(
                                    tabs = uiState.tabs,
                                    activeTabId = uiState.activeTabId,
                                    tabFilter = uiState.tabFilter,
                                    onFilterChange = viewModel::setTabFilter,
                                    onSelectTab = viewModel::selectTab,
                                    onCloseTab = viewModel::closeTab,
                                    onNewTab = { incognito -> viewModel.openNewTab(isIncognito = incognito) },
                                    onCloseAllTabs = viewModel::closeAllTabs,
                                    onDismiss = viewModel::closeSheet
                                )
                            }

                            BrowserSheet.OMNIBOX -> {
                                OmniboxSheet(
                                    query = uiState.omniboxQuery,
                                    historySuggestions = uiState.omniboxSuggestions,
                                    recentHistory = history,
                                    bookmarks = bookmarks,
                                    speedDials = speedDials,
                                    isIncognito = activeTab.isIncognito,
                                    onQueryChange = viewModel::updateOmniboxQuery,
                                    onSubmit = viewModel::navigateTo,
                                    onOpenBookmarks = { viewModel.openSheet(BrowserSheet.BOOKMARKS) },
                                    onOpenHistory = { viewModel.openSheet(BrowserSheet.HISTORY) },
                                    onOpenDownloads = { viewModel.openSheet(BrowserSheet.DOWNLOADS) },
                                    onOpenSettings = { viewModel.openSheet(BrowserSheet.ABOUT_SETTINGS) },
                                    onToggleIncognito = viewModel::toggleIncognitoOneTap,
                                    onCopyCalculation = { res ->
                                        viewModel.showMessage("Đã sao chép kết quả: $res")
                                    },
                                    onDismiss = viewModel::closeSheet
                                )
                            }

                            BrowserSheet.MENU -> {
                                BrowserMenuSheet(
                                    activeTab = activeTab,
                                    themeMode = uiState.themeMode,
                                    isNightLightEnabled = uiState.isNightLightEnabled,
                                    nightLightIntensity = uiState.nightLightIntensity,
                                    pageZoomPercent = uiState.pageZoomPercent,
                                    systemStatus = uiState.systemStatus,
                                    isBookmarked = isBookmarked,
                                    isAdBlockEnabled = uiState.isAdBlockEnabled,
                                    isDataSaverEnabled = uiState.isDataSaverEnabled,
                                    isDarkWebEnabled = uiState.isDarkWebEnabled,
                                    isScrollToolbarEnabled = uiState.isScrollToolbarEnabled,
                                    totalAdsBlocked = uiState.totalAdsBlocked,
                                    onDismiss = viewModel::closeSheet,
                                    onCycleThemeMode = viewModel::cycleThemeMode,
                                    onToggleNightLight = viewModel::toggleNightLight,
                                    onNightLightIntensityChange = viewModel::setNightLightIntensity,
                                    onAdjustPageZoom = viewModel::adjustPageZoom,
                                    onResetPageZoom = viewModel::resetPageZoom,
                                    onToggleBookmark = viewModel::toggleBookmarkForCurrentPage,
                                    onReload = viewModel::reloadOrStop,
                                    onShare = {
                                        viewModel.createShareIntent()?.let { shareIntent ->
                                            runCatching { context.startActivity(shareIntent) }
                                        }
                                    },
                                    onCopyUrl = viewModel::copyCurrentUrl,
                                    onToggleDesktopMode = viewModel::toggleDesktopMode,
                                    onOpenReaderMode = viewModel::openReaderMode,
                                    onOpenFindInPage = viewModel::openFindInPage,
                                    onToggleDarkWeb = viewModel::toggleDarkWeb,
                                    onToggleIncognito = viewModel::toggleIncognitoOneTap,
                                    onWipeAllIncognito = viewModel::wipeAllIncognitoTabs,
                                    onToggleAdBlock = viewModel::toggleAdBlock,
                                    onToggleDataSaver = viewModel::toggleDataSaver,
                                    onClearCache = viewModel::clearCacheAndReloadActiveTab,
                                    onToggleScrollToolbar = viewModel::toggleScrollToolbar,
                                    onOpenBookmarks = { viewModel.openSheet(BrowserSheet.BOOKMARKS) },
                                    onOpenHistory = { viewModel.openSheet(BrowserSheet.HISTORY) },
                                    onOpenDownloads = { viewModel.openSheet(BrowserSheet.DOWNLOADS) },
                                    onOpenAboutSettings = { viewModel.openSheet(BrowserSheet.ABOUT_SETTINGS) }
                                )
                            }

                            BrowserSheet.BOOKMARKS -> {
                                BookmarksScreen(
                                    bookmarks = bookmarks,
                                    onOpenUrl = viewModel::navigateTo,
                                    onDeleteBookmark = viewModel::deleteBookmark,
                                    onDismiss = viewModel::closeSheet
                                )
                            }

                            BrowserSheet.HISTORY -> {
                                HistoryScreen(
                                    history = history,
                                    onOpenUrl = viewModel::navigateTo,
                                    onDeleteHistoryItem = viewModel::deleteHistoryItem,
                                    onClearAll = viewModel::clearHistory,
                                    onDismiss = viewModel::closeSheet
                                )
                            }

                            BrowserSheet.DOWNLOADS -> {
                                DownloadsScreen(
                                    downloads = downloads,
                                    onOpenDownload = viewModel::openDownloadedFile,
                                    onDeleteDownload = viewModel::deleteDownloadRecord,
                                    onClearAll = viewModel::clearDownloadRecords,
                                    onDismiss = viewModel::closeSheet
                                )
                            }

                            BrowserSheet.READER -> {
                                ReaderModeScreen(
                                    article = uiState.readerArticle,
                                    isLoading = uiState.isReaderLoading,
                                    fontSizeSp = uiState.readerFontSizeSp,
                                    themePreset = uiState.readerTheme,
                                    onAdjustFontSize = viewModel::adjustReaderFontSize,
                                    onSelectTheme = viewModel::setReaderTheme,
                                    onDismiss = viewModel::closeSheet
                                )
                            }

                            BrowserSheet.ABOUT_SETTINGS -> {
                                AboutSettingsScreen(
                                    themeMode = uiState.themeMode,
                                    isNightLightEnabled = uiState.isNightLightEnabled,
                                    isDarkWebEnabled = uiState.isDarkWebEnabled,
                                    isAdBlockEnabled = uiState.isAdBlockEnabled,
                                    isDataSaverEnabled = uiState.isDataSaverEnabled,
                                    isScrollToolbarEnabled = uiState.isScrollToolbarEnabled,
                                    onSelectThemeMode = viewModel::setThemeMode,
                                    onToggleNightLight = viewModel::toggleNightLight,
                                    onToggleDarkWeb = viewModel::toggleDarkWeb,
                                    onToggleAdBlock = viewModel::toggleAdBlock,
                                    onToggleDataSaver = viewModel::toggleDataSaver,
                                    onToggleScrollToolbar = viewModel::toggleScrollToolbar,
                                    isCheckingUpdate = uiState.isCheckingUpdate,
                                    updateStatusMessage = uiState.updateStatusMessage,
                                    availableUpdate = uiState.availableUpdate,
                                    downloadState = uiState.updateDownloadState,
                                    canInstallPackages = canInstallPackages,
                                    onCheckUpdates = { viewModel.checkForUpdates(isManual = true) },
                                    onStartDownload = viewModel::startUpdateDownload,
                                    onInstallApk = { apkFile -> launchApkInstaller(apkFile) },
                                    onRequestInstallPermission = {
                                        val ready = uiState.updateDownloadState as? UpdateDownloadState.ReadyToInstall
                                        requestInstallPermissionOrLaunch(ready?.apkFile)
                                    },
                                    onDismiss = viewModel::closeSheet
                                )
                            }

                            BrowserSheet.NONE -> Unit
                        }

                        val updateMeta = uiState.availableUpdate
                        if (uiState.showUpdateDialog && updateMeta != null) {
                            UpdateAvailableDialog(
                                metadata = updateMeta,
                                downloadState = uiState.updateDownloadState,
                                canInstallPackages = canInstallPackages,
                                onDismiss = viewModel::dismissUpdateDialog,
                                onStartDownload = viewModel::startUpdateDownload,
                                onInstallApk = { apkFile -> launchApkInstaller(apkFile) },
                                onRequestInstallPermission = {
                                    val ready = uiState.updateDownloadState as? UpdateDownloadState.ReadyToInstall
                                    requestInstallPermissionOrLaunch(ready?.apkFile)
                                }
                            )
                        }

                        // Dedicated Incognito entry splash transition
                        IncognitoSplashOverlay(
                            visible = uiState.showIncognitoSplash && !uiState.isIncognitoPrivacyLocked,
                            onTapContinue = viewModel::dismissIncognitoSplash
                        )

                        // Privacy cover shown when switching apps while in Incognito
                        IncognitoPrivacyLockOverlay(
                            visible = uiState.isIncognitoPrivacyLocked,
                            onUnlock = viewModel::unlockIncognitoPrivacy,
                            onWipeAndExit = viewModel::wipeAllIncognitoTabs
                        )

                        // ChromeOS Night Light Warm Screen Filter Overlay (non-interactive)
                        if (nightLightAlpha > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color(0xFFFF8C00).copy(alpha = nightLightAlpha))
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) {
            viewModel.onAppFocusLost()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val url = intent.dataString
            if (!url.isNullOrBlank()) {
                viewModel.openNewTab(isIncognito = false, initialUrl = url)
            }
        }
    }
}

@Composable
private fun WebPageContainer(
    activeTab: BrowserTab,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    AndroidView(
        factory = { context ->
            FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
        },
        update = { container ->
            val targetWebView = viewModel.getOrCreateActiveWebView(activeTab)
            val currentChild = if (container.childCount > 0) container.getChildAt(0) else null
            if (currentChild !== targetWebView) {
                container.removeAllViews()
                (targetWebView.parent as? ViewGroup)?.removeView(targetWebView)
                container.addView(targetWebView)
            }
        },
        onRelease = { container ->
            container.removeAllViews()
        },
        modifier = modifier
    )
}

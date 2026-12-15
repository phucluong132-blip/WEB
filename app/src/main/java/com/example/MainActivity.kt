package com.example

import android.content.Intent
import android.os.Bundle
import android.view.View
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBarsPadding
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
import com.example.ui.components.BookmarksScreen
import com.example.ui.components.BottomBrowserBar
import com.example.ui.components.BrowserMenuSheet
import com.example.ui.components.DownloadsScreen
import com.example.ui.components.FindInPageBar
import com.example.ui.components.HistoryScreen
import com.example.ui.components.HomeScreen
import com.example.ui.components.IncognitoPrivacyLockOverlay
import com.example.ui.components.IncognitoSplashOverlay
import com.example.ui.components.IncognitoTopStatusBar
import com.example.ui.components.OmniboxSheet
import com.example.ui.components.TabSwitcherSheet
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.theme.ProvideVeloResponsiveMetrics
import com.example.ui.theme.VeloBrowserTheme
import com.example.update.AppUpdater
import com.example.update.UpdateDownloadState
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

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                if (activeTab.isHome) {
                                    HomeScreen(
                                        isIncognito = activeTab.isIncognito,
                                        speedDials = speedDials,
                                        onOpenSearch = { viewModel.openSheet(BrowserSheet.OMNIBOX) },
                                        onSpeedDialClick = { dial -> viewModel.navigateTo(dial.url) },
                                        onSaveSpeedDial = viewModel::saveSpeedDial,
                                        onDeleteSpeedDial = viewModel::deleteSpeedDial
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(if (!activeTab.isIncognito) Modifier.statusBarsPadding() else Modifier)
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

                            if (uiState.activeSheet == BrowserSheet.NONE && !isImeVisible) {
                                BottomBrowserBar(
                                    activeTab = activeTab,
                                    tabCount = uiState.tabs.size,
                                    onBackClick = { viewModel.goBack() },
                                    onHomeClick = { viewModel.goHome() },
                                    onOmniboxClick = { viewModel.openSheet(BrowserSheet.OMNIBOX) },
                                    onTabsClick = { viewModel.openSheet(BrowserSheet.TAB_SWITCHER) },
                                    onMenuClick = { viewModel.openSheet(BrowserSheet.MENU) }
                                )
                            }
                        }

                        SnackbarHost(
                            hostState = snackbarHostState,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                        )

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
                                    isIncognito = activeTab.isIncognito,
                                    onQueryChange = viewModel::updateOmniboxQuery,
                                    onSubmit = viewModel::navigateTo,
                                    onDismiss = viewModel::closeSheet
                                )
                            }

                            BrowserSheet.MENU -> {
                                BrowserMenuSheet(
                                    activeTab = activeTab,
                                    themeMode = uiState.themeMode,
                                    isBookmarked = isBookmarked,
                                    isAdBlockEnabled = uiState.isAdBlockEnabled,
                                    isDataSaverEnabled = uiState.isDataSaverEnabled,
                                    totalAdsBlocked = uiState.totalAdsBlocked,
                                    isCheckingUpdate = uiState.isCheckingUpdate,
                                    onDismiss = viewModel::closeSheet,
                                    onNewTab = { incognito -> viewModel.openNewTab(isIncognito = incognito) },
                                    onSelectThemeMode = viewModel::setThemeMode,
                                    onToggleBookmark = viewModel::toggleBookmarkForCurrentPage,
                                    onReload = viewModel::reloadOrStop,
                                    onClearCacheAndReload = viewModel::clearCacheAndReloadActiveTab,
                                    onOpenFindInPage = viewModel::openFindInPage,
                                    onWipeAllIncognito = viewModel::wipeAllIncognitoTabs,
                                    onToggleAdBlock = viewModel::toggleAdBlock,
                                    onToggleDataSaver = viewModel::toggleDataSaver,
                                    onOpenBookmarks = { viewModel.openSheet(BrowserSheet.BOOKMARKS) },
                                    onOpenHistory = { viewModel.openSheet(BrowserSheet.HISTORY) },
                                    onOpenDownloads = { viewModel.openSheet(BrowserSheet.DOWNLOADS) },
                                    onCheckUpdates = { viewModel.checkForUpdates(isManual = true) }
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

                        IncognitoSplashOverlay(
                            visible = uiState.showIncognitoSplash && !uiState.isIncognitoPrivacyLocked,
                            onTapContinue = viewModel::dismissIncognitoSplash
                        )

                        IncognitoPrivacyLockOverlay(
                            visible = uiState.isIncognitoPrivacyLocked,
                            onUnlock = viewModel::unlockIncognitoPrivacy,
                            onWipeAndExit = viewModel::wipeAllIncognitoTabs
                        )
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
    // Re-read renderGeneration so Compose re-attaches freshly recovered WebViews immediately
    val renderGen = activeTab.renderGeneration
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
            @Suppress("UNUSED_VARIABLE")
            val generationTrigger = renderGen
            val targetWebView = viewModel.getOrCreateActiveWebView(activeTab)
            val currentChild = if (container.childCount > 0) container.getChildAt(0) else null
            if (currentChild !== targetWebView) {
                container.removeAllViews()
                (targetWebView.parent as? ViewGroup)?.removeView(targetWebView)
                container.addView(targetWebView)
            }
            targetWebView.visibility = View.VISIBLE
            targetWebView.onResume()
            targetWebView.resumeTimers()
        },
        onRelease = { container ->
            // Detach only — WebView lifecycle is owned by WebViewPoolManager, never destroyed on recomposition
            container.removeAllViews()
        },
        modifier = modifier
    )
}

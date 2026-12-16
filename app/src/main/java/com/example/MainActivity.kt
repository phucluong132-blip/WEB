package com.example

import android.app.PictureInPictureParams
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.example.browser.BrowserSheet
import com.example.browser.BrowserTab
import com.example.browser.IncognitoBiometricHelper
import com.example.browser.TabFilter
import com.example.ui.BrowserViewModel
import com.example.ui.components.BookmarksScreen
import com.example.ui.components.BottomBrowserBar
import com.example.ui.components.BrowserMenuSheet
import com.example.ui.components.ClearBrowsingDataDialog
import com.example.ui.components.DownloadsScreen
import com.example.ui.components.FindInPageBar
import com.example.ui.components.HistoryScreen
import com.example.ui.components.HomeScreen
import com.example.ui.components.IncognitoPrivacyLockOverlay
import com.example.ui.components.IncognitoSplashOverlay
import com.example.ui.components.LinkContextMenuDialog
import com.example.ui.components.OmniboxSheet
import com.example.ui.components.PageSecurityInfoDialog
import com.example.ui.components.QrScannerSheet
import com.example.ui.components.ReaderModeScreen
import com.example.ui.components.ShareLinkDialog
import com.example.ui.components.TabSwitcherSheet
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.theme.ProvideVeloResponsiveMetrics
import com.example.ui.theme.VeloBrowserTheme
import com.example.update.AppUpdater
import com.example.update.UpdateDownloadState
import java.io.File

class MainActivity : FragmentActivity() {

    private val viewModel: BrowserViewModel by viewModels()

    private var customVideoView by mutableStateOf<View?>(null)
    private var customViewCallback: WebChromeClient.CustomViewCallback? = null
    private var isInPipMode by mutableStateOf(false)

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
            val offlinePages by viewModel.offlinePages.collectAsStateWithLifecycle()
            val isBookmarked by viewModel.isCurrentPageBookmarked.collectAsStateWithLifecycle()

            val activeTab = uiState.activeTab
            val lifecycleOwner = LocalLifecycleOwner.current
            val snackbarHostState = remember { SnackbarHostState() }
            val context = LocalContext.current

            DisposableEffect(Unit) {
                viewModel.onShowFullscreenVideo = { view, callback ->
                    enterFullscreenVideo(view, callback)
                }
                viewModel.onHideFullscreenVideo = {
                    exitFullscreenVideo(invokeCallback = false)
                }
                onDispose {
                    viewModel.onShowFullscreenVideo = null
                    viewModel.onHideFullscreenVideo = null
                }
            }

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

            fun triggerIncognitoUnlock() {
                if (viewModel.uiState.value.isIncognitoLockEnabled) {
                    IncognitoBiometricHelper.promptUnlock(
                        activity = this@MainActivity,
                        onSuccess = { viewModel.unlockIncognitoPrivacy() },
                        onFallbackDirectUnlock = { viewModel.unlockIncognitoPrivacy() },
                        onError = { err -> viewModel.showMessage(err) }
                    )
                } else {
                    viewModel.unlockIncognitoPrivacy()
                }
            }

            var autoPromptedForCurrentLock by remember { mutableStateOf(false) }

            LaunchedEffect(uiState.isIncognitoPrivacyLocked) {
                if (!uiState.isIncognitoPrivacyLocked) {
                    autoPromptedForCurrentLock = false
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
                    val inPip = Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && isInPictureInPictureMode
                    when (event) {
                        Lifecycle.Event.ON_PAUSE -> {
                            if (!inPip) {
                                viewModel.onAppPaused()
                            }
                        }
                        Lifecycle.Event.ON_STOP -> {
                            if (!inPip) {
                                viewModel.onAppBackgrounded()
                            }
                        }
                        Lifecycle.Event.ON_RESUME -> {
                            canInstallPackages = AppUpdater.canRequestPackageInstalls(context)
                            viewModel.onAppResumed()
                            val snapshot = viewModel.uiState.value
                            if (snapshot.isIncognitoPrivacyLocked &&
                                snapshot.isIncognitoLockEnabled &&
                                !autoPromptedForCurrentLock
                            ) {
                                autoPromptedForCurrentLock = true
                                triggerIncognitoUnlock()
                            }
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

            val isIncognitoContext = (activeTab.isIncognito && !activeTab.isHome) ||
                uiState.isIncognitoPrivacyLocked ||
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
                    enabled = customVideoView != null ||
                        uiState.isIncognitoPrivacyLocked ||
                        uiState.activeSheet != BrowserSheet.NONE ||
                        uiState.isFindInPageVisible ||
                        !activeTab.isHome
                ) {
                    when {
                        customVideoView != null -> exitFullscreenVideo(invokeCallback = true)
                        uiState.isIncognitoPrivacyLocked -> Unit
                        else -> viewModel.goBack()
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
                                        onOpenQrScanner = { viewModel.openSheet(BrowserSheet.QR_SCANNER) },
                                        onWipeAllIncognito = viewModel::wipeAllIncognitoTabs,
                                        onSpeedDialClick = { dial -> viewModel.navigateTo(dial.url) },
                                        onSaveSpeedDial = viewModel::saveSpeedDial,
                                        onDeleteSpeedDial = viewModel::deleteSpeedDial
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(
                                                if (!isInPipMode && customVideoView == null) {
                                                    Modifier.statusBarsPadding()
                                                } else {
                                                    Modifier
                                                }
                                            )
                                    ) {
                                        WebPageContainer(
                                            activeTab = activeTab,
                                            swipeRefreshEnabled = !isInPipMode && customVideoView == null,
                                            viewModel = viewModel,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = uiState.isFindInPageVisible && !isInPipMode,
                                            enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { -it / 2 },
                                            exit = fadeOut(tween(120)) + slideOutVertically(tween(150)) { -it / 2 },
                                            modifier = Modifier.align(Alignment.TopCenter)
                                        ) {
                                            FindInPageBar(
                                                query = uiState.findQuery,
                                                activeMatchIndex = uiState.findActiveMatchIndex,
                                                totalMatches = uiState.findTotalMatches,
                                                onQueryChange = viewModel::updateFindQuery,
                                                onFindPrevious = { viewModel.findNextMatch(forward = false) },
                                                onFindNext = { viewModel.findNextMatch(forward = true) },
                                                onClose = viewModel::closeFindInPage
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = uiState.activeSheet == BrowserSheet.NONE &&
                                    !isImeVisible &&
                                    !isInPipMode &&
                                    customVideoView == null,
                                enter = fadeIn(tween(150)) + slideInVertically(tween(180)) { it / 2 },
                                exit = fadeOut(tween(120)) + slideOutVertically(tween(150)) { it / 2 }
                            ) {
                                BottomBrowserBar(
                                    activeTab = activeTab,
                                    tabCount = uiState.tabs.size,
                                    onBackClick = { viewModel.goBack() },
                                    onHomeClick = { viewModel.goHome() },
                                    onOmniboxClick = { viewModel.openSheet(BrowserSheet.OMNIBOX) },
                                    onQrScanClick = { viewModel.openSheet(BrowserSheet.QR_SCANNER) },
                                    onSwipeAdjacentTab = viewModel::switchAdjacentTab,
                                    onTabsClick = { viewModel.openSheet(BrowserSheet.TAB_SWITCHER) },
                                    onMenuClick = { viewModel.openSheet(BrowserSheet.MENU) }
                                )
                            }
                        }

                        AnimatedContent(
                            targetState = uiState.activeSheet,
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 16 }) togetherWith
                                    fadeOut(tween(140))
                            },
                            label = "browser_sheet_transition"
                        ) { sheet ->
                            when (sheet) {
                                BrowserSheet.TAB_SWITCHER -> {
                                    TabSwitcherSheet(
                                        tabs = uiState.tabs,
                                        activeTabId = uiState.activeTabId,
                                        tabFilter = uiState.tabFilter,
                                        recentlyClosedTabs = uiState.recentlyClosedTabs,
                                        onFilterChange = viewModel::setTabFilter,
                                        onSelectTab = viewModel::selectTab,
                                        onCloseTab = viewModel::closeTab,
                                        onReopenLastClosed = viewModel::reopenLastClosedTab,
                                        onNewTab = { incognito -> viewModel.openNewTab(isIncognito = incognito) },
                                        onCloseAllTabs = viewModel::closeAllTabs,
                                        onWipeAllIncognito = viewModel::wipeAllIncognitoTabs,
                                        onDismiss = viewModel::closeSheet
                                    )
                                }

                                BrowserSheet.OMNIBOX -> {
                                    OmniboxSheet(
                                        query = uiState.omniboxQuery,
                                        searchEngine = uiState.searchEngine,
                                        searchSuggestions = uiState.searchSuggestions,
                                        historySuggestions = uiState.omniboxSuggestions,
                                        recentHistory = history,
                                        bookmarks = bookmarks,
                                        isIncognito = activeTab.isIncognito,
                                        onQueryChange = viewModel::updateOmniboxQuery,
                                        onOpenQrScanner = { viewModel.openSheet(BrowserSheet.QR_SCANNER) },
                                        onSubmit = viewModel::navigateTo,
                                        onDismiss = viewModel::closeSheet
                                    )
                                }

                                BrowserSheet.MENU -> {
                                    BrowserMenuSheet(
                                        activeTab = activeTab,
                                        themeMode = uiState.themeMode,
                                        searchEngine = uiState.searchEngine,
                                        textZoomPercent = uiState.textZoomPercent,
                                        isBookmarked = isBookmarked,
                                        isAdBlockEnabled = uiState.isAdBlockEnabled,
                                        isDataSaverEnabled = uiState.isDataSaverEnabled,
                                        isCookieBannerBlockEnabled = uiState.isCookieBannerBlockEnabled,
                                        isForceZoomEnabled = uiState.isForceZoomEnabled,
                                        isHttpsOnlyEnabled = uiState.isHttpsOnlyEnabled,
                                        isBlockThirdPartyCookiesEnabled = uiState.isBlockThirdPartyCookiesEnabled,
                                        isIncognitoLockEnabled = uiState.isIncognitoLockEnabled,
                                        autoClearOnExit = uiState.autoClearOnExit,
                                        totalAdsBlocked = uiState.totalAdsBlocked,
                                        hasRecentlyClosedTabs = uiState.recentlyClosedTabs.isNotEmpty(),
                                        isCheckingUpdate = uiState.isCheckingUpdate,
                                        initialSettingsPanel = uiState.openSettingsInMenu,
                                        onDismiss = viewModel::closeSheet,
                                        onNewTab = { incognito -> viewModel.openNewTab(isIncognito = incognito) },
                                        onReopenLastClosedTab = viewModel::reopenLastClosedTab,
                                        onOpenQrScanner = { viewModel.openSheet(BrowserSheet.QR_SCANNER) },
                                        onBackWeb = { viewModel.navigateWebBack() },
                                        onForwardWeb = { viewModel.goForward() },
                                        onSelectThemeMode = viewModel::setThemeMode,
                                        onSelectSearchEngine = viewModel::setSearchEngine,
                                        onChangeTextZoom = viewModel::setTextZoomPercent,
                                        onToggleBookmark = viewModel::toggleBookmarkForCurrentPage,
                                        onReload = viewModel::reloadOrStop,
                                        onClearCacheAndReload = viewModel::clearCacheAndReloadActiveTab,
                                        onOpenReaderMode = viewModel::openReaderMode,
                                        onSaveOffline = viewModel::saveCurrentPageOffline,
                                        onTranslatePage = viewModel::translateCurrentPageToVietnamese,
                                        onShareLink = viewModel::openShareDialog,
                                        onOpenPageInfo = viewModel::openPageInfoDialog,
                                        onToggleDesktopMode = viewModel::toggleDesktopMode,
                                        onOpenFindInPage = viewModel::openFindInPage,
                                        onWipeAllIncognito = viewModel::wipeAllIncognitoTabs,
                                        onOpenClearDataDialog = viewModel::openClearDataDialog,
                                        onToggleAdBlock = viewModel::toggleAdBlock,
                                        onToggleDataSaver = viewModel::toggleDataSaver,
                                        onToggleCookieBannerBlock = viewModel::toggleCookieBannerBlock,
                                        onToggleForceZoom = viewModel::toggleForceZoom,
                                        onToggleHttpsOnly = viewModel::toggleHttpsOnly,
                                        onToggleBlockThirdPartyCookies = viewModel::toggleBlockThirdPartyCookies,
                                        onToggleIncognitoLock = viewModel::toggleIncognitoLock,
                                        onToggleAutoClearOnExit = viewModel::toggleAutoClearOnExit,
                                        onOpenBookmarks = { viewModel.openSheet(BrowserSheet.BOOKMARKS) },
                                        onOpenHistory = { viewModel.openSheet(BrowserSheet.HISTORY) },
                                        onOpenDownloads = { viewModel.openSheet(BrowserSheet.DOWNLOADS) },
                                        onCheckUpdates = { viewModel.checkForUpdates(isManual = true) }
                                    )
                                }

                                BrowserSheet.BOOKMARKS -> {
                                    BookmarksScreen(
                                        bookmarks = bookmarks,
                                        offlinePages = offlinePages,
                                        onOpenUrl = viewModel::navigateTo,
                                        onDeleteBookmark = viewModel::deleteBookmark,
                                        onOpenOfflinePage = viewModel::openOfflinePage,
                                        onDeleteOfflinePage = viewModel::deleteOfflinePage,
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
                                        offlinePages = offlinePages,
                                        onOpenDownload = viewModel::openDownloadedFile,
                                        onDeleteDownload = viewModel::deleteDownloadRecord,
                                        onOpenOfflinePage = viewModel::openOfflinePage,
                                        onDeleteOfflinePage = viewModel::deleteOfflinePage,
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

                                BrowserSheet.QR_SCANNER -> {
                                    QrScannerSheet(
                                        onQrScanned = { scannedText ->
                                            viewModel.navigateTo(scannedText)
                                        },
                                        onDismiss = viewModel::closeSheet
                                    )
                                }

                                BrowserSheet.NONE -> Unit
                            }
                        }

                        val fullscreenVideoView = customVideoView
                        if (fullscreenVideoView != null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black)
                            ) {
                                AndroidView(
                                    factory = { ctx ->
                                        FrameLayout(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                        }
                                    },
                                    update = { container ->
                                        if (container.childCount == 0 || container.getChildAt(0) !== fullscreenVideoView) {
                                            container.removeAllViews()
                                            (fullscreenVideoView.parent as? ViewGroup)?.removeView(fullscreenVideoView)
                                            container.addView(fullscreenVideoView)
                                        }
                                    },
                                    onRelease = { container ->
                                        container.removeAllViews()
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        if (uiState.showShareDialog && !activeTab.isHome && activeTab.url.isNotBlank()) {
                            ShareLinkDialog(
                                title = activeTab.title,
                                url = activeTab.url,
                                onShareExternal = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                                        putExtra(Intent.EXTRA_TEXT, activeTab.url)
                                    }
                                    startActivity(Intent.createChooser(shareIntent, "Chia sẻ liên kết"))
                                },
                                onCopyUrl = {
                                    copyToClipboard(context, activeTab.url)
                                    viewModel.showMessage("Đã sao chép liên kết")
                                },
                                onDismiss = viewModel::dismissShareDialog
                            )
                        }

                        val longPressedUrl = uiState.longPressedLinkUrl
                        if (!longPressedUrl.isNullOrBlank()) {
                            LinkContextMenuDialog(
                                linkUrl = longPressedUrl,
                                onOpenNewTab = { url ->
                                    viewModel.openNewTab(isIncognito = activeTab.isIncognito, initialUrl = url)
                                },
                                onOpenIncognitoTab = { url ->
                                    viewModel.openNewTab(isIncognito = true, initialUrl = url)
                                },
                                onCopyUrl = { url ->
                                    copyToClipboard(context, url)
                                    viewModel.showMessage("Đã sao chép liên kết")
                                },
                                onDownloadUrl = { url ->
                                    viewModel.startDownload(url = url, isIncognito = activeTab.isIncognito)
                                },
                                onDismiss = viewModel::dismissLinkContextMenu
                            )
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

                        if (uiState.showClearDataDialog) {
                            ClearBrowsingDataDialog(
                                onConfirmClear = viewModel::clearSelectedBrowsingData,
                                onDismiss = viewModel::dismissClearDataDialog
                            )
                        }

                        if (uiState.showPageInfoDialog && !activeTab.isHome && activeTab.url.isNotBlank()) {
                            PageSecurityInfoDialog(
                                tab = activeTab,
                                isAdBlockEnabled = uiState.isAdBlockEnabled,
                                isHttpsOnlyEnabled = uiState.isHttpsOnlyEnabled,
                                isBlockThirdPartyCookiesEnabled = uiState.isBlockThirdPartyCookiesEnabled,
                                onOpenSettings = viewModel::openSettingsInMenu,
                                onDismiss = viewModel::dismissPageInfoDialog
                            )
                        }

                        if (!isInPipMode) {
                            SnackbarHost(
                                hostState = snackbarHostState,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .statusBarsPadding()
                            )
                        }

                        IncognitoSplashOverlay(
                            visible = uiState.showIncognitoSplash && !uiState.isIncognitoPrivacyLocked,
                            onTapContinue = viewModel::dismissIncognitoSplash
                        )

                        IncognitoPrivacyLockOverlay(
                            visible = uiState.isIncognitoPrivacyLocked,
                            onUnlock = ::triggerIncognitoUnlock,
                            onWipeAndExit = viewModel::wipeAllIncognitoTabs
                        )
                    }
                }
            }
        }
    }

    private fun enterFullscreenVideo(view: View, callback: WebChromeClient.CustomViewCallback) {
        customVideoView = view
        customViewCallback = callback
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun exitFullscreenVideo(invokeCallback: Boolean) {
        val cb = customViewCallback
        customVideoView = null
        customViewCallback = null
        viewModel.setFullscreenVideoState(false)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
        controller.show(WindowInsetsCompat.Type.systemBars())
        window.decorView.requestApplyInsets()
        if (invokeCallback) {
            runCatching { cb?.onCustomViewHidden() }
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val active = viewModel.uiState.value.activeTab
            if (!active.isIncognito && viewModel.isActiveWebVideoPlaying()) {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                runCatching { enterPictureInPictureMode(params) }
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
    }

    override fun onDestroy() {
        if (isFinishing) {
            viewModel.performExitCleanupIfConfigured()
        }
        super.onDestroy()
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

    private fun copyToClipboard(context: Context, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        cm.setPrimaryClip(ClipData.newPlainText("Velo Link", text))
    }
}

@Composable
private fun WebPageContainer(
    activeTab: BrowserTab,
    swipeRefreshEnabled: Boolean,
    viewModel: BrowserViewModel,
    modifier: Modifier = Modifier
) {
    val renderGen = activeTab.renderGeneration
    val currentActiveTab by rememberUpdatedState(activeTab)
    AndroidView(
        factory = { context ->
            val contentFrame = FrameLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            SwipeRefreshLayout(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                tag = contentFrame
                addView(contentFrame)
                setOnChildScrollUpCallback { _, _ ->
                    val wv = if (contentFrame.childCount > 0) contentFrame.getChildAt(0) as? WebView else null
                    wv != null && (wv.canScrollVertically(-1) || wv.scrollY > 0)
                }
                setOnRefreshListener {
                    if (currentActiveTab.isHome) {
                        isRefreshing = false
                    } else {
                        viewModel.reloadActiveTab()
                    }
                }
            }
        },
        update = { swipeLayout ->
            val contentFrame = swipeLayout.tag as? FrameLayout ?: return@AndroidView
            swipeLayout.isEnabled = swipeRefreshEnabled
            if ((!activeTab.isLoading || activeTab.progress >= 95) && swipeLayout.isRefreshing) {
                swipeLayout.isRefreshing = false
            }

            val targetWebView = viewModel.getOrCreateActiveWebView(activeTab)
            val currentChild = if (contentFrame.childCount > 0) contentFrame.getChildAt(0) else null
            val desiredAttachKey = "${targetWebView.hashCode()}_$renderGen"
            val needsReattach = currentChild !== targetWebView || contentFrame.tag != desiredAttachKey
            if (needsReattach) {
                if (currentChild !== targetWebView) {
                    contentFrame.removeAllViews()
                    (targetWebView.parent as? ViewGroup)?.removeView(targetWebView)
                    contentFrame.addView(
                        targetWebView,
                        FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    )
                }
                contentFrame.tag = desiredAttachKey
                targetWebView.visibility = View.VISIBLE
                targetWebView.onResume()
                targetWebView.resumeTimers()
                if (contentFrame.width > 0 && contentFrame.height > 0 &&
                    (targetWebView.width != contentFrame.width || targetWebView.height != contentFrame.height)
                ) {
                    targetWebView.forceLayout()
                    contentFrame.forceLayout()
                    val wSpec = View.MeasureSpec.makeMeasureSpec(contentFrame.width, View.MeasureSpec.EXACTLY)
                    val hSpec = View.MeasureSpec.makeMeasureSpec(contentFrame.height, View.MeasureSpec.EXACTLY)
                    contentFrame.measure(wSpec, hSpec)
                    contentFrame.layout(contentFrame.left, contentFrame.top, contentFrame.right, contentFrame.bottom)
                } else {
                    contentFrame.requestLayout()
                    targetWebView.requestLayout()
                }
                targetWebView.invalidate()
            } else if (targetWebView.visibility != View.VISIBLE) {
                targetWebView.visibility = View.VISIBLE
            }

            if (viewModel.hasPendingWebViewLoad(activeTab.id)) {
                val flushedNow = viewModel.flushPendingWebViewLoad(activeTab, targetWebView)
                if (!flushedNow) {
                    (targetWebView.getTag(R.id.velo_webview_flush_tag) as? Runnable)?.run()
                    var cleanupListeners: Runnable? = null
                    val tryComplete = {
                        if (targetWebView.isAttachedToWindow &&
                            contentFrame.width > 0 &&
                            contentFrame.height > 0
                        ) {
                            if (targetWebView.width <= 0 || targetWebView.height <= 0) {
                                targetWebView.forceLayout()
                                contentFrame.forceLayout()
                                val wSpec = View.MeasureSpec.makeMeasureSpec(contentFrame.width, View.MeasureSpec.EXACTLY)
                                val hSpec = View.MeasureSpec.makeMeasureSpec(contentFrame.height, View.MeasureSpec.EXACTLY)
                                contentFrame.measure(wSpec, hSpec)
                                contentFrame.layout(contentFrame.left, contentFrame.top, contentFrame.right, contentFrame.bottom)
                            }
                            cleanupListeners?.run()
                            viewModel.flushPendingWebViewLoad(currentActiveTab, targetWebView)
                        }
                    }
                    val layoutListener = object : View.OnLayoutChangeListener {
                        override fun onLayoutChange(
                            v: View,
                            left: Int,
                            top: Int,
                            right: Int,
                            bottom: Int,
                            oldLeft: Int,
                            oldTop: Int,
                            oldRight: Int,
                            oldBottom: Int
                        ) {
                            if (right - left > 0 && bottom - top > 0) {
                                v.post { tryComplete() }
                            }
                        }
                    }
                    val attachListener = object : View.OnAttachStateChangeListener {
                        override fun onViewAttachedToWindow(v: View) {
                            v.post { tryComplete() }
                        }

                        override fun onViewDetachedFromWindow(v: View) = Unit
                    }
                    cleanupListeners = Runnable {
                        contentFrame.removeOnLayoutChangeListener(layoutListener)
                        targetWebView.removeOnLayoutChangeListener(layoutListener)
                        targetWebView.removeOnAttachStateChangeListener(attachListener)
                        targetWebView.setTag(R.id.velo_webview_flush_tag, null)
                    }
                    targetWebView.setTag(R.id.velo_webview_flush_tag, cleanupListeners)
                    contentFrame.addOnLayoutChangeListener(layoutListener)
                    targetWebView.addOnLayoutChangeListener(layoutListener)
                    targetWebView.addOnAttachStateChangeListener(attachListener)
                    targetWebView.post { tryComplete() }
                }
            }
        },
        onRelease = { swipeLayout ->
            swipeLayout.isRefreshing = false
            val contentFrame = swipeLayout.tag as? FrameLayout
            if (contentFrame != null && contentFrame.childCount > 0) {
                val child = contentFrame.getChildAt(0)
                (child?.getTag(R.id.velo_webview_flush_tag) as? Runnable)?.run()
            }
            contentFrame?.tag = null
            // Detach only — WebView lifecycle is owned by WebViewPoolManager, never destroyed on recomposition
            contentFrame?.removeAllViews()
        },
        modifier = modifier
    )
}

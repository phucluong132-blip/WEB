package com.example.ui

import android.app.Application
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.view.View
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.browser.BrowserSheet
import com.example.browser.BrowserTab
import com.example.browser.ClosedTabEntry
import com.example.browser.IncognitoCookieIsolator
import com.example.browser.ReaderArticle
import com.example.browser.ReaderThemePreset
import com.example.browser.SearchEngine
import com.example.browser.SearchSuggestHelper
import com.example.browser.TabFilter
import com.example.browser.UrlUtils
import com.example.browser.WebViewEventCallbacks
import com.example.browser.WebViewPoolManager
import com.example.data.local.BookmarkEntity
import com.example.data.local.BrowserDatabase
import com.example.data.local.BrowserPreferences
import com.example.data.local.BrowserRepository
import com.example.data.local.DownloadEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.OfflinePageEntity
import com.example.data.local.SpeedDialEntity
import com.example.ui.theme.ChromeOsThemeMode
import com.example.update.AppUpdater
import com.example.update.UpdateCheckResult
import com.example.update.UpdateDownloadState
import com.example.update.UpdateMetadata
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = tabs.first().id,
    val activeSheet: BrowserSheet = BrowserSheet.NONE,
    val tabFilter: TabFilter = TabFilter.NORMAL,
    val isAdBlockEnabled: Boolean = true,
    val isDataSaverEnabled: Boolean = false,
    val isCookieBannerBlockEnabled: Boolean = true,
    val isForceZoomEnabled: Boolean = true,
    val isHttpsOnlyEnabled: Boolean = true,
    val isBlockThirdPartyCookiesEnabled: Boolean = true,
    val textZoomPercent: Int = 100,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val isIncognitoLockEnabled: Boolean = true,
    val autoClearOnExit: Boolean = false,
    val totalAdsBlocked: Long = 0L,
    val recentlyClosedTabs: List<ClosedTabEntry> = emptyList(),
    val isFindInPageVisible: Boolean = false,
    val findQuery: String = "",
    val findActiveMatchIndex: Int = 0,
    val findTotalMatches: Int = 0,
    val omniboxQuery: String = "",
    val omniboxSuggestions: List<HistoryEntity> = emptyList(),
    val searchSuggestions: List<String> = emptyList(),
    val readerArticle: ReaderArticle? = null,
    val isReaderLoading: Boolean = false,
    val readerFontSizeSp: Int = 17,
    val readerTheme: ReaderThemePreset = ReaderThemePreset.LIGHT,
    val showShareDialog: Boolean = false,
    val showClearDataDialog: Boolean = false,
    val showPageInfoDialog: Boolean = false,
    val openSettingsInMenu: Boolean = false,
    val longPressedLinkUrl: String? = null,
    val isFullscreenVideo: Boolean = false,
    val snackbarMessage: String? = null,
    val availableUpdate: UpdateMetadata? = null,
    val showUpdateDialog: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateStatusMessage: String? = null,
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val pendingAutoInstallFile: File? = null,
    val showIncognitoSplash: Boolean = false,
    val isIncognitoPrivacyLocked: Boolean = false,
    val themeMode: ChromeOsThemeMode = ChromeOsThemeMode.SYSTEM
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = BrowserPreferences(appContext)
    private val repository = BrowserRepository(BrowserDatabase.getInstance(appContext))
    private val cookieIsolator = IncognitoCookieIsolator(appContext)

    private val ioCleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pendingAdsByTab = ConcurrentHashMap<String, AtomicInteger>()
    private val pendingAdsTotal = AtomicLong(0L)
    private var adFlushJob: Job? = null

    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var splashDismissJob: Job? = null
    private var omniboxSuggestJob: Job? = null

    var onShowFullscreenVideo: ((View, WebChromeClient.CustomViewCallback) -> Unit)? = null
    var onHideFullscreenVideo: (() -> Unit)? = null

    private val initialTab = BrowserTab()
    private val _uiState = MutableStateFlow(
        BrowserUiState(
            tabs = listOf(initialTab),
            activeTabId = initialTab.id,
            isAdBlockEnabled = prefs.isAdBlockEnabled,
            isDataSaverEnabled = prefs.isDataSaverEnabled,
            isCookieBannerBlockEnabled = prefs.isCookieBannerBlockEnabled,
            isForceZoomEnabled = prefs.isForceZoomEnabled,
            isHttpsOnlyEnabled = prefs.isHttpsOnlyEnabled,
            isBlockThirdPartyCookiesEnabled = prefs.isBlockThirdPartyCookiesEnabled,
            textZoomPercent = prefs.textZoomPercent,
            searchEngine = prefs.searchEngine,
            isIncognitoLockEnabled = prefs.isIncognitoLockEnabled,
            autoClearOnExit = prefs.autoClearOnExit,
            totalAdsBlocked = prefs.totalAdsBlocked,
            themeMode = prefs.themeMode
        )
    )
    val uiState: StateFlow<BrowserUiState> = _uiState.asStateFlow()

    val bookmarks: StateFlow<List<BookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val history: StateFlow<List<HistoryEntity>> = repository.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val speedDials: StateFlow<List<SpeedDialEntity>> = repository.speedDials
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = repository.downloads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val offlinePages: StateFlow<List<OfflinePageEntity>> = repository.offlinePages
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val isCurrentPageBookmarked: StateFlow<Boolean> = _uiState
        .map { state ->
            val tab = state.activeTab
            if (tab.isHome || tab.url.startsWith("file://", ignoreCase = true)) "" else tab.url
        }
        .distinctUntilChanged()
        .flatMapLatest { url ->
            if (url.isBlank()) flowOf(false) else repository.observeIsBookmarked(url)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val webViewCallbacks = object : WebViewEventCallbacks {
        override fun onPageStarted(
            tabId: String,
            url: String,
            canGoBack: Boolean,
            canGoForward: Boolean
        ) {
            updateTab(tabId) {
                it.copy(
                    url = url,
                    isHome = false,
                    isLoading = true,
                    progress = 10,
                    canGoBack = canGoBack,
                    canGoForward = canGoForward
                )
            }
        }

        override fun onPageFinished(
            tabId: String,
            url: String,
            title: String,
            canGoBack: Boolean,
            canGoForward: Boolean
        ) {
            flushPendingAdsCounts()
            var isIncognito = false
            updateTab(tabId) {
                isIncognito = it.isIncognito
                it.copy(
                    url = url,
                    title = title,
                    isHome = false,
                    isLoading = false,
                    progress = 100,
                    canGoBack = canGoBack,
                    canGoForward = canGoForward
                )
            }
            if (!isIncognito && url.isNotBlank()) {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.recordHistory(title, url)
                }
            }
        }

        override fun onProgressChanged(tabId: String, progress: Int) {
            updateTab(tabId) { current ->
                if (current.progress == progress && current.isLoading == (progress < 100)) {
                    current
                } else {
                    current.copy(
                        progress = progress,
                        isLoading = progress < 100
                    )
                }
            }
        }

        override fun onTitleReceived(tabId: String, title: String) {
            updateTab(tabId) { current ->
                if (current.title == title) current else current.copy(title = title)
            }
        }

        override fun onAdBlocked(tabId: String) {
            // Accumulate from WebView IO thread and flush in batches to avoid recomposition storms
            pendingAdsTotal.incrementAndGet()
            val counter = pendingAdsByTab.getOrPut(tabId) { AtomicInteger(0) }
            counter.incrementAndGet()
            if (adFlushJob?.isActive != true) {
                adFlushJob = viewModelScope.launch {
                    delay(350L)
                    flushPendingAdsCounts()
                }
            }
        }

        override fun onRendererCrashed(tabId: String, recoveryUrl: String) {
            var recoveredTab: BrowserTab? = null
            updateTab(tabId) { current ->
                val updated = current.copy(
                    url = recoveryUrl.ifBlank { current.url },
                    isLoading = !current.isHome,
                    progress = if (current.isHome) 0 else 15,
                    renderGeneration = current.renderGeneration + 1
                )
                recoveredTab = updated
                updated
            }
            val target = recoveredTab
            if (target != null && !target.isHome) {
                webViewPool.recoverAfterRendererGone(target, recoveryUrl)
            }
        }

        override fun onFindResults(tabId: String, activeMatchOrdinal: Int, numberOfMatches: Int) {
            if (tabId != _uiState.value.activeTabId) return
            _uiState.update {
                it.copy(
                    findActiveMatchIndex = if (numberOfMatches > 0) activeMatchOrdinal.coerceAtLeast(0) else 0,
                    findTotalMatches = numberOfMatches
                )
            }
        }

        override fun onDownloadRequested(
            tabId: String,
            isIncognito: Boolean,
            url: String,
            userAgent: String,
            contentDisposition: String,
            mimeType: String
        ) {
            startDownload(url, userAgent, contentDisposition, mimeType, isIncognito)
        }

        override fun onOpenUrlInNewTab(url: String, isIncognito: Boolean) {
            openNewTab(isIncognito = isIncognito, initialUrl = url)
        }

        override fun onCacheCleared() {
            showMessage("Đã dọn bộ nhớ đệm (tối đa 50MB)")
        }

        override fun onExternalAppFailed() {
            showMessage("Không tìm thấy ứng dụng phù hợp trên thiết bị")
        }

        override fun onShowCustomVideoView(view: View, callback: WebChromeClient.CustomViewCallback) {
            _uiState.update { it.copy(isFullscreenVideo = true) }
            onShowFullscreenVideo?.invoke(view, callback)
        }

        override fun onHideCustomVideoView() {
            _uiState.update { it.copy(isFullscreenVideo = false) }
            onHideFullscreenVideo?.invoke()
        }

        override fun onLinkLongPressed(tabId: String, url: String) {
            if (tabId == _uiState.value.activeTabId && url.isNotBlank()) {
                _uiState.update { it.copy(longPressedLinkUrl = url) }
            }
        }

        override fun onMainFrameLoadError(tabId: String) {
            updateTab(tabId) {
                it.copy(isLoading = false, progress = 100)
            }
        }
    }

    val webViewPool: WebViewPoolManager = WebViewPoolManager(
        context = appContext,
        isAdBlockEnabledProvider = { _uiState.value.isAdBlockEnabled },
        isDataSaverEnabledProvider = { _uiState.value.isDataSaverEnabled },
        isCookieBannerBlockEnabledProvider = { _uiState.value.isCookieBannerBlockEnabled },
        textZoomPercentProvider = { _uiState.value.textZoomPercent },
        isForceZoomEnabledProvider = { _uiState.value.isForceZoomEnabled },
        isHttpsOnlyEnabledProvider = { _uiState.value.isHttpsOnlyEnabled },
        isBlockThirdPartyCookiesProvider = { _uiState.value.isBlockThirdPartyCookiesEnabled },
        callbacks = webViewCallbacks
    )

    private val downloadCompleteReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val sysId = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
            if (sysId == -1L) return
            viewModelScope.launch(Dispatchers.IO) {
                val (sizeBytes, localPath) = WebViewPoolManager.queryDownloadMetadata(appContext, sysId)
                repository.updateDownloadCompletionBySystemId(
                    systemDownloadId = sysId,
                    status = "Hoàn tất",
                    fileSizeBytes = sizeBytes,
                    localPath = localPath
                )
            }
            showMessage("Đã tải xuống xong")
        }
    }

    init {
        cookieIsolator.restoreIfInterruptedInIncognito()
        if (prefs.autoClearOnExit && prefs.hasPendingExitCleanup) {
            prefs.hasPendingExitCleanup = false
            performCleanupWorkSyncOrAsync(clearToast = false)
        } else {
            webViewPool.enforceCacheLimitIfNeeded(force = true)
        }
        viewModelScope.launch(Dispatchers.IO) {
            repository.ensureDefaultSpeedDials()
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(downloadCompleteReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            appContext.registerReceiver(downloadCompleteReceiver, filter)
        }
        checkForUpdates(isManual = false)
    }

    fun warmUpWebViewEngine() {
        webViewPool.warmUpEngine()
    }

    fun getOrCreateActiveWebView(tab: BrowserTab): WebView {
        return webViewPool.getOrCreateWebView(tab)
    }

    fun hasPendingWebViewLoad(tabId: String): Boolean = webViewPool.hasPendingLoad(tabId)

    fun flushPendingWebViewLoad(tab: BrowserTab, webView: WebView): Boolean {
        return webViewPool.flushPendingLoadIfReady(tab, webView)
    }

    fun navigateTo(rawInput: String) {
        val state = _uiState.value
        val resolvedUrl = UrlUtils.resolveInputToUrl(rawInput, state.searchEngine)
        if (resolvedUrl.isBlank()) return
        val targetUrl = webViewPool.prepareInitialNavigationUrl(resolvedUrl)
        val current = state.activeTab
        omniboxSuggestJob?.cancel()
        webViewPool.clearFindInPage(current.id)
        updateTab(current.id) {
            it.copy(
                url = targetUrl,
                title = UrlUtils.extractDisplayDomain(targetUrl),
                isHome = false,
                isLoading = true,
                progress = 10
            )
        }
        _uiState.update {
            it.copy(
                activeSheet = BrowserSheet.NONE,
                omniboxQuery = "",
                omniboxSuggestions = emptyList(),
                searchSuggestions = emptyList(),
                isFindInPageVisible = false,
                findQuery = "",
                findActiveMatchIndex = 0,
                findTotalMatches = 0
            )
        }
        val updatedTab = _uiState.value.activeTab
        webViewPool.loadUrl(updatedTab, targetUrl)
    }

    fun goHome() {
        val current = _uiState.value.activeTab
        webViewPool.clearPendingLoad(current.id)
        webViewPool.clearFindInPage(current.id)
        webViewPool.getExisting(current.id)?.stopLoading()
        webViewPool.pauseTab(current.id)
        updateTab(current.id) {
            it.copy(
                isHome = true,
                title = if (it.isIncognito) "Tab ẩn danh" else "Trang chủ",
                url = "",
                isLoading = false,
                progress = 0
            )
        }
        _uiState.update {
            it.copy(
                activeSheet = BrowserSheet.NONE,
                isFindInPageVisible = false,
                findQuery = "",
                findActiveMatchIndex = 0,
                findTotalMatches = 0
            )
        }
    }

    fun goBack(): Boolean {
        val state = _uiState.value
        if (state.activeSheet != BrowserSheet.NONE) {
            closeSheet()
            return true
        }
        if (state.isFindInPageVisible) {
            closeFindInPage()
            return true
        }
        val tab = state.activeTab
        if (tab.isHome) return false
        val webView = webViewPool.getExisting(tab.id)
        return if (webView != null && webView.canGoBack()) {
            webView.goBack()
            true
        } else {
            goHome()
            true
        }
    }

    fun navigateWebBack(): Boolean {
        val state = _uiState.value
        val tab = state.activeTab
        _uiState.update {
            it.copy(
                activeSheet = BrowserSheet.NONE,
                openSettingsInMenu = false,
                isFindInPageVisible = false,
                findQuery = "",
                findActiveMatchIndex = 0,
                findTotalMatches = 0
            )
        }
        if (tab.isHome) return false
        val webView = webViewPool.getExisting(tab.id)
        return if (webView != null && webView.canGoBack()) {
            webView.goBack()
            true
        } else {
            goHome()
            true
        }
    }

    fun goForward(): Boolean {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return false
        val webView = webViewPool.getExisting(tab.id) ?: return false
        return if (webView.canGoForward()) {
            webView.goForward()
            true
        } else {
            false
        }
    }

    fun reloadOrStop() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        val webView = webViewPool.getExisting(tab.id) ?: return
        if (tab.isLoading) {
            webView.stopLoading()
            updateTab(tab.id) { it.copy(isLoading = false, progress = 100) }
        } else {
            webView.reload()
        }
    }

    fun reloadActiveTab() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) return
        val webView = webViewPool.getExisting(tab.id)
        if (webView == null) {
            if (tab.url.isNotBlank()) {
                webViewPool.loadUrl(tab, tab.url)
            } else {
                updateTab(tab.id) { it.copy(isLoading = false) }
            }
            return
        }
        if (webView.url.isNullOrBlank() && tab.url.isNotBlank()) {
            webViewPool.loadUrl(tab, tab.url)
        } else {
            webView.reload()
        }
    }

    fun setFullscreenVideoState(fullscreen: Boolean) {
        _uiState.update { it.copy(isFullscreenVideo = fullscreen) }
    }

    fun clearCacheAndReloadActiveTab() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) {
            webViewPool.clearAllCache()
        } else {
            webViewPool.clearCacheAndReload(tab.id)
        }
    }

    fun switchAdjacentTab(previous: Boolean) {
        val state = _uiState.value
        val sameModeTabs = state.tabs.filter { it.isIncognito == state.activeTab.isIncognito }
        if (sameModeTabs.size <= 1) return
        val currentIdx = sameModeTabs.indexOfFirst { it.id == state.activeTabId }
        if (currentIdx < 0) return
        val targetIdx = if (previous) currentIdx - 1 else currentIdx + 1
        if (targetIdx !in sameModeTabs.indices) return
        selectTab(sameModeTabs[targetIdx].id)
        val targetTab = _uiState.value.activeTab
        val label = if (targetTab.isHome) targetTab.title else UrlUtils.extractDisplayDomain(targetTab.url)
        showMessage("Chuyển sang tab: $label")
    }

    fun openNewTab(isIncognito: Boolean = false, initialUrl: String? = null) {
        val state = _uiState.value
        val wasIncognito = state.activeTab.isIncognito
        if (isIncognito) {
            enterIncognitoWithNormalBackup(state.tabs, showSplash = !wasIncognito)
        } else if (wasIncognito) {
            exitIncognitoSession()
        }

        val resolvedInitialUrl = initialUrl?.takeIf { it.isNotBlank() }?.let { raw ->
            webViewPool.prepareInitialNavigationUrl(raw)
        }.orEmpty()

        val newTab = BrowserTab(
            title = if (isIncognito) "Tab ẩn danh" else "Trang chủ",
            url = resolvedInitialUrl,
            isHome = resolvedInitialUrl.isBlank(),
            isIncognito = isIncognito
        )
        _uiState.update { current ->
            current.copy(
                tabs = current.tabs + newTab,
                activeTabId = newTab.id,
                activeSheet = BrowserSheet.NONE,
                tabFilter = if (isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL,
                isFindInPageVisible = false,
                findQuery = "",
                findActiveMatchIndex = 0,
                findTotalMatches = 0
            )
        }
        webViewPool.pauseInactiveExcept(newTab.id)
        if (resolvedInitialUrl.isNotBlank()) {
            webViewPool.loadUrl(newTab, resolvedInitialUrl)
        }
    }

    fun selectTab(tabId: String) {
        val state = _uiState.value
        val target = state.tabs.firstOrNull { it.id == tabId } ?: return
        val wasIncognito = state.activeTab.isIncognito
        webViewPool.clearFindInPage(state.activeTabId)
        if (target.isIncognito) {
            enterIncognitoWithNormalBackup(state.tabs, showSplash = !wasIncognito)
        } else if (wasIncognito) {
            exitIncognitoSession()
        }

        _uiState.update {
            it.copy(
                activeTabId = tabId,
                activeSheet = BrowserSheet.NONE,
                tabFilter = if (target.isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL,
                isFindInPageVisible = false,
                findQuery = "",
                findActiveMatchIndex = 0,
                findTotalMatches = 0
            )
        }
        webViewPool.pauseInactiveExcept(tabId)
    }

    fun closeTab(tabId: String) {
        val state = _uiState.value
        val currentTabs = state.tabs
        val target = currentTabs.firstOrNull { it.id == tabId } ?: return
        val closedEntry = if (!target.isIncognito && !target.isHome && target.url.isNotBlank()) {
            ClosedTabEntry(title = target.title, url = target.url)
        } else {
            null
        }
        val remaining = currentTabs.filterNot { it.id == tabId }
        val remainingIncognito = remaining.count { it.isIncognito }
        webViewPool.destroyTab(tabId, target.isIncognito, remainingIncognito)

        val updatedClosedStack = if (closedEntry != null) {
            (listOf(closedEntry) + state.recentlyClosedTabs).take(10)
        } else {
            state.recentlyClosedTabs
        }

        if (remaining.isEmpty()) {
            if (target.isIncognito) {
                exitIncognitoSession()
            }
            val freshTab = BrowserTab(
                isIncognito = false,
                title = "Trang chủ"
            )
            _uiState.update {
                it.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id,
                    tabFilter = TabFilter.NORMAL,
                    recentlyClosedTabs = updatedClosedStack
                )
            }
            if (target.isIncognito) {
                showMessage("Đã đóng & xóa phiên ẩn danh")
            }
        } else {
            val nextActive = if (state.activeTabId == tabId) {
                remaining.last().id
            } else {
                state.activeTabId
            }
            val nextTab = remaining.first { it.id == nextActive }
            if (remainingIncognito == 0 || !nextTab.isIncognito) {
                if (cookieIsolator.isIncognitoSessionActive) {
                    exitIncognitoSession()
                }
            } else if (nextTab.isIncognito && !state.activeTab.isIncognito) {
                enterIncognitoWithNormalBackup(currentTabs, showSplash = true)
            }

            _uiState.update {
                it.copy(
                    tabs = remaining,
                    activeTabId = nextActive,
                    tabFilter = if (nextTab.isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL,
                    recentlyClosedTabs = updatedClosedStack
                )
            }
            webViewPool.pauseInactiveExcept(nextActive)
        }
    }

    fun reopenLastClosedTab() {
        val currentStack = _uiState.value.recentlyClosedTabs
        val lastClosed = currentStack.firstOrNull()
        if (lastClosed == null) {
            showMessage("Không có tab nào vừa đóng gần đây")
            return
        }
        _uiState.update { it.copy(recentlyClosedTabs = currentStack.drop(1)) }
        openNewTab(isIncognito = false, initialUrl = lastClosed.url)
    }

    fun closeAllTabs(incognitoOnly: Boolean? = null) {
        val state = _uiState.value
        val currentTabs = state.tabs
        val newlyClosedNormal = currentTabs
            .filter { (incognitoOnly == null || it.isIncognito == incognitoOnly) && !it.isIncognito && !it.isHome && it.url.isNotBlank() }
            .map { ClosedTabEntry(title = it.title, url = it.url) }
        val updatedClosedStack = (newlyClosedNormal + state.recentlyClosedTabs).take(10)

        if (incognitoOnly == null) {
            val count = currentTabs.size
            webViewPool.destroyAll(clearIncognito = true)
            exitIncognitoSession()
            val freshTab = BrowserTab()
            _uiState.update {
                it.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id,
                    activeSheet = BrowserSheet.NONE,
                    tabFilter = TabFilter.NORMAL,
                    recentlyClosedTabs = updatedClosedStack
                )
            }
            showMessage("Đã đóng $count tab")
        } else {
            val toClose = currentTabs.filter { it.isIncognito == incognitoOnly }
            val toKeep = currentTabs.filter { it.isIncognito != incognitoOnly }
            toClose.forEach { tab ->
                webViewPool.destroyTab(
                    tab.id,
                    wasIncognito = tab.isIncognito,
                    remainingIncognitoCount = toKeep.count { it.isIncognito }
                )
            }
            val remainingIncognito = toKeep.count { it.isIncognito }
            if (remainingIncognito == 0) {
                exitIncognitoSession()
            }

            if (toKeep.isEmpty()) {
                val freshTab = BrowserTab(
                    isIncognito = false,
                    title = "Trang chủ"
                )
                _uiState.update {
                    it.copy(
                        tabs = listOf(freshTab),
                        activeTabId = freshTab.id,
                        activeSheet = BrowserSheet.NONE,
                        tabFilter = TabFilter.NORMAL,
                        recentlyClosedTabs = updatedClosedStack
                    )
                }
            } else {
                val activeStillExists = toKeep.any { it.id == state.activeTabId }
                val nextActive = if (activeStillExists) state.activeTabId else toKeep.last().id
                val nextTab = toKeep.first { t -> t.id == nextActive }
                if (!nextTab.isIncognito) {
                    exitIncognitoSession()
                }
                _uiState.update {
                    it.copy(
                        tabs = toKeep,
                        activeTabId = nextActive,
                        tabFilter = if (nextTab.isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL,
                        recentlyClosedTabs = updatedClosedStack
                    )
                }
                webViewPool.pauseInactiveExcept(nextActive)
            }
            if (incognitoOnly) {
                showMessage("Đã đóng & xóa ${toClose.size} tab ẩn danh")
            } else {
                showMessage("Đã đóng ${toClose.size} tab")
            }
        }
    }

    fun wipeAllIncognitoTabs() {
        val incognitoTabs = _uiState.value.tabs.filter { it.isIncognito }
        if (incognitoTabs.isEmpty()) {
            exitIncognitoSession()
            return
        }
        closeAllTabs(incognitoOnly = true)
    }

    fun dismissIncognitoSplash() {
        splashDismissJob?.cancel()
        _uiState.update { it.copy(showIncognitoSplash = false) }
    }

    fun unlockIncognitoPrivacy() {
        _uiState.update { it.copy(isIncognitoPrivacyLocked = false) }
    }

    private fun enterIncognitoWithNormalBackup(currentTabs: List<BrowserTab>, showSplash: Boolean) {
        if (!cookieIsolator.isIncognitoSessionActive) {
            val urlsToPreserve = (
                currentTabs.filter { !it.isIncognito && !it.isHome }.map { it.url } +
                    speedDials.value.map { it.url } +
                    history.value.take(30).map { it.url }
                ).filter { it.isNotBlank() }.distinct()
            cookieIsolator.enterIncognitoSession(urlsToPreserve)
        }
        if (showSplash) {
            splashDismissJob?.cancel()
            _uiState.update { it.copy(showIncognitoSplash = true) }
            splashDismissJob = viewModelScope.launch {
                delay(900L)
                _uiState.update { it.copy(showIncognitoSplash = false) }
            }
        }
    }

    private fun exitIncognitoSession() {
        splashDismissJob?.cancel()
        if (cookieIsolator.isIncognitoSessionActive) {
            cookieIsolator.exitIncognitoAndRestoreNormal()
        }
        _uiState.update {
            it.copy(
                showIncognitoSplash = false,
                isIncognitoPrivacyLocked = false
            )
        }
    }

    fun setTabFilter(filter: TabFilter) {
        _uiState.update { it.copy(tabFilter = filter) }
    }

    fun openSheet(sheet: BrowserSheet) {
        val current = _uiState.value.activeTab
        val initialQuery = if (sheet == BrowserSheet.OMNIBOX && !current.isHome) current.url else ""
        val filter = if (current.isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL
        _uiState.update {
            it.copy(
                activeSheet = sheet,
                openSettingsInMenu = false,
                omniboxQuery = initialQuery,
                omniboxSuggestions = emptyList(),
                searchSuggestions = emptyList(),
                tabFilter = filter
            )
        }
    }

    fun openSettingsInMenu() {
        val current = _uiState.value.activeTab
        val filter = if (current.isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL
        _uiState.update {
            it.copy(
                activeSheet = BrowserSheet.MENU,
                openSettingsInMenu = true,
                showPageInfoDialog = false,
                tabFilter = filter
            )
        }
    }

    fun closeSheet() {
        omniboxSuggestJob?.cancel()
        _uiState.update {
            it.copy(
                activeSheet = BrowserSheet.NONE,
                openSettingsInMenu = false,
                omniboxSuggestions = emptyList(),
                searchSuggestions = emptyList(),
                isReaderLoading = false
            )
        }
    }

    fun updateOmniboxQuery(query: String) {
        omniboxSuggestJob?.cancel()
        _uiState.update { it.copy(omniboxQuery = query) }
        val state = _uiState.value
        if (query.isBlank() || state.activeTab.isIncognito) {
            _uiState.update {
                it.copy(omniboxSuggestions = emptyList(), searchSuggestions = emptyList())
            }
            return
        }
        omniboxSuggestJob = viewModelScope.launch {
            val matches = kotlinx.coroutines.withContext(Dispatchers.IO) {
                repository.searchHistory(query)
            }
            _uiState.update { it.copy(omniboxSuggestions = matches) }
            delay(180L)
            val webSuggestions = SearchSuggestHelper.fetchSuggestions(query, _uiState.value.searchEngine)
            if (_uiState.value.omniboxQuery == query) {
                _uiState.update { it.copy(searchSuggestions = webSuggestions) }
            }
        }
    }

    fun toggleAdBlock() {
        val next = !_uiState.value.isAdBlockEnabled
        prefs.isAdBlockEnabled = next
        _uiState.update { it.copy(isAdBlockEnabled = next) }
        webViewPool.applyAdBlockToAll(next)
        showMessage(if (next) "Đã bật chặn quảng cáo & pop-up" else "Đã tắt chặn quảng cáo")
    }

    fun toggleDataSaver() {
        val next = !_uiState.value.isDataSaverEnabled
        prefs.isDataSaverEnabled = next
        _uiState.update { it.copy(isDataSaverEnabled = next) }
        webViewPool.applyDataSaverToAll(next)
        if (!next && !_uiState.value.activeTab.isHome) {
            reloadActiveTab()
        }
        showMessage(
            if (next) {
                "Đã bật Tiết kiệm 4G (chặn tải ảnh)"
            } else {
                "Đã tắt Tiết kiệm 4G (hiển thị ảnh)"
            }
        )
    }

    fun toggleCookieBannerBlock() {
        val next = !_uiState.value.isCookieBannerBlockEnabled
        prefs.isCookieBannerBlockEnabled = next
        _uiState.update { it.copy(isCookieBannerBlockEnabled = next) }
        webViewPool.applyCookieBannerBlockToAll(next)
        showMessage(if (next) "Đã bật ẩn thông báo Cookie" else "Đã tắt ẩn thông báo Cookie")
    }

    fun toggleForceZoom() {
        val next = !_uiState.value.isForceZoomEnabled
        prefs.isForceZoomEnabled = next
        _uiState.update { it.copy(isForceZoomEnabled = next) }
        webViewPool.applyForceZoomToAll(next)
        showMessage(if (next) "Đã bật ép phóng to mọi trang" else "Đã tắt ép phóng to")
    }

    fun setTextZoomPercent(percent: Int) {
        val clamped = percent.coerceIn(80, 150)
        prefs.textZoomPercent = clamped
        _uiState.update { it.copy(textZoomPercent = clamped) }
        webViewPool.applyTextZoomToAll(clamped)
    }

    fun setSearchEngine(engine: SearchEngine) {
        prefs.searchEngine = engine
        _uiState.update { it.copy(searchEngine = engine) }
        showMessage("Đã chọn tìm kiếm mặc định: ${engine.displayName}")
    }

    fun toggleIncognitoLock() {
        val next = !_uiState.value.isIncognitoLockEnabled
        prefs.isIncognitoLockEnabled = next
        _uiState.update { it.copy(isIncognitoLockEnabled = next) }
        showMessage(if (next) "Đã bật khóa bảo mật ẩn danh" else "Đã tắt khóa bảo mật ẩn danh")
    }

    fun toggleAutoClearOnExit() {
        val next = !_uiState.value.autoClearOnExit
        prefs.autoClearOnExit = next
        prefs.hasPendingExitCleanup = next
        _uiState.update { it.copy(autoClearOnExit = next) }
        showMessage(
            if (next) {
                "Sẽ tự xóa lịch sử & cache khi thoát app"
            } else {
                "Đã tắt tự xóa khi thoát app"
            }
        )
    }

    fun toggleHttpsOnly() {
        val next = !_uiState.value.isHttpsOnlyEnabled
        prefs.isHttpsOnlyEnabled = next
        _uiState.update { it.copy(isHttpsOnlyEnabled = next) }
        showMessage(if (next) "Đã bật chỉ dùng kết nối HTTPS an toàn" else "Đã tắt bắt buộc HTTPS")
    }

    fun toggleBlockThirdPartyCookies() {
        val next = !_uiState.value.isBlockThirdPartyCookiesEnabled
        prefs.isBlockThirdPartyCookiesEnabled = next
        _uiState.update { it.copy(isBlockThirdPartyCookiesEnabled = next) }
        webViewPool.applyThirdPartyCookiePolicyToAll(next)
        showMessage(if (next) "Đã bật chặn Cookie theo dõi bên thứ ba" else "Đã cho phép Cookie bên thứ ba")
    }

    fun openClearDataDialog() {
        _uiState.update { it.copy(activeSheet = BrowserSheet.NONE, showClearDataDialog = true) }
    }

    fun dismissClearDataDialog() {
        _uiState.update { it.copy(showClearDataDialog = false) }
    }

    fun clearSelectedBrowsingData(
        clearHistory: Boolean,
        clearCookies: Boolean,
        clearCache: Boolean,
        clearFormData: Boolean
    ) {
        if (clearHistory) {
            ioCleanupScope.launch { repository.clearHistory() }
        }
        if (clearCookies) {
            runCatching {
                CookieManager.getInstance().removeAllCookies { CookieManager.getInstance().flush() }
            }
        }
        if (clearFormData) {
            runCatching {
                WebStorage.getInstance().deleteAllData()
                @Suppress("DEPRECATION")
                android.webkit.WebViewDatabase.getInstance(appContext).clearFormData()
            }
        }
        if (clearCache) {
            webViewPool.clearAllCache()
        }
        showMessage("Đã xóa dữ liệu duyệt web đã chọn")
    }

    fun openPageInfoDialog() {
        val active = _uiState.value.activeTab
        if (active.isHome || active.url.isBlank()) {
            showMessage("Hãy mở một trang web để xem thông tin bảo mật")
            return
        }
        _uiState.update { it.copy(activeSheet = BrowserSheet.NONE, showPageInfoDialog = true) }
    }

    fun dismissPageInfoDialog() {
        _uiState.update { it.copy(showPageInfoDialog = false) }
    }

    fun toggleDesktopMode() {
        val active = _uiState.value.activeTab
        if (active.isHome) return
        val next = !active.isDesktopMode
        updateTab(active.id) { it.copy(isDesktopMode = next) }
        _uiState.update { it.copy(activeSheet = BrowserSheet.NONE) }
        val updated = _uiState.value.activeTab
        webViewPool.applyDesktopModeAndReload(updated)
        showMessage(if (next) "Đã bật chế độ trang cho máy tính" else "Đã chuyển về giao diện di động")
    }

    fun openReaderMode() {
        val active = _uiState.value.activeTab
        if (active.isHome || active.url.isBlank()) {
            showMessage("Hãy mở một trang web để dùng Chế độ đọc")
            return
        }
        _uiState.update {
            it.copy(
                activeSheet = BrowserSheet.READER,
                isReaderLoading = true,
                readerArticle = null
            )
        }
        webViewPool.extractReaderContent(active.id) { article ->
            _uiState.update {
                it.copy(
                    isReaderLoading = false,
                    readerArticle = article
                )
            }
        }
    }

    fun adjustReaderFontSize(delta: Int) {
        _uiState.update {
            it.copy(readerFontSizeSp = (it.readerFontSizeSp + delta).coerceIn(14, 28))
        }
    }

    fun setReaderTheme(preset: ReaderThemePreset) {
        _uiState.update { it.copy(readerTheme = preset) }
    }

    fun saveCurrentPageOffline() {
        val active = _uiState.value.activeTab
        if (active.isHome || active.url.isBlank()) {
            showMessage("Hãy mở một trang web để lưu ngoại tuyến")
            return
        }
        if (active.url.startsWith("file://", ignoreCase = true)) {
            showMessage("Trang này đã được lưu ngoại tuyến")
            return
        }
        _uiState.update { it.copy(activeSheet = BrowserSheet.NONE) }
        webViewPool.saveCurrentPageArchive(
            tabId = active.id,
            title = active.title,
            onSaved = { path, size ->
                viewModelScope.launch(Dispatchers.IO) {
                    repository.saveOfflinePage(
                        title = active.title,
                        url = active.url,
                        filePath = path,
                        fileSizeBytes = size
                    )
                }
                showMessage("Đã lưu trang đọc ngoại tuyến")
            },
            onFailed = {
                showMessage("Không thể lưu trang ngoại tuyến")
            }
        )
    }

    fun openOfflinePage(page: OfflinePageEntity) {
        val file = File(page.filePath)
        if (!file.exists()) {
            viewModelScope.launch(Dispatchers.IO) { repository.deleteOfflinePage(page.id) }
            showMessage("Tệp lưu ngoại tuyến không còn tồn tại")
            return
        }
        val fileUri = Uri.fromFile(file).toString()
        val current = _uiState.value.activeTab
        updateTab(current.id) {
            it.copy(
                url = fileUri,
                title = page.title,
                isHome = false,
                isLoading = true,
                progress = 15
            )
        }
        _uiState.update { it.copy(activeSheet = BrowserSheet.NONE) }
        webViewPool.loadUrl(_uiState.value.activeTab, fileUri)
    }

    fun deleteOfflinePage(page: OfflinePageEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(page.filePath).delete() }
            repository.deleteOfflinePage(page.id)
        }
        showMessage("Đã xóa trang ngoại tuyến")
    }

    fun translateCurrentPageToVietnamese() {
        val active = _uiState.value.activeTab
        if (active.isHome || active.url.isBlank() || active.url.startsWith("file://", ignoreCase = true)) {
            showMessage("Không thể dịch trang này")
            return
        }
        val translateUrl = UrlUtils.buildTranslateToVietnameseUrl(active.url)
        navigateTo(translateUrl)
    }

    fun openShareDialog() {
        val active = _uiState.value.activeTab
        if (active.isHome || active.url.isBlank() || active.url.startsWith("file://", ignoreCase = true)) {
            showMessage("Không có liên kết web để chia sẻ")
            return
        }
        _uiState.update {
            it.copy(
                activeSheet = BrowserSheet.NONE,
                showShareDialog = true
            )
        }
    }

    fun dismissShareDialog() {
        _uiState.update { it.copy(showShareDialog = false) }
    }

    fun dismissLinkContextMenu() {
        _uiState.update { it.copy(longPressedLinkUrl = null) }
    }

    fun setThemeMode(mode: ChromeOsThemeMode) {
        prefs.themeMode = mode
        _uiState.update { it.copy(themeMode = mode) }
    }

    fun openFindInPage() {
        val tab = _uiState.value.activeTab
        if (tab.isHome || tab.url.isBlank()) {
            showMessage("Hãy mở một trang web để tìm chữ")
            return
        }
        _uiState.update {
            it.copy(
                activeSheet = BrowserSheet.NONE,
                isFindInPageVisible = true,
                findQuery = "",
                findActiveMatchIndex = 0,
                findTotalMatches = 0
            )
        }
    }

    fun updateFindQuery(query: String) {
        val tabId = _uiState.value.activeTabId
        _uiState.update { it.copy(findQuery = query) }
        webViewPool.findInPage(tabId, query)
    }

    fun findNextMatch(forward: Boolean) {
        val state = _uiState.value
        if (state.findTotalMatches <= 0) return
        webViewPool.findNext(state.activeTabId, forward)
    }

    fun closeFindInPage() {
        val tabId = _uiState.value.activeTabId
        webViewPool.clearFindInPage(tabId)
        _uiState.update {
            it.copy(
                isFindInPageVisible = false,
                findQuery = "",
                findActiveMatchIndex = 0,
                findTotalMatches = 0
            )
        }
    }

    fun toggleBookmarkForCurrentPage() {
        val tab = _uiState.value.activeTab
        if (tab.isHome || tab.url.isBlank() || tab.url.startsWith("file://", ignoreCase = true)) return
        val currentlyBookmarked = isCurrentPageBookmarked.value
        viewModelScope.launch(Dispatchers.IO) {
            repository.toggleBookmark(tab.title, tab.url, currentlyBookmarked)
        }
        showMessage(if (currentlyBookmarked) "Đã xóa khỏi dấu trang" else "Đã lưu vào dấu trang")
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteBookmark(id) }
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteHistoryItem(id) }
    }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) { repository.clearHistory() }
        showMessage("Đã xóa toàn bộ lịch sử")
    }

    fun saveSpeedDial(title: String, rawUrl: String, accentHex: Long, existingId: Long? = null) {
        val resolvedUrl = UrlUtils.resolveInputToUrl(rawUrl, _uiState.value.searchEngine)
        if (title.isBlank() || resolvedUrl.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            repository.saveSpeedDial(title.trim(), resolvedUrl, accentHex, existingId)
        }
        showMessage(if (existingId == null) "Đã thêm trang yêu thích" else "Đã cập nhật trang yêu thích")
    }

    fun deleteSpeedDial(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteSpeedDial(id) }
        showMessage("Đã xóa trang yêu thích")
    }

    fun startDownload(
        url: String,
        userAgent: String = "",
        contentDisposition: String = "",
        mimeType: String = "application/octet-stream",
        isIncognito: Boolean = _uiState.value.activeTab.isIncognito
    ) {
        val enqueued = runCatching {
            WebViewPoolManager.enqueueSystemDownload(
                context = appContext,
                url = url,
                userAgent = userAgent,
                contentDisposition = contentDisposition,
                mimeType = mimeType,
                isIncognito = isIncognito
            )
        }.getOrNull()

        if (enqueued == null) {
            showMessage("Không thể tải xuống liên kết này")
            return
        }
        val (sysId, fileName) = enqueued
        if (isIncognito) {
            showMessage("Đang tải tệp ẩn danh: $fileName")
        } else {
            viewModelScope.launch(Dispatchers.IO) {
                repository.addDownload(
                    systemDownloadId = sysId,
                    fileName = fileName,
                    url = url,
                    mimeType = mimeType
                )
            }
            showMessage("Đang tải: $fileName")
        }
    }

    fun deleteDownloadRecord(download: DownloadEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            if (download.localPath.isNotBlank() && !download.localPath.startsWith("content://")) {
                runCatching { File(download.localPath).delete() }
            }
            if (download.systemDownloadId > 0L) {
                runCatching { dm?.remove(download.systemDownloadId) }
            }
            repository.deleteDownload(download.id)
        }
        showMessage("Đã xóa tệp ${download.fileName}")
    }

    fun clearDownloadRecords() {
        viewModelScope.launch(Dispatchers.IO) { repository.clearDownloads() }
    }

    fun openDownloadedFile(download: DownloadEntity) {
        val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
        var uri = dm?.let { runCatching { it.getUriForDownloadedFile(download.systemDownloadId) }.getOrNull() }
        if (uri == null && download.localPath.isNotBlank()) {
            if (download.localPath.startsWith("content://")) {
                uri = runCatching { Uri.parse(download.localPath) }.getOrNull()
            } else {
                val localFile = File(download.localPath)
                if (localFile.exists()) {
                    uri = runCatching {
                        FileProvider.getUriForFile(
                            appContext,
                            "${appContext.packageName}.fileprovider",
                            localFile
                        )
                    }.getOrNull()
                }
            }
        }
        if (uri != null) {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, download.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = runCatching { appContext.startActivity(intent) }.isSuccess
            if (!started) {
                showMessage("Không tìm thấy ứng dụng để mở tệp này")
            }
        } else {
            val fallback = Intent(DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val opened = runCatching { appContext.startActivity(fallback) }.isSuccess
            if (!opened) {
                showMessage("Không thể mở tệp đã tải xuống")
            }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun isActiveWebVideoPlaying(): Boolean {
        val state = _uiState.value
        if (state.isFullscreenVideo) return true
        val active = state.activeTab
        if (active.isHome || active.isIncognito) return false
        return webViewPool.isTabPlayingVideo(active.id)
    }

    fun onAppPaused() {
        webViewPool.saveStatesAndPauseAll()
    }

    fun onAppBackgrounded() {
        webViewPool.saveStatesAndPauseAll()
        lockIfInIncognitoContext()
    }

    private fun lockIfInIncognitoContext() {
        val state = _uiState.value
        if (!state.isIncognitoLockEnabled) return
        val inIncognitoContext = state.activeTab.isIncognito ||
            (state.activeSheet == BrowserSheet.TAB_SWITCHER && state.tabFilter == TabFilter.INCOGNITO)
        if (inIncognitoContext && !state.isIncognitoPrivacyLocked) {
            _uiState.update { it.copy(isIncognitoPrivacyLocked = true) }
        }
    }

    fun onAppResumed() {
        prefs.hasPendingExitCleanup = prefs.autoClearOnExit
        val active = _uiState.value.activeTab
        val recreated = webViewPool.resumeActiveTab(active)
        if (recreated) {
            updateTab(active.id) {
                it.copy(renderGeneration = it.renderGeneration + 1)
            }
        }
    }

    fun performExitCleanupIfConfigured() {
        if (!prefs.autoClearOnExit) return
        prefs.hasPendingExitCleanup = false
        performCleanupWorkSyncOrAsync(clearToast = false)
    }

    private fun performCleanupWorkSyncOrAsync(clearToast: Boolean) {
        // Use non-cancellable IO scope so database cleanup completes even when Activity/ViewModel is finishing
        ioCleanupScope.launch {
            runCatching { repository.clearHistory() }
            WebViewPoolManager.pruneDirectoriesToMaxBytes(
                listOf(File(appContext.cacheDir, "WebView"), File(appContext.cacheDir, "http_cache")),
                maxBytes = 0L
            )
        }
        runCatching {
            CookieManager.getInstance().removeSessionCookies(null)
            CookieManager.getInstance().flush()
            WebStorage.getInstance().deleteAllData()
            @Suppress("DEPRECATION")
            android.webkit.WebViewDatabase.getInstance(appContext).clearFormData()
        }
        webViewPool.destroyAll(clearIncognito = true)
        if (clearToast) {
            showMessage("Đã xóa lịch sử & cache")
        }
    }

    private fun flushPendingAdsCounts() {
        val deltaTotal = pendingAdsTotal.getAndSet(0L)
        if (deltaTotal == 0L && pendingAdsByTab.isEmpty()) return

        val perTabDeltas = HashMap<String, Int>()
        pendingAdsByTab.forEach { (tabId, counter) ->
            val delta = counter.getAndSet(0)
            if (delta > 0) perTabDeltas[tabId] = delta
        }
        val newTotal = prefs.totalAdsBlocked + deltaTotal
        prefs.totalAdsBlocked = newTotal
        _uiState.update { state ->
            state.copy(
                totalAdsBlocked = newTotal,
                tabs = if (perTabDeltas.isEmpty()) {
                    state.tabs
                } else {
                    state.tabs.map { tab ->
                        val inc = perTabDeltas[tab.id] ?: 0
                        if (inc > 0) tab.copy(blockedAdsCount = tab.blockedAdsCount + inc) else tab
                    }
                }
            )
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { if (it.id == tabId) transform(it) else it }
            )
        }
    }

    fun checkForUpdates(isManual: Boolean) {
        if (_uiState.value.isCheckingUpdate) {
            if (!isManual) return
            updateCheckJob?.cancel()
        }
        _uiState.update {
            it.copy(
                isCheckingUpdate = true,
                updateStatusMessage = if (isManual) "Đang kiểm tra phiên bản mới..." else it.updateStatusMessage,
                updateDownloadState = if (isManual && it.updateDownloadState is UpdateDownloadState.Failed) {
                    UpdateDownloadState.Idle
                } else {
                    it.updateDownloadState
                }
            )
        }
        updateCheckJob = viewModelScope.launch {
            when (val result = AppUpdater.checkForUpdate(AppUpdater.DEFAULT_VERSION_JSON_URL, BuildConfig.VERSION_CODE)) {
                is UpdateCheckResult.Available -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = result.metadata,
                            showUpdateDialog = true,
                            updateStatusMessage = "Đã tìm thấy phiên bản mới v${result.metadata.versionName}"
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    val msg = "Bạn đang sử dụng phiên bản mới nhất (v${BuildConfig.VERSION_NAME})"
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = null,
                            updateStatusMessage = if (isManual) msg else null,
                            snackbarMessage = if (isManual) msg else it.snackbarMessage
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateStatusMessage = if (isManual) result.message else null,
                            snackbarMessage = if (isManual) result.message else it.snackbarMessage
                        )
                    }
                }
            }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun startUpdateDownload() {
        val metadata = _uiState.value.availableUpdate ?: return
        if (_uiState.value.updateDownloadState is UpdateDownloadState.Downloading) return

        _uiState.update {
            it.copy(
                updateDownloadState = UpdateDownloadState.Downloading(
                    downloadId = 1L,
                    progressPercent = 0,
                    bytesDownloaded = 0L,
                    totalBytes = -1L
                )
            )
        }

        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            val result = AppUpdater.downloadApkDirectly(
                context = appContext,
                metadata = metadata,
                onProgress = { downloaded, total ->
                    val percent = if (total > 0L) {
                        ((downloaded * 100L) / total).toInt().coerceIn(0, 100)
                    } else {
                        null
                    }
                    _uiState.update {
                        it.copy(
                            updateDownloadState = UpdateDownloadState.Downloading(
                                downloadId = 1L,
                                progressPercent = percent,
                                bytesDownloaded = downloaded,
                                totalBytes = total
                            )
                        )
                    }
                }
            )

            result.onSuccess { apkFile ->
                _uiState.update {
                    it.copy(
                        updateDownloadState = UpdateDownloadState.ReadyToInstall(apkFile),
                        pendingAutoInstallFile = apkFile
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        updateDownloadState = UpdateDownloadState.Failed(
                            err.message ?: "Tải bản cập nhật thất bại. Vui lòng thử lại."
                        )
                    )
                }
            }
        }
    }

    fun consumePendingAutoInstall() {
        _uiState.update { it.copy(pendingAutoInstallFile = null) }
    }

    override fun onCleared() {
        super.onCleared()
        adFlushJob?.cancel()
        updateCheckJob?.cancel()
        updateDownloadJob?.cancel()
        splashDismissJob?.cancel()
        omniboxSuggestJob?.cancel()
        onShowFullscreenVideo = null
        onHideFullscreenVideo = null
        runCatching { appContext.unregisterReceiver(downloadCompleteReceiver) }
        if (prefs.autoClearOnExit) {
            prefs.hasPendingExitCleanup = false
            performCleanupWorkSyncOrAsync(clearToast = false)
        } else {
            webViewPool.destroyAll(clearIncognito = true)
        }
        if (cookieIsolator.isIncognitoSessionActive) {
            cookieIsolator.exitIncognitoAndRestoreNormal()
        }
    }
}

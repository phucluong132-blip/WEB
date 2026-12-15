package com.example.ui

import android.app.Application
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.webkit.WebView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.browser.BrowserSheet
import com.example.browser.BrowserTab
import com.example.browser.IncognitoCookieIsolator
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
import com.example.data.local.SpeedDialEntity
import com.example.ui.theme.ChromeOsThemeMode
import com.example.update.AppUpdater
import com.example.update.UpdateCheckResult
import com.example.update.UpdateDownloadState
import com.example.update.UpdateMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = tabs.first().id,
    val activeSheet: BrowserSheet = BrowserSheet.NONE,
    val tabFilter: TabFilter = TabFilter.NORMAL,
    val isAdBlockEnabled: Boolean = true,
    val isDataSaverEnabled: Boolean = false,
    val totalAdsBlocked: Long = 0L,
    val isFindInPageVisible: Boolean = false,
    val findQuery: String = "",
    val findActiveMatchIndex: Int = 0,
    val findTotalMatches: Int = 0,
    val omniboxQuery: String = "",
    val omniboxSuggestions: List<HistoryEntity> = emptyList(),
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

    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var splashDismissJob: Job? = null

    private val initialTab = BrowserTab()
    private val _uiState = MutableStateFlow(
        BrowserUiState(
            tabs = listOf(initialTab),
            activeTabId = initialTab.id,
            isAdBlockEnabled = prefs.isAdBlockEnabled,
            isDataSaverEnabled = prefs.isDataSaverEnabled,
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

    @OptIn(ExperimentalCoroutinesApi::class)
    val isCurrentPageBookmarked: StateFlow<Boolean> = _uiState
        .map { state ->
            val tab = state.activeTab
            if (tab.isHome) "" else tab.url
        }
        .distinctUntilChanged()
        .flatMapLatest { url ->
            if (url.isBlank()) flowOf(false) else repository.observeIsBookmarked(url)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val webViewCallbacks = object : WebViewEventCallbacks {
        override fun onPageStarted(tabId: String, url: String) {
            updateTab(tabId) {
                it.copy(
                    url = url,
                    isHome = false,
                    isLoading = true,
                    progress = 10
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
            updateTab(tabId) {
                it.copy(
                    progress = progress,
                    isLoading = progress < 100
                )
            }
        }

        override fun onTitleReceived(tabId: String, title: String) {
            updateTab(tabId) { it.copy(title = title) }
        }

        override fun onAdBlocked(tabId: String) {
            val newTotal = prefs.totalAdsBlocked + 1L
            prefs.totalAdsBlocked = newTotal
            updateTab(tabId) { it.copy(blockedAdsCount = it.blockedAdsCount + 1) }
            _uiState.update { it.copy(totalAdsBlocked = newTotal) }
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
    }

    val webViewPool: WebViewPoolManager = WebViewPoolManager(
        context = appContext,
        isAdBlockEnabledProvider = { _uiState.value.isAdBlockEnabled },
        isDataSaverEnabledProvider = { _uiState.value.isDataSaverEnabled },
        callbacks = webViewCallbacks
    )

    private val downloadCompleteReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val sysId = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
            if (sysId == -1L) return
            viewModelScope.launch(Dispatchers.IO) {
                repository.updateDownloadStatusBySystemId(sysId, "Hoàn tất")
            }
            showMessage("Đã tải xuống xong")
        }
    }

    init {
        cookieIsolator.restoreIfInterruptedInIncognito()
        webViewPool.enforceCacheLimitIfNeeded(force = true)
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

    fun getOrCreateActiveWebView(tab: BrowserTab): WebView {
        return webViewPool.getOrCreateWebView(tab)
    }

    fun navigateTo(rawInput: String) {
        val targetUrl = UrlUtils.resolveInputToUrl(rawInput)
        if (targetUrl.isBlank()) return
        val current = _uiState.value.activeTab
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

    fun clearCacheAndReloadActiveTab() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) {
            webViewPool.clearAllCache()
        } else {
            webViewPool.clearCacheAndReload(tab.id)
        }
    }

    fun openNewTab(isIncognito: Boolean = false, initialUrl: String? = null) {
        val state = _uiState.value
        val wasIncognito = state.activeTab.isIncognito
        if (isIncognito) {
            enterIncognitoWithNormalBackup(state.tabs, showSplash = !wasIncognito)
        } else if (wasIncognito) {
            exitIncognitoSession()
        }

        val newTab = BrowserTab(
            title = if (isIncognito) "Tab ẩn danh" else "Trang chủ",
            url = initialUrl.orEmpty(),
            isHome = initialUrl.isNullOrBlank(),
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
        if (!initialUrl.isNullOrBlank()) {
            webViewPool.loadUrl(newTab, initialUrl)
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
        val remaining = currentTabs.filterNot { it.id == tabId }
        val remainingIncognito = remaining.count { it.isIncognito }
        webViewPool.destroyTab(tabId, target.isIncognito, remainingIncognito)

        if (remaining.isEmpty()) {
            if (target.isIncognito) {
                cookieIsolator.wipeActiveWebViewData(clearDiskCache = false)
            }
            val freshTab = BrowserTab(
                isIncognito = target.isIncognito,
                title = if (target.isIncognito) "Tab ẩn danh" else "Trang chủ"
            )
            _uiState.update {
                it.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id
                )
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
                    tabFilter = if (nextTab.isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL
                )
            }
            webViewPool.pauseInactiveExcept(nextActive)
        }
    }

    fun closeAllTabs(incognitoOnly: Boolean? = null) {
        val state = _uiState.value
        val currentTabs = state.tabs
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
                    tabFilter = TabFilter.NORMAL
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
                        tabFilter = TabFilter.NORMAL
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
                        tabFilter = if (nextTab.isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL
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
                omniboxQuery = initialQuery,
                omniboxSuggestions = emptyList(),
                tabFilter = filter
            )
        }
    }

    fun closeSheet() {
        _uiState.update { it.copy(activeSheet = BrowserSheet.NONE, omniboxSuggestions = emptyList()) }
    }

    fun updateOmniboxQuery(query: String) {
        _uiState.update { it.copy(omniboxQuery = query) }
        if (query.isBlank() || _uiState.value.activeTab.isIncognito) {
            _uiState.update { it.copy(omniboxSuggestions = emptyList()) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val matches = repository.searchHistory(query)
            _uiState.update { it.copy(omniboxSuggestions = matches) }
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
        showMessage(
            if (next) {
                "Đã bật Tiết kiệm 4G (chặn tải ảnh)"
            } else {
                "Đã tắt Tiết kiệm 4G (hiển thị ảnh)"
            }
        )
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
        if (tab.isHome || tab.url.isBlank()) return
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
        val resolvedUrl = UrlUtils.resolveInputToUrl(rawUrl)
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

    fun deleteDownloadRecord(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteDownload(id) }
    }

    fun clearDownloadRecords() {
        viewModelScope.launch(Dispatchers.IO) { repository.clearDownloads() }
    }

    fun openDownloadedFile(download: DownloadEntity) {
        val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager ?: return
        val uri = runCatching { dm.getUriForDownloadedFile(download.systemDownloadId) }.getOrNull()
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
            runCatching { appContext.startActivity(fallback) }
        }
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun onAppPaused() {
        webViewPool.saveStatesAndPauseAll()
        lockIfInIncognitoContext()
    }

    fun onAppFocusLost() {
        lockIfInIncognitoContext()
    }

    private fun lockIfInIncognitoContext() {
        val state = _uiState.value
        val inIncognitoContext = state.activeTab.isIncognito ||
            (state.activeSheet == BrowserSheet.TAB_SWITCHER && state.tabFilter == TabFilter.INCOGNITO)
        if (inIncognitoContext && !state.isIncognitoPrivacyLocked) {
            _uiState.update { it.copy(isIncognitoPrivacyLocked = true) }
        }
    }

    fun onAppResumed() {
        val active = _uiState.value.activeTab
        val recreated = webViewPool.resumeActiveTab(active)
        if (recreated) {
            updateTab(active.id) {
                it.copy(renderGeneration = it.renderGeneration + 1)
            }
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
        updateCheckJob?.cancel()
        updateDownloadJob?.cancel()
        splashDismissJob?.cancel()
        runCatching { appContext.unregisterReceiver(downloadCompleteReceiver) }
        webViewPool.destroyAll(clearIncognito = true)
        if (cookieIsolator.isIncognitoSessionActive) {
            cookieIsolator.exitIncognitoAndRestoreNormal()
        }
    }
}

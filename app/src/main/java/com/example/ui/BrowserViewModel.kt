package com.example.ui

import android.app.Application
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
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
import com.example.browser.ReaderArticle
import com.example.browser.ReaderExtractor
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
import com.example.data.local.ReaderThemePreset
import com.example.data.local.SpeedDialEntity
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

data class BrowserUiState(
    val tabs: List<BrowserTab> = listOf(BrowserTab()),
    val activeTabId: String = tabs.first().id,
    val activeSheet: BrowserSheet = BrowserSheet.NONE,
    val tabFilter: TabFilter = TabFilter.NORMAL,
    val isToolbarHidden: Boolean = false,
    val isAdBlockEnabled: Boolean = true,
    val isScrollToolbarEnabled: Boolean = true,
    val totalAdsBlocked: Long = 0L,
    val omniboxQuery: String = "",
    val omniboxSuggestions: List<HistoryEntity> = emptyList(),
    val readerArticle: ReaderArticle? = null,
    val isReaderLoading: Boolean = false,
    val readerFontSizeSp: Int = 18,
    val readerTheme: ReaderThemePreset = ReaderThemePreset.SEPIA,
    val snackbarMessage: String? = null,
    val updateConfigUrl: String = AppUpdater.DEFAULT_VERSION_JSON_URL,
    val availableUpdate: UpdateMetadata? = null,
    val showUpdateDialog: Boolean = false,
    val isCheckingUpdate: Boolean = false,
    val updateStatusMessage: String? = null,
    val updateDownloadState: UpdateDownloadState = UpdateDownloadState.Idle,
    val pendingAutoInstallFile: File? = null
) {
    val activeTab: BrowserTab
        get() = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
}

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val prefs = BrowserPreferences(appContext)
    private val repository = BrowserRepository(BrowserDatabase.getInstance(appContext))

    private var activeUpdateDownloadId: Long = -1L
    private var activeUpdateApkFile: File? = null
    private var updatePollJob: Job? = null

    private val initialTab = BrowserTab()
    private val _uiState = MutableStateFlow(
        BrowserUiState(
            tabs = listOf(initialTab),
            activeTabId = initialTab.id,
            isAdBlockEnabled = prefs.isAdBlockEnabled,
            isScrollToolbarEnabled = prefs.isScrollToolbarEnabled,
            totalAdsBlocked = prefs.totalAdsBlocked,
            readerFontSizeSp = prefs.readerFontSizeSp,
            readerTheme = prefs.readerTheme,
            updateConfigUrl = prefs.updateConfigUrl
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
            _uiState.update { it.copy(isToolbarHidden = false) }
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

        override fun onScrollDirectionChanged(hideToolbar: Boolean) {
            if (!_uiState.value.isScrollToolbarEnabled) return
            if (_uiState.value.activeTab.isHome) return
            if (_uiState.value.isToolbarHidden != hideToolbar) {
                _uiState.update { it.copy(isToolbarHidden = hideToolbar) }
            }
        }

        override fun onDownloadRequested(
            url: String,
            userAgent: String,
            contentDisposition: String,
            mimeType: String
        ) {
            startDownload(url, userAgent, contentDisposition, mimeType)
        }
    }

    val webViewPool = WebViewPoolManager(
        context = appContext,
        isAdBlockEnabledProvider = { _uiState.value.isAdBlockEnabled },
        callbacks = webViewCallbacks
    )

    private val downloadCompleteReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val sysId = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
            if (sysId == -1L) return
            if (sysId == activeUpdateDownloadId) {
                val apkFile = activeUpdateApkFile
                val snap = AppUpdater.queryDownloadProgress(appContext, sysId)
                if (snap?.status == DownloadManager.STATUS_SUCCESSFUL && apkFile != null && apkFile.exists()) {
                    updatePollJob?.cancel()
                    _uiState.update {
                        it.copy(
                            updateDownloadState = UpdateDownloadState.ReadyToInstall(apkFile),
                            pendingAutoInstallFile = apkFile
                        )
                    }
                }
            } else {
                viewModelScope.launch(Dispatchers.IO) {
                    repository.updateDownloadStatusBySystemId(sysId, "Hoàn tất")
                }
                showMessage("Đã tải xuống xong")
            }
        }
    }

    init {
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
        // One-time silent background version check at startup
        checkForUpdates(isManual = false)
    }

    fun getOrCreateActiveWebView(tab: BrowserTab): WebView {
        return webViewPool.getOrCreateWebView(tab)
    }

    fun navigateTo(rawInput: String) {
        val targetUrl = UrlUtils.resolveInputToUrl(rawInput)
        if (targetUrl.isBlank()) return
        val current = _uiState.value.activeTab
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
                isToolbarHidden = false,
                omniboxQuery = ""
            )
        }
        val updatedTab = _uiState.value.activeTab
        webViewPool.loadUrl(updatedTab, targetUrl)
    }

    fun goHome() {
        val current = _uiState.value.activeTab
        webViewPool.getExisting(current.id)?.stopLoading()
        updateTab(current.id) {
            it.copy(
                isHome = true,
                title = if (it.isIncognito) "Tab ẩn danh" else "Trang chủ",
                url = "",
                isLoading = false,
                progress = 0
            )
        }
        _uiState.update { it.copy(isToolbarHidden = false, activeSheet = BrowserSheet.NONE) }
    }

    fun goBack(): Boolean {
        val state = _uiState.value
        if (state.activeSheet != BrowserSheet.NONE) {
            closeSheet()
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

    fun goForward() {
        val tab = _uiState.value.activeTab
        if (tab.isHome) {
            val webView = webViewPool.getExisting(tab.id)
            if (webView != null && !webView.url.isNullOrBlank()) {
                updateTab(tab.id) {
                    it.copy(
                        isHome = false,
                        url = webView.url.orEmpty(),
                        title = webView.title ?: UrlUtils.extractDisplayDomain(webView.url.orEmpty())
                    )
                }
            }
            return
        }
        val webView = webViewPool.getExisting(tab.id)
        if (webView != null && webView.canGoForward()) {
            webView.goForward()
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

    fun openNewTab(isIncognito: Boolean = false, initialUrl: String? = null) {
        val newTab = BrowserTab(
            title = if (isIncognito) "Tab ẩn danh" else "Trang chủ",
            url = initialUrl.orEmpty(),
            isHome = initialUrl.isNullOrBlank(),
            isIncognito = isIncognito
        )
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs + newTab,
                activeTabId = newTab.id,
                activeSheet = BrowserSheet.NONE,
                tabFilter = if (isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL,
                isToolbarHidden = false
            )
        }
        webViewPool.pauseInactiveExcept(newTab.id)
        if (!initialUrl.isNullOrBlank()) {
            webViewPool.loadUrl(newTab, initialUrl)
        }
    }

    fun selectTab(tabId: String) {
        val target = _uiState.value.tabs.firstOrNull { it.id == tabId } ?: return
        _uiState.update {
            it.copy(
                activeTabId = tabId,
                activeSheet = BrowserSheet.NONE,
                tabFilter = if (target.isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL,
                isToolbarHidden = false
            )
        }
        webViewPool.pauseInactiveExcept(tabId)
    }

    fun closeTab(tabId: String) {
        val currentTabs = _uiState.value.tabs
        val target = currentTabs.firstOrNull { it.id == tabId } ?: return
        val remaining = currentTabs.filterNot { it.id == tabId }
        val remainingIncognito = remaining.count { it.isIncognito }
        webViewPool.destroyTab(tabId, target.isIncognito, remainingIncognito)

        if (remaining.isEmpty()) {
            val freshTab = BrowserTab(
                isIncognito = target.isIncognito,
                title = if (target.isIncognito) "Tab ẩn danh" else "Trang chủ"
            )
            _uiState.update {
                it.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id,
                    isToolbarHidden = false
                )
            }
        } else {
            val nextActive = if (_uiState.value.activeTabId == tabId) {
                remaining.last().id
            } else {
                _uiState.value.activeTabId
            }
            _uiState.update {
                it.copy(
                    tabs = remaining,
                    activeTabId = nextActive,
                    isToolbarHidden = false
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
            val freshTab = BrowserTab()
            _uiState.update {
                it.copy(
                    tabs = listOf(freshTab),
                    activeTabId = freshTab.id,
                    activeSheet = BrowserSheet.NONE,
                    tabFilter = TabFilter.NORMAL,
                    isToolbarHidden = false
                )
            }
            showMessage("Đã đóng $count tab và giải phóng RAM")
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
                        isToolbarHidden = false
                    )
                }
            } else {
                val activeStillExists = toKeep.any { it.id == state.activeTabId }
                val nextActive = if (activeStillExists) state.activeTabId else toKeep.last().id
                _uiState.update {
                    it.copy(
                        tabs = toKeep,
                        activeTabId = nextActive,
                        tabFilter = if (toKeep.first { t -> t.id == nextActive }.isIncognito) TabFilter.INCOGNITO else TabFilter.NORMAL,
                        isToolbarHidden = false
                    )
                }
                webViewPool.pauseInactiveExcept(nextActive)
            }
            showMessage("Đã đóng ${toClose.size} tab")
        }
    }

    /**
     * One-tap Incognito toggle: switches immediately between Normal and Incognito workspace.
     */
    fun toggleIncognitoOneTap() {
        val state = _uiState.value
        val goingIncognito = !state.activeTab.isIncognito
        val existingTarget = state.tabs.lastOrNull { it.isIncognito == goingIncognito }
        if (existingTarget != null) {
            selectTab(existingTarget.id)
            showMessage(if (goingIncognito) "Đã chuyển sang chế độ Ẩn danh" else "Đã quay lại chế độ thường")
        } else {
            openNewTab(isIncognito = goingIncognito)
            showMessage(if (goingIncognito) "Đã mở tab Ẩn danh mới" else "Đã mở tab thường mới")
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
                tabFilter = filter,
                isToolbarHidden = false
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

    fun toggleDesktopMode() {
        val tab = _uiState.value.activeTab
        val nextDesktop = !tab.isDesktopMode
        updateTab(tab.id) { it.copy(isDesktopMode = nextDesktop) }
        if (!tab.isHome && tab.url.isNotBlank()) {
            val webView = webViewPool.getOrCreateWebView(tab.copy(isDesktopMode = nextDesktop))
            webView.reload()
        }
        _uiState.update { it.copy(activeSheet = BrowserSheet.NONE) }
        showMessage(if (nextDesktop) "Đã bật giao diện Máy tính" else "Đã bật giao diện Di động")
    }

    fun toggleAdBlock() {
        val next = !_uiState.value.isAdBlockEnabled
        prefs.isAdBlockEnabled = next
        _uiState.update { it.copy(isAdBlockEnabled = next) }
        showMessage(if (next) "Đã bật chặn quảng cáo" else "Đã tắt chặn quảng cáo")
    }

    fun toggleScrollToolbar() {
        val next = !_uiState.value.isScrollToolbarEnabled
        prefs.isScrollToolbarEnabled = next
        _uiState.update { it.copy(isScrollToolbarEnabled = next, isToolbarHidden = false) }
    }

    fun revealToolbar() {
        _uiState.update { it.copy(isToolbarHidden = false) }
    }

    fun openReaderMode() {
        val tab = _uiState.value.activeTab
        if (tab.isHome || tab.url.isBlank()) {
            showMessage("Hãy mở một bài viết để sử dụng Chế độ Đọc sách")
            return
        }
        val webView = webViewPool.getExisting(tab.id)
        if (webView == null) {
            showMessage("Trang chưa sẵn sàng để đọc")
            return
        }
        _uiState.update { it.copy(activeSheet = BrowserSheet.READER, isReaderLoading = true, readerArticle = null) }
        webView.evaluateJavascript(ReaderExtractor.EXTRACT_ARTICLE_JS) { rawResult ->
            val article = ReaderExtractor.parseExtractedJson(rawResult)
            _uiState.update {
                it.copy(
                    isReaderLoading = false,
                    readerArticle = article
                )
            }
        }
    }

    fun adjustReaderFontSize(delta: Int) {
        val next = (_uiState.value.readerFontSizeSp + delta).coerceIn(14, 28)
        prefs.readerFontSizeSp = next
        _uiState.update { it.copy(readerFontSizeSp = next) }
    }

    fun setReaderTheme(preset: ReaderThemePreset) {
        prefs.readerTheme = preset
        _uiState.update { it.copy(readerTheme = preset) }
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
        showMessage(if (existingId == null) "Đã thêm phím tắt" else "Đã cập nhật phím tắt")
    }

    fun deleteSpeedDial(id: Long) {
        viewModelScope.launch(Dispatchers.IO) { repository.deleteSpeedDial(id) }
        showMessage("Đã xóa phím tắt")
    }

    fun startDownload(
        url: String,
        userAgent: String = "",
        contentDisposition: String = "",
        mimeType: String = "application/octet-stream"
    ) {
        val enqueued = runCatching {
            WebViewPoolManager.enqueueSystemDownload(
                context = appContext,
                url = url,
                userAgent = userAgent,
                contentDisposition = contentDisposition,
                mimeType = mimeType
            )
        }.getOrNull()

        if (enqueued == null) {
            showMessage("Không thể tải xuống liên kết này")
            return
        }
        val (sysId, fileName) = enqueued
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

    fun copyCurrentUrl() {
        val url = _uiState.value.activeTab.url
        if (url.isBlank()) return
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("URL", url))
        _uiState.update { it.copy(activeSheet = BrowserSheet.NONE) }
        showMessage("Đã sao chép liên kết")
    }

    fun createShareIntent(): Intent? {
        val tab = _uiState.value.activeTab
        if (tab.isHome || tab.url.isBlank()) return null
        return Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, tab.title)
                putExtra(Intent.EXTRA_TEXT, tab.url)
            },
            "Chia sẻ trang"
        )
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun onAppPaused() {
        webViewPool.pauseAll()
    }

    fun onAppResumed() {
        val active = _uiState.value.activeTab
        if (!active.isHome) {
            webViewPool.resumeTab(active.id)
        }
    }

    private fun updateTab(tabId: String, transform: (BrowserTab) -> BrowserTab) {
        _uiState.update { state ->
            state.copy(
                tabs = state.tabs.map { if (it.id == tabId) transform(it) else it }
            )
        }
    }

    fun saveUpdateConfigUrl(url: String) {
        val cleaned = url.trim().ifBlank { AppUpdater.DEFAULT_VERSION_JSON_URL }
        prefs.updateConfigUrl = cleaned
        _uiState.update { it.copy(updateConfigUrl = cleaned) }
    }

    fun checkForUpdates(isManual: Boolean) {
        if (_uiState.value.isCheckingUpdate) return
        val targetUrl = _uiState.value.updateConfigUrl
        _uiState.update {
            it.copy(
                isCheckingUpdate = true,
                updateStatusMessage = if (isManual) "Đang kiểm tra phiên bản mới..." else it.updateStatusMessage
            )
        }
        viewModelScope.launch {
            when (val result = AppUpdater.checkForUpdate(targetUrl, BuildConfig.VERSION_CODE)) {
                is UpdateCheckResult.Available -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = result.metadata,
                            showUpdateDialog = true,
                            updateStatusMessage = "Đã tìm thấy bản cập nhật v${result.metadata.versionName}"
                        )
                    }
                }
                UpdateCheckResult.UpToDate -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            availableUpdate = null,
                            updateStatusMessage = if (isManual) {
                                "Bạn đang sử dụng phiên bản mới nhất (v${BuildConfig.VERSION_NAME})."
                            } else null
                        )
                    }
                }
                is UpdateCheckResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isCheckingUpdate = false,
                            updateStatusMessage = if (isManual) result.message else null
                        )
                    }
                }
            }
        }
    }

    fun openUpdateDialog() {
        if (_uiState.value.availableUpdate != null) {
            _uiState.update { it.copy(showUpdateDialog = true) }
        }
    }

    fun dismissUpdateDialog() {
        _uiState.update { it.copy(showUpdateDialog = false) }
    }

    fun startUpdateDownload() {
        val metadata = _uiState.value.availableUpdate ?: return
        val started = runCatching {
            AppUpdater.startApkDownload(appContext, metadata)
        }.getOrNull()

        if (started == null) {
            _uiState.update {
                it.copy(updateDownloadState = UpdateDownloadState.Failed("Không thể khởi tạo trình tải xuống."))
            }
            return
        }

        val (downloadId, apkFile) = started
        activeUpdateDownloadId = downloadId
        activeUpdateApkFile = apkFile

        _uiState.update {
            it.copy(
                updateDownloadState = UpdateDownloadState.Downloading(
                    downloadId = downloadId,
                    progressPercent = 0,
                    bytesDownloaded = 0L,
                    totalBytes = -1L
                )
            )
        }

        updatePollJob?.cancel()
        updatePollJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                val snapshot = AppUpdater.queryDownloadProgress(appContext, downloadId)
                if (snapshot != null) {
                    when (snapshot.status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            _uiState.update {
                                it.copy(
                                    updateDownloadState = UpdateDownloadState.ReadyToInstall(apkFile),
                                    pendingAutoInstallFile = apkFile
                                )
                            }
                            break
                        }
                        DownloadManager.STATUS_FAILED -> {
                            _uiState.update {
                                it.copy(
                                    updateDownloadState = UpdateDownloadState.Failed("Tải bản cập nhật thất bại. Vui lòng thử lại.")
                                )
                            }
                            break
                        }
                        else -> {
                            val percent = if (snapshot.totalBytes > 0) {
                                ((snapshot.bytesDownloaded * 100L) / snapshot.totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                null
                            }
                            _uiState.update {
                                it.copy(
                                    updateDownloadState = UpdateDownloadState.Downloading(
                                        downloadId = downloadId,
                                        progressPercent = percent,
                                        bytesDownloaded = snapshot.bytesDownloaded,
                                        totalBytes = snapshot.totalBytes
                                    )
                                )
                            }
                        }
                    }
                }
                delay(350L)
            }
        }
    }

    fun consumePendingAutoInstall() {
        _uiState.update { it.copy(pendingAutoInstallFile = null) }
    }

    override fun onCleared() {
        super.onCleared()
        updatePollJob?.cancel()
        runCatching { appContext.unregisterReceiver(downloadCompleteReceiver) }
        webViewPool.destroyAll(clearIncognito = true)
    }
}

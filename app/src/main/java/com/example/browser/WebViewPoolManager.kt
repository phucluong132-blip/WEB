package com.example.browser

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.File
import java.util.LinkedHashMap
import java.util.concurrent.Executors

interface WebViewEventCallbacks {
    fun onPageStarted(tabId: String, url: String, canGoBack: Boolean = false, canGoForward: Boolean = false)
    fun onPageFinished(tabId: String, url: String, title: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleReceived(tabId: String, title: String)
    fun onAdBlocked(tabId: String)
    fun onRendererCrashed(tabId: String, recoveryUrl: String)
    fun onFindResults(tabId: String, activeMatchOrdinal: Int, numberOfMatches: Int)
    fun onDownloadRequested(
        tabId: String,
        isIncognito: Boolean,
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String
    )
    fun onOpenUrlInNewTab(url: String, isIncognito: Boolean) {}
    fun onCacheCleared() {}
    fun onExternalAppFailed() {}
    fun onShowCustomVideoView(view: View, callback: WebChromeClient.CustomViewCallback) {}
    fun onHideCustomVideoView() {}
    fun onLinkLongPressed(tabId: String, url: String) {}
    fun onMainFrameLoadError(tabId: String) {}
}

/**
 * RAM-aware WebView pool preserving live instances across recompositions,
 * saving/restoring Bundle state across OS backgrounding, auto-recovering from onRenderProcessGone,
 * handling fullscreen video & PiP playback detection, web archive saving, textZoom/forceZoom,
 * and isolating Incognito storage.
 */
class WebViewPoolManager(
    context: Context,
    private val isAdBlockEnabledProvider: () -> Boolean,
    private val isDataSaverEnabledProvider: () -> Boolean = { false },
    private val isCookieBannerBlockEnabledProvider: () -> Boolean = { true },
    private val textZoomPercentProvider: () -> Int = { 100 },
    private val isForceZoomEnabledProvider: () -> Boolean = { true },
    private val isHttpsOnlyEnabledProvider: () -> Boolean = { true },
    private val isBlockThirdPartyCookiesProvider: () -> Boolean = { true },
    private val callbacks: WebViewEventCallbacks
) {
    private val appContext: Context = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())

    private val maxPooledViews: Int = run {
        val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am?.isLowRamDevice == true) 2 else 4
    }

    private val savedStates = HashMap<String, Bundle>()
    private val activeDesktopFlags = HashMap<String, Boolean>()
    private val currentHosts = HashMap<String, String?>()
    private val incognitoTabIds = HashSet<String>()
    private val videoPlayingByTab = HashMap<String, Boolean>()
    private val upgradedHttpsFallbackHosts = HashSet<String>()
    private val recentlyUpgradedHosts = HashMap<String, Long>()
    private val pendingLoadUrls = HashMap<String, String>()

    @Volatile
    private var lastCacheCheckMs: Long = 0L

    @Volatile
    private var engineWarmedUp: Boolean = false

    private val cacheIoExecutor = Executors.newSingleThreadExecutor()

    private val pool = object : LinkedHashMap<String, WebView>(maxPooledViews + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, WebView>): Boolean {
            if (size > maxPooledViews) {
                val tabId = eldest.key
                val webView = eldest.value
                val isIncog = incognitoTabIds.contains(tabId)
                if (!isIncog) {
                    val bundle = Bundle()
                    webView.saveState(bundle)
                    savedStates[tabId] = bundle
                }
                videoPlayingByTab.remove(tabId)
                detachAndDestroy(webView, clearCache = isIncog)
                return true
            }
            return false
        }
    }

    fun warmUpEngine() {
        if (engineWarmedUp) return
        engineWarmedUp = true
        runCatching {
            CookieManager.getInstance().setAcceptCookie(true)
            cleanMobileUserAgent
        }
    }

    fun getOrCreateWebView(tab: BrowserTab, loadInitialUrl: Boolean = true): WebView {
        if (tab.isIncognito) {
            incognitoTabIds.add(tab.id)
        } else {
            incognitoTabIds.remove(tab.id)
        }
        val existing = pool[tab.id]
        if (existing != null) {
            applyDesktopModeIfNeeded(existing, tab.id, tab.isDesktopMode)
            updateCacheMode(existing, tab.isIncognito)
            applyDataSaverSettings(existing.settings, isDataSaverEnabledProvider())
            if (existing.settings.textZoom != textZoomPercentProvider()) {
                existing.settings.textZoom = textZoomPercentProvider()
            }
            existing.settings.javaScriptCanOpenWindowsAutomatically = !isAdBlockEnabledProvider()
            existing.settings.allowFileAccess = isAllowedOfflineArchiveUrl(tab.url)
            CookieManager.getInstance().setAcceptThirdPartyCookies(
                existing,
                !tab.isIncognito && !isBlockThirdPartyCookiesProvider()
            )
            if (existing.visibility != View.VISIBLE) {
                existing.visibility = View.VISIBLE
            }
            if (loadInitialUrl &&
                !pendingLoadUrls.containsKey(tab.id) &&
                !tab.isHome &&
                tab.url.isNotBlank() &&
                existing.url.isNullOrBlank()
            ) {
                val saved = savedStates.remove(tab.id)
                val restored = saved != null && existing.restoreState(saved) != null
                if (!restored) {
                    loadUrl(tab, tab.url)
                }
            }
            return existing
        }

        val webView = createConfiguredWebView(tab)
        pool[tab.id] = webView

        if (loadInitialUrl && !pendingLoadUrls.containsKey(tab.id)) {
            val saved = savedStates.remove(tab.id)
            val restored = saved != null && webView.restoreState(saved) != null
            if (!restored && tab.url.isNotBlank() && !tab.isHome) {
                loadUrl(tab, tab.url)
            }
        } else {
            savedStates.remove(tab.id)
        }
        return webView
    }

    fun getExisting(tabId: String): WebView? = pool[tabId]

    fun isTabPlayingVideo(tabId: String): Boolean = videoPlayingByTab[tabId] == true

    fun prepareInitialNavigationUrl(rawUrl: String): String {
        if (!isHttpsOnlyEnabledProvider() || !rawUrl.startsWith("http://", ignoreCase = true)) {
            return rawUrl
        }
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return rawUrl
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank() || upgradedHttpsFallbackHosts.contains(host)) {
            return rawUrl
        }
        val upgraded = UrlUtils.upgradeToHttpsIfNeeded(rawUrl)
        if (upgraded != rawUrl) {
            recentlyUpgradedHosts[host] = System.currentTimeMillis()
        }
        return upgraded
    }

    fun loadUrl(tab: BrowserTab, url: String) {
        val targetUrl = prepareInitialNavigationUrl(url)
        val existing = pool[tab.id]
        if (existing != null && existing.isAttachedToWindow && existing.width > 0 && existing.height > 0) {
            pendingLoadUrls.remove(tab.id)
            performImmediateLoad(existing, tab, targetUrl)
        } else {
            // Defer initial load until WebPageContainer attaches WebView with measured bounds
            pendingLoadUrls[tab.id] = targetUrl
        }
    }

    fun hasPendingLoad(tabId: String): Boolean = pendingLoadUrls.containsKey(tabId)

    fun flushPendingLoadIfReady(tab: BrowserTab, webView: WebView): Boolean {
        val pendingUrl = pendingLoadUrls[tab.id] ?: return false
        val parent = webView.parent as? View
        val hasMeasuredBounds = (webView.width > 0 && webView.height > 0) ||
            (parent != null && parent.width > 0 && parent.height > 0)
        if (!webView.isAttachedToWindow || !hasMeasuredBounds) {
            return false
        }
        pendingLoadUrls.remove(tab.id)
        performImmediateLoad(webView, tab, pendingUrl)
        return true
    }

    fun clearPendingLoad(tabId: String) {
        pendingLoadUrls.remove(tabId)
    }

    private fun performImmediateLoad(webView: WebView, tab: BrowserTab, targetUrl: String) {
        updateCacheMode(webView, tab.isIncognito)
        applyDataSaverSettings(webView.settings, isDataSaverEnabledProvider())
        webView.settings.allowFileAccess = isAllowedOfflineArchiveUrl(targetUrl)
        currentHosts[tab.id] = runCatching { Uri.parse(targetUrl).host }.getOrNull()
        videoPlayingByTab[tab.id] = false
        if (webView.visibility != View.VISIBLE) {
            webView.visibility = View.VISIBLE
        }
        webView.onResume()
        webView.resumeTimers()
        loadUrlOnWebView(webView, targetUrl)
        webView.invalidate()
    }

    private fun loadUrlOnWebView(webView: WebView, url: String) {
        if (isAdBlockEnabledProvider() &&
            (url.startsWith("http://", true) || url.startsWith("https://", true))
        ) {
            webView.loadUrl(url, mapOf("DNT" to "1", "Sec-GPC" to "1"))
        } else {
            webView.loadUrl(url)
        }
    }

    fun pauseInactiveExcept(activeTabId: String?) {
        pool.forEach { (id, view) ->
            if (id == activeTabId) {
                view.onResume()
                view.resumeTimers()
                view.invalidate()
            } else {
                videoPlayingByTab[id] = false
                view.onPause()
            }
        }
    }

    fun pauseTab(tabId: String?) {
        if (tabId == null) return
        videoPlayingByTab[tabId] = false
        pool[tabId]?.onPause()
    }

    fun saveStatesAndPauseAll() {
        pool.forEach { (tabId, view) ->
            if (!incognitoTabIds.contains(tabId) && !view.url.isNullOrBlank() && view.url != "about:blank") {
                val bundle = Bundle()
                if (view.saveState(bundle) != null) {
                    savedStates[tabId] = bundle
                }
            }
            view.onPause()
        }
    }

    fun resumeActiveTab(tab: BrowserTab): Boolean {
        if (tab.isHome) {
            pool.values.firstOrNull()?.resumeTimers()
            return false
        }
        val existing = pool[tab.id]
        if (existing != null) {
            existing.visibility = View.VISIBLE
            existing.onResume()
            existing.resumeTimers()
            if (tab.url.isNotBlank() && existing.url.isNullOrBlank()) {
                val saved = savedStates.remove(tab.id)
                val restored = saved != null && existing.restoreState(saved) != null
                if (!restored && !pendingLoadUrls.containsKey(tab.id)) {
                    loadUrl(tab, tab.url)
                }
            }
            existing.requestLayout()
            existing.invalidate()
            return false
        }

        if (tab.url.isNotBlank()) {
            val safeUrl = prepareInitialNavigationUrl(tab.url)
            val safeTab = if (safeUrl == tab.url) tab else tab.copy(url = safeUrl)
            val recreated = getOrCreateWebView(safeTab, loadInitialUrl = false)
            recreated.onResume()
            recreated.resumeTimers()
            if (recreated.url.isNullOrBlank() && !pendingLoadUrls.containsKey(tab.id)) {
                loadUrl(safeTab, safeUrl)
            }
            return true
        }
        return false
    }

    fun recoverAfterRendererGone(tab: BrowserTab, recoveryUrl: String): WebView {
        val targetUrl = prepareInitialNavigationUrl(recoveryUrl.ifBlank { tab.url })
        val recoveredTab = tab.copy(url = targetUrl)
        val freshView = getOrCreateWebView(recoveredTab, loadInitialUrl = false)
        freshView.visibility = View.VISIBLE
        freshView.onResume()
        freshView.resumeTimers()
        if (targetUrl.isNotBlank() && !tab.isHome) {
            loadUrl(recoveredTab, targetUrl)
        }
        return freshView
    }

    fun destroyTab(tabId: String, wasIncognito: Boolean, remainingIncognitoCount: Int) {
        pendingLoadUrls.remove(tabId)
        savedStates.remove(tabId)
        activeDesktopFlags.remove(tabId)
        currentHosts.remove(tabId)
        incognitoTabIds.remove(tabId)
        videoPlayingByTab.remove(tabId)
        pool.remove(tabId)?.let { detachAndDestroy(it, clearCache = wasIncognito) }

        if (wasIncognito && remainingIncognitoCount == 0) {
            clearIncognitoFootprint()
        }
    }

    fun destroyAll(clearIncognito: Boolean) {
        mainHandler.removeCallbacksAndMessages(null)
        pendingLoadUrls.clear()
        savedStates.clear()
        activeDesktopFlags.clear()
        currentHosts.clear()
        incognitoTabIds.clear()
        videoPlayingByTab.clear()
        val views = pool.values.toList()
        pool.clear()
        views.forEach { detachAndDestroy(it, clearCache = clearIncognito) }
        if (clearIncognito) {
            clearIncognitoFootprint()
        }
    }

    fun findInPage(tabId: String, query: String) {
        val webView = pool[tabId] ?: return
        if (query.isBlank()) {
            webView.clearMatches()
            callbacks.onFindResults(tabId, 0, 0)
            return
        }
        webView.setFindListener { activeMatchOrdinal, numberOfMatches, isDoneCounting ->
            if (isDoneCounting) {
                callbacks.onFindResults(tabId, activeMatchOrdinal, numberOfMatches)
            }
        }
        webView.findAllAsync(query)
    }

    fun findNext(tabId: String, forward: Boolean) {
        pool[tabId]?.findNext(forward)
    }

    fun clearFindInPage(tabId: String) {
        pool[tabId]?.clearMatches()
    }

    fun applyDataSaverToAll(enabled: Boolean) {
        pool.values.forEach { webView ->
            applyDataSaverSettings(webView.settings, enabled)
        }
    }

    fun applyAdBlockToAll(enabled: Boolean) {
        pool.values.forEach { webView ->
            webView.settings.javaScriptCanOpenWindowsAutomatically = !enabled
        }
    }

    fun applyThirdPartyCookiePolicyToAll(blockThirdParty: Boolean) {
        val cm = CookieManager.getInstance()
        pool.forEach { (tabId, webView) ->
            val isIncog = incognitoTabIds.contains(tabId)
            cm.setAcceptThirdPartyCookies(webView, !isIncog && !blockThirdParty)
        }
        runCatching { cm.flush() }
    }

    fun applyTextZoomToAll(percent: Int) {
        val safePercent = percent.coerceIn(80, 150)
        pool.values.forEach { webView ->
            webView.settings.textZoom = safePercent
        }
    }

    fun applyForceZoomToAll(enabled: Boolean) {
        if (!enabled) return
        pool.values.forEach { webView ->
            webView.evaluateJavascript(AdBlocker.FORCE_ZOOM_VIEWPORT_JS, null)
        }
    }

    fun applyCookieBannerBlockToAll(enabled: Boolean) {
        if (!enabled) return
        pool.values.forEach { webView ->
            webView.evaluateJavascript(AdBlocker.COOKIE_BANNER_CLEANUP_JS, null)
        }
    }

    fun applyDesktopModeAndReload(tab: BrowserTab) {
        val webView = pool[tab.id] ?: return
        applyDesktopModeIfNeeded(webView, tab.id, tab.isDesktopMode)
        if (!tab.isHome && tab.url.isNotBlank()) {
            webView.reload()
        }
    }

    fun extractReaderContent(tabId: String, onResult: (ReaderArticle?) -> Unit) {
        val webView = pool[tabId]
        if (webView == null) {
            onResult(null)
            return
        }
        webView.evaluateJavascript(ReaderExtractor.EXTRACTION_JS) { raw ->
            onResult(ReaderExtractor.parseExtractedJson(raw))
        }
    }

    fun saveCurrentPageArchive(
        tabId: String,
        title: String,
        onSaved: (filePath: String, fileSizeBytes: Long) -> Unit,
        onFailed: () -> Unit
    ) {
        val webView = pool[tabId]
        if (webView == null) {
            onFailed()
            return
        }
        val dir = offlinePagesDir(appContext).apply { mkdirs() }
        val safeSlug = title
            .replace(Regex("[^a-zA-Z0-9_-]"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "page" }
        val targetFile = File(dir, "${safeSlug}_${System.currentTimeMillis()}.mht")
        runCatching {
            webView.saveWebArchive(targetFile.absolutePath, false) { savedPath ->
                if (!savedPath.isNullOrBlank()) {
                    val savedFile = File(savedPath)
                    if (savedFile.exists() && savedFile.length() > 0L) {
                        onSaved(savedFile.absolutePath, savedFile.length())
                        return@saveWebArchive
                    }
                }
                onFailed()
            }
        }.onFailure {
            onFailed()
        }
    }

    fun clearCacheAndReload(tabId: String) {
        val webView = pool[tabId]
        webView?.clearCache(true)
        clearDiskCacheFilesAsync(appContext)
        webView?.reload()
        callbacks.onCacheCleared()
    }

    fun clearAllCache() {
        pool.values.forEach { it.clearCache(true) }
        clearDiskCacheFilesAsync(appContext)
        callbacks.onCacheCleared()
    }

    fun enforceCacheLimitIfNeeded(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastCacheCheckMs < CACHE_CHECK_INTERVAL_MS) return
        lastCacheCheckMs = now
        cacheIoExecutor.execute {
            pruneDirectoriesToMaxBytes(webViewCacheDirs(appContext), MAX_WEBVIEW_CACHE_BYTES)
        }
    }

    private fun isAllowedOfflineArchiveUrl(url: String): Boolean {
        if (!url.startsWith("file://", ignoreCase = true)) return false
        val path = runCatching { Uri.parse(url).path }.getOrNull() ?: return false
        val archiveRoot = offlinePagesDir(appContext).canonicalPath
        val targetCanonical = runCatching { File(path).canonicalPath }.getOrNull() ?: return false
        return targetCanonical.startsWith("$archiveRoot${File.separator}")
    }

    private fun applyDataSaverSettings(settings: WebSettings, enabled: Boolean) {
        settings.loadsImagesAutomatically = !enabled
        settings.blockNetworkImage = enabled
    }

    private fun clearIncognitoFootprint() {
        // Storage & form data are wiped immediately; cookie deletion + normal session restore
        // is sequenced inside IncognitoCookieIsolator.exitIncognitoAndRestoreNormal() to avoid async races.
        runCatching {
            WebStorage.getInstance().deleteAllData()
            @Suppress("DEPRECATION")
            android.webkit.WebViewDatabase.getInstance(appContext).clearFormData()
        }
    }

    private fun detachAndDestroy(webView: WebView, clearCache: Boolean = false) {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.onPause()
        webView.removeJavascriptInterface("VeloVideoBridge")
        webView.setOnLongClickListener(null)
        webView.setFindListener(null)
        webView.setDownloadListener(null)
        webView.webChromeClient = null
        webView.webViewClient = WebViewClient()
        webView.clearHistory()
        webView.clearFormData()
        if (clearCache) {
            webView.clearCache(true)
        }
        webView.removeAllViews()
        webView.destroy()
    }

    @SuppressLint("SetJavaScriptEnabled", "AddJavascriptInterface")
    private fun createConfiguredWebView(tab: BrowserTab): WebView {
        val webView = WebView(appContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            // Keep default LAYER_TYPE_NONE so Chromium renders tiles & images directly via window hardware acceleration
            setLayerType(View.LAYER_TYPE_NONE, null)
            isScrollbarFadingEnabled = true
            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
        }

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.setSupportMultipleWindows(true)
        settings.javaScriptCanOpenWindowsAutomatically = !isAdBlockEnabledProvider()
        settings.domStorageEnabled = true
        @Suppress("DEPRECATION")
        settings.databaseEnabled = !tab.isIncognito
        settings.setGeolocationEnabled(false)
        @Suppress("DEPRECATION")
        settings.saveFormData = false
        applyDataSaverSettings(settings, isDataSaverEnabledProvider())
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.textZoom = textZoomPercentProvider()
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.mediaPlaybackRequiresUserGesture = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.allowFileAccess = isAllowedOfflineArchiveUrl(tab.url)
        settings.allowContentAccess = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        }

        updateCacheMode(webView, tab.isIncognito)
        applyDesktopModeIfNeeded(webView, tab.id, tab.isDesktopMode)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(
            webView,
            !tab.isIncognito && !isBlockThirdPartyCookiesProvider()
        )

        webView.addJavascriptInterface(
            object {
                @JavascriptInterface
                fun onVideoStateChanged(playing: Boolean) {
                    videoPlayingByTab[tab.id] = playing
                }
            },
            "VeloVideoBridge"
        )

        webView.setOnLongClickListener { view ->
            val hit = (view as? WebView)?.hitTestResult ?: return@setOnLongClickListener false
            if (hit.type == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                hit.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
            ) {
                val msg = mainHandler.obtainMessage()
                msg.target = Handler(Looper.getMainLooper()) { resultMsg ->
                    val href = resultMsg.data?.getString("url")?.takeIf {
                        it.startsWith("http://", true) || it.startsWith("https://", true)
                    } ?: hit.extra?.takeIf {
                        it.startsWith("http://", true) || it.startsWith("https://", true)
                    }
                    if (!href.isNullOrBlank()) {
                        callbacks.onLinkLongPressed(tab.id, href)
                    }
                    true
                }
                view.requestFocusNodeHref(msg)
                return@setOnLongClickListener true
            }
            false
        }

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                callbacks.onProgressChanged(tab.id, newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onTitleReceived(tab.id, title)
                }
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    videoPlayingByTab[tab.id] = true
                    callbacks.onShowCustomVideoView(view, callback)
                }
            }

            override fun onHideCustomView() {
                callbacks.onHideCustomVideoView()
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                if (!isUserGesture && isAdBlockEnabledProvider()) {
                    callbacks.onAdBlocked(tab.id)
                    return false
                }

                val hitExtra = view?.hitTestResult?.extra?.trim()
                if (!hitExtra.isNullOrBlank()) {
                    if (handlePopupTargetUrl(tab = tab, targetUrl = hitExtra, parentView = view)) {
                        return false
                    }
                }

                if (!isUserGesture || resultMsg == null) {
                    return false
                }

                val transport = resultMsg.obj as? WebView.WebViewTransport ?: return false
                val tempWebView = WebView(appContext)
                val cleanupRunnable = Runnable {
                    runCatching {
                        tempWebView.stopLoading()
                        tempWebView.webViewClient = WebViewClient()
                        tempWebView.destroy()
                    }
                }
                mainHandler.postDelayed(cleanupRunnable, 4000L)

                tempWebView.webViewClient = object : WebViewClient() {
                    private var dispatched = false

                    private fun dispatchAndDispose(urlString: String?, isRedirect: Boolean): Boolean {
                        if (dispatched || urlString.isNullOrBlank()) return true
                        dispatched = true
                        mainHandler.removeCallbacks(cleanupRunnable)
                        handleResolvedWindowUrl(
                            tab = tab,
                            targetUrl = urlString,
                            isRedirect = isRedirect,
                            parentView = view
                        )
                        mainHandler.post {
                            runCatching {
                                tempWebView.stopLoading()
                                tempWebView.webViewClient = WebViewClient()
                                tempWebView.destroy()
                            }
                        }
                        return true
                    }

                    override fun shouldOverrideUrlLoading(
                        v: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        return dispatchAndDispose(request?.url?.toString(), request?.isRedirect == true)
                    }

                    override fun onPageStarted(v: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        dispatchAndDispose(url, false)
                    }
                }
                transport.webView = tempWebView
                resultMsg.sendToTarget()
                return true
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val targetUri = request?.url ?: return false
                val urlString = targetUri.toString()
                val scheme = targetUri.scheme?.lowercase() ?: return false

                if (scheme == "http" || scheme == "https") {
                    if (isAdBlockEnabledProvider() &&
                        AdBlocker.isPopupOrAdRedirect(urlString, currentHosts[tab.id], request.isRedirect)
                    ) {
                        callbacks.onAdBlocked(tab.id)
                        return true
                    }
                    val host = targetUri.host?.lowercase().orEmpty()
                    if (scheme == "http" &&
                        request.isForMainFrame &&
                        isHttpsOnlyEnabledProvider() &&
                        !upgradedHttpsFallbackHosts.contains(host)
                    ) {
                        val upgraded = UrlUtils.upgradeToHttpsIfNeeded(urlString)
                        if (upgraded != urlString) {
                            recentlyUpgradedHosts[host] = System.currentTimeMillis()
                            view?.post { loadUrlOnWebView(view, upgraded) }
                            return true
                        }
                    }
                    if (request.isForMainFrame && AdBlocker.isDownloadableFileUrl(urlString)) {
                        val mime = AdBlocker.guessDownloadMimeType(urlString) ?: "application/octet-stream"
                        callbacks.onDownloadRequested(
                            tabId = tab.id,
                            isIncognito = tab.isIncognito,
                            url = urlString,
                            userAgent = view?.settings?.userAgentString.orEmpty(),
                            contentDisposition = "",
                            mimeType = mime
                        )
                        return true
                    }
                    if (request.isForMainFrame) {
                        view?.settings?.allowFileAccess = false
                        currentHosts[tab.id] = targetUri.host
                    }
                    return false
                }

                if (scheme == "about") {
                    return false
                }
                if (scheme == "data" || scheme == "blob" || scheme == "javascript") {
                    return request.isForMainFrame
                }

                if (scheme == "file" && isAllowedOfflineArchiveUrl(urlString)) {
                    view?.settings?.allowFileAccess = true
                    return false
                }

                handleExternalUri(targetUri, view)
                return true
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                // Never block main-frame document requests to prevent blank white screens
                if (request.isForMainFrame) return null
                if (isAdBlockEnabledProvider()) {
                    val mainHost = currentHosts[tab.id]
                    if (AdBlocker.isBlocked(reqUrl, mainHost)) {
                        callbacks.onAdBlocked(tab.id)
                        return AdBlocker.emptyResponse()
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                val safeUrl = url.orEmpty()
                if (safeUrl == "about:blank") return
                videoPlayingByTab[tab.id] = false
                currentHosts[tab.id] = runCatching { Uri.parse(safeUrl).host }.getOrNull()
                callbacks.onPageStarted(
                    tabId = tab.id,
                    url = safeUrl,
                    canGoBack = view?.canGoBack() == true,
                    canGoForward = view?.canGoForward() == true
                )
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val safeUrl = url ?: view?.url.orEmpty()
                if (safeUrl == "about:blank") return
                if (!tab.isIncognito) {
                    runCatching { CookieManager.getInstance().flush() }
                    if (view != null) {
                        val snapshot = Bundle()
                        if (view.saveState(snapshot) != null) {
                            savedStates[tab.id] = snapshot
                        }
                    }
                } else {
                    view?.clearFormData()
                }
                val title = view?.title?.takeIf { it.isNotBlank() } ?: UrlUtils.extractDisplayDomain(safeUrl)
                if (isAdBlockEnabledProvider()) {
                    view?.evaluateJavascript(AdBlocker.COSMETIC_CLEANUP_JS, null)
                }
                if (isCookieBannerBlockEnabledProvider()) {
                    view?.evaluateJavascript(AdBlocker.COOKIE_BANNER_CLEANUP_JS, null)
                }
                if (isForceZoomEnabledProvider()) {
                    view?.evaluateJavascript(AdBlocker.FORCE_ZOOM_VIEWPORT_JS, null)
                }
                view?.evaluateJavascript(AdBlocker.VIDEO_PLAYBACK_OBSERVER_JS, null)
                enforceCacheLimitIfNeeded(force = false)
                callbacks.onPageFinished(
                    tabId = tab.id,
                    url = safeUrl,
                    title = title,
                    canGoBack = view?.canGoBack() == true,
                    canGoForward = view?.canGoForward() == true
                )
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: android.webkit.WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    val reqUrl = request.url?.toString().orEmpty()
                    val host = request.url?.host?.lowercase().orEmpty()
                    val upgradedAt = recentlyUpgradedHosts.remove(host)
                    if (reqUrl.startsWith("https://", true) &&
                        upgradedAt != null &&
                        System.currentTimeMillis() - upgradedAt < 8000L &&
                        view != null
                    ) {
                        // Site does not support HTTPS: fall back cleanly to HTTP once for this host
                        upgradedHttpsFallbackHosts.add(host)
                        val httpUrl = "http://" + reqUrl.substring(8)
                        callbacks.onPageStarted(tab.id, httpUrl, view.canGoBack(), view.canGoForward())
                        view.post { view.loadUrl(httpUrl) }
                        return
                    }
                    callbacks.onMainFrameLoadError(tab.id)
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: android.webkit.SslErrorHandler?,
                error: android.net.http.SslError?
            ) {
                // Always cancel untrusted TLS connections; only fall back to HTTP if Velo just auto-upgraded an HTTP URL
                handler?.cancel()
                val errUrl = error?.url.orEmpty()
                val uri = runCatching { Uri.parse(errUrl) }.getOrNull()
                val host = uri?.host?.lowercase().orEmpty()
                val upgradedAt = recentlyUpgradedHosts.remove(host)
                if (errUrl.startsWith("https://", true) &&
                    upgradedAt != null &&
                    System.currentTimeMillis() - upgradedAt < 8000L &&
                    view != null
                ) {
                    upgradedHttpsFallbackHosts.add(host)
                    val httpUrl = "http://" + errUrl.substring(8)
                    callbacks.onPageStarted(tab.id, httpUrl, view.canGoBack(), view.canGoForward())
                    view.post { view.loadUrl(httpUrl) }
                } else {
                    callbacks.onMainFrameLoadError(tab.id)
                }
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
                videoPlayingByTab[tab.id] = false
                val recoveryUrl = view?.url?.takeIf { it.isNotBlank() && it != "about:blank" } ?: tab.url
                pool.remove(tab.id)?.let { deadView ->
                    detachAndDestroy(deadView, clearCache = tab.isIncognito)
                }
                callbacks.onRendererCrashed(tab.id, recoveryUrl)
                return true
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
            callbacks.onDownloadRequested(
                tabId = tab.id,
                isIncognito = tab.isIncognito,
                url = url.orEmpty(),
                userAgent = userAgent.orEmpty(),
                contentDisposition = contentDisposition.orEmpty(),
                mimeType = mimeType ?: "application/octet-stream"
            )
        }

        return webView
    }

    private fun handlePopupTargetUrl(
        tab: BrowserTab,
        targetUrl: String,
        parentView: WebView?
    ): Boolean {
        val uri = runCatching { Uri.parse(targetUrl) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme == "http" || scheme == "https") {
            if (isAdBlockEnabledProvider() &&
                AdBlocker.isPopupOrAdRedirect(targetUrl, currentHosts[tab.id], isRedirect = false)
            ) {
                callbacks.onAdBlocked(tab.id)
                return true
            }
            if (AdBlocker.isDownloadableFileUrl(targetUrl)) {
                val mime = AdBlocker.guessDownloadMimeType(targetUrl) ?: "application/octet-stream"
                callbacks.onDownloadRequested(
                    tabId = tab.id,
                    isIncognito = tab.isIncognito,
                    url = targetUrl,
                    userAgent = parentView?.settings?.userAgentString.orEmpty(),
                    contentDisposition = "",
                    mimeType = mime
                )
                return true
            }
            callbacks.onOpenUrlInNewTab(targetUrl, tab.isIncognito)
            return true
        }
        if (scheme != "about" && scheme != "javascript" && scheme != "data" && scheme != "blob") {
            handleExternalUri(uri, parentView)
            return true
        }
        return false
    }

    private fun handleResolvedWindowUrl(
        tab: BrowserTab,
        targetUrl: String,
        isRedirect: Boolean,
        parentView: WebView?
    ) {
        val uri = runCatching { Uri.parse(targetUrl) }.getOrNull() ?: return
        val scheme = uri.scheme?.lowercase() ?: return
        if (scheme == "http" || scheme == "https") {
            if (isAdBlockEnabledProvider() &&
                AdBlocker.isPopupOrAdRedirect(targetUrl, currentHosts[tab.id], isRedirect = isRedirect)
            ) {
                callbacks.onAdBlocked(tab.id)
                return
            }
            if (AdBlocker.isDownloadableFileUrl(targetUrl)) {
                val mime = AdBlocker.guessDownloadMimeType(targetUrl) ?: "application/octet-stream"
                callbacks.onDownloadRequested(
                    tabId = tab.id,
                    isIncognito = tab.isIncognito,
                    url = targetUrl,
                    userAgent = parentView?.settings?.userAgentString.orEmpty(),
                    contentDisposition = "",
                    mimeType = mime
                )
                return
            }
            callbacks.onOpenUrlInNewTab(targetUrl, tab.isIncognito)
            return
        }
        if (scheme != "about" && scheme != "javascript" && scheme != "data" && scheme != "blob") {
            handleExternalUri(uri, parentView)
        }
    }

    private fun handleExternalUri(targetUri: Uri, webView: WebView?) {
        val rawUrl = targetUri.toString()
        val scheme = targetUri.scheme?.lowercase().orEmpty()
        if (scheme == "intent") {
            val outcome = parseSafeExternalIntent(rawUrl)
            val primaryIntent = outcome.intent
            if (primaryIntent != null) {
                val started = runCatching {
                    if (primaryIntent.resolveActivity(appContext.packageManager) != null) {
                        appContext.startActivity(primaryIntent)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (started) return
            }

            val fallbackUrl = outcome.browserFallbackUrl
            if (!fallbackUrl.isNullOrBlank()) {
                webView?.post { webView.loadUrl(fallbackUrl) }
                return
            }

            val targetPackage = outcome.packageName
            if (!targetPackage.isNullOrBlank()) {
                val marketIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=$targetPackage")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val marketStarted = runCatching {
                    if (marketIntent.resolveActivity(appContext.packageManager) != null) {
                        appContext.startActivity(marketIntent)
                        true
                    } else {
                        false
                    }
                }.getOrDefault(false)
                if (marketStarted) return
            }

            callbacks.onExternalAppFailed()
            return
        }

        val viewIntent = Intent(Intent.ACTION_VIEW, targetUri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launched = runCatching {
            if (viewIntent.resolveActivity(appContext.packageManager) != null) {
                appContext.startActivity(viewIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (!launched) {
            callbacks.onExternalAppFailed()
        }
    }

    private val cleanMobileUserAgent: String by lazy {
        buildCleanMobileUserAgent(appContext)
    }

    private fun applyDesktopModeIfNeeded(webView: WebView, tabId: String, desktop: Boolean) {
        if (activeDesktopFlags[tabId] == desktop) return
        activeDesktopFlags[tabId] = desktop
        val settings = webView.settings
        if (desktop) {
            settings.userAgentString = DESKTOP_USER_AGENT
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
        } else {
            settings.userAgentString = cleanMobileUserAgent
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
        }
    }

    private fun updateCacheMode(webView: WebView, isIncognito: Boolean) {
        webView.settings.cacheMode = if (isIncognito) {
            WebSettings.LOAD_NO_CACHE
        } else {
            WebSettings.LOAD_DEFAULT
        }
    }

    data class ParsedExternalIntent(
        val intent: Intent?,
        val browserFallbackUrl: String?,
        val packageName: String?
    )

    companion object {
        const val MAX_WEBVIEW_CACHE_BYTES: Long = 50L * 1024L * 1024L
        private const val CACHE_CHECK_INTERVAL_MS: Long = 3L * 60L * 1000L

        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

        private const val MOBILE_FALLBACK_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

        fun offlinePagesDir(context: Context): File = File(context.filesDir, "offline_pages")

        fun stripWebViewMarker(defaultUserAgent: String): String {
            if (defaultUserAgent.isBlank()) return MOBILE_FALLBACK_USER_AGENT
            return defaultUserAgent
                .replace("; wv)", ")")
                .replace("; wv;", ";")
                .replace(Regex("\\s+Version/\\d+\\.\\d+"), "")
        }

        private fun buildCleanMobileUserAgent(context: Context): String {
            val defaultUa = runCatching { WebSettings.getDefaultUserAgent(context) }.getOrNull().orEmpty()
            return stripWebViewMarker(defaultUa)
        }

        fun parseSafeExternalIntent(rawIntentUrl: String): ParsedExternalIntent {
            val parsed = runCatching {
                Intent.parseUri(rawIntentUrl, Intent.URI_INTENT_SCHEME).apply {
                    addCategory(Intent.CATEGORY_BROWSABLE)
                    component = null
                    selector = null
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }.getOrNull()

            val fallback = parsed?.getStringExtra("browser_fallback_url")?.takeIf {
                it.startsWith("http://", true) || it.startsWith("https://", true)
            }
            val pkg = parsed?.`package`?.takeIf { it.isNotBlank() }
            return ParsedExternalIntent(
                intent = parsed,
                browserFallbackUrl = fallback,
                packageName = pkg
            )
        }

        private fun webViewCacheDirs(context: Context): List<File> {
            val cacheRoot = context.cacheDir
            val webViewDefault = File(cacheRoot, "WebView/Default")
            return listOf(
                File(webViewDefault, "HTTP Cache"),
                File(webViewDefault, "Code Cache"),
                File(webViewDefault, "Cache"),
                File(cacheRoot, "http_cache")
            )
        }

        private val fallbackCacheExecutor = Executors.newSingleThreadExecutor()

        private fun clearDiskCacheFilesAsync(context: Context) {
            fallbackCacheExecutor.execute {
                pruneDirectoriesToMaxBytes(webViewCacheDirs(context), maxBytes = 0L)
            }
        }

        fun pruneDirectoriesToMaxBytes(dirs: List<File>, maxBytes: Long): Long {
            val files = ArrayList<File>()
            var totalBytes = 0L
            for (dir in dirs) {
                if (!dir.exists() || !dir.isDirectory) continue
                dir.walkTopDown().forEach { file ->
                    if (file.isFile) {
                        totalBytes += file.length()
                        files.add(file)
                    }
                }
            }
            if (totalBytes <= maxBytes) return 0L

            val targetBytes = if (maxBytes <= 0L) 0L else (maxBytes * 85L) / 100L
            files.sortBy { it.lastModified() }
            var deletedBytes = 0L
            for (file in files) {
                if (totalBytes - deletedBytes <= targetBytes) break
                val size = file.length()
                if (file.delete()) {
                    deletedBytes += size
                }
            }
            return deletedBytes
        }

        fun enqueueSystemDownload(
            context: Context,
            url: String,
            userAgent: String,
            contentDisposition: String,
            mimeType: String,
            isIncognito: Boolean = false
        ): Pair<Long, String>? {
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) {
                return null
            }
            val rawFileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                .ifBlank { "download_${System.currentTimeMillis()}" }
            val fileName = rawFileName
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .take(120)
                .ifBlank { "download_${System.currentTimeMillis()}" }
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return null
            val request = DownloadManager.Request(Uri.parse(url)).apply {
                setTitle(if (isIncognito) "Tệp ẩn danh" else fileName)
                setDescription(if (isIncognito) "Velo Đang tải ẩn danh" else "Velo Đang tải xuống")
                if (userAgent.isNotBlank()) addRequestHeader("User-Agent", userAgent)
                val cookies = CookieManager.getInstance().getCookie(url)
                if (!cookies.isNullOrBlank()) addRequestHeader("Cookie", cookies)
                setMimeType(mimeType)
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                @Suppress("DEPRECATION")
                if (isIncognito && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                    setVisibleInDownloadsUi(false)
                }
                try {
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                } catch (_: Exception) {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                }
            }
            val downloadId = dm.enqueue(request)
            return downloadId to fileName
        }

        fun queryDownloadMetadata(context: Context, systemDownloadId: Long): Pair<Long, String> {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                ?: return -1L to ""
            val query = DownloadManager.Query().setFilterById(systemDownloadId)
            return runCatching {
                dm.query(query)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val sizeIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        val uriIdx = cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                        val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else -1L
                        val localUri = if (uriIdx >= 0) cursor.getString(uriIdx).orEmpty() else ""
                        val pathOrContentUri = when {
                            localUri.startsWith("file://") -> Uri.parse(localUri).path.orEmpty()
                            localUri.startsWith("content://") -> localUri
                            else -> ""
                        }
                        size to pathOrContentUri
                    } else {
                        -1L to ""
                    }
                } ?: (-1L to "")
            }.getOrDefault(-1L to "")
        }
    }
}

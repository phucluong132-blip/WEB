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

interface WebViewEventCallbacks {
    fun onPageStarted(tabId: String, url: String)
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
}

/**
 * RAM-aware WebView pool that preserves live WebView instances across recompositions,
 * saves/restores Bundle state across OS backgrounding, auto-recovers from onRenderProcessGone,
 * enforces a 50MB disk cache limit, and safely handles downloads & external intents.
 */
class WebViewPoolManager(
    context: Context,
    private val isAdBlockEnabledProvider: () -> Boolean,
    private val isDataSaverEnabledProvider: () -> Boolean = { false },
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

    @Volatile
    private var lastCacheCheckMs: Long = 0L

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
                detachAndDestroy(webView, clearCache = isIncog)
                return true
            }
            return false
        }
    }

    fun getOrCreateWebView(tab: BrowserTab): WebView {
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
            existing.settings.javaScriptCanOpenWindowsAutomatically = !isAdBlockEnabledProvider()
            existing.visibility = View.VISIBLE
            existing.onResume()
            existing.resumeTimers()
            if (!tab.isHome && tab.url.isNotBlank() && existing.url.isNullOrBlank()) {
                val saved = savedStates.remove(tab.id)
                val restored = saved != null && existing.restoreState(saved) != null
                if (!restored) {
                    existing.loadUrl(tab.url)
                }
            }
            return existing
        }

        val webView = createConfiguredWebView(tab)
        pool[tab.id] = webView

        val saved = savedStates.remove(tab.id)
        val restored = saved != null && webView.restoreState(saved) != null
        if (!restored && tab.url.isNotBlank() && !tab.isHome) {
            webView.loadUrl(tab.url)
        }
        return webView
    }

    fun getExisting(tabId: String): WebView? = pool[tabId]

    fun loadUrl(tab: BrowserTab, url: String) {
        val webView = getOrCreateWebView(tab)
        updateCacheMode(webView, tab.isIncognito)
        currentHosts[tab.id] = runCatching { Uri.parse(url).host }.getOrNull()
        webView.onResume()
        webView.resumeTimers()
        webView.loadUrl(url)
    }

    fun pauseInactiveExcept(activeTabId: String?) {
        pool.forEach { (id, view) ->
            if (id == activeTabId) {
                view.onResume()
                view.resumeTimers()
                view.invalidate()
            } else {
                view.onPause()
            }
        }
    }

    fun pauseTab(tabId: String?) {
        if (tabId == null) return
        pool[tabId]?.onPause()
    }

    /**
     * Saves non-incognito WebView state bundles before pausing when the app moves to background,
     * so OS process/renderer reclamation never leaves a blank screen on return.
     */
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

    /**
     * Ensures the active WebView resumes cleanly with timers running and recovers automatically
     * if its content or renderer was lost while backgrounded.
     * Returns true if a new WebView instance had to be recreated.
     */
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
                if (!restored) {
                    existing.loadUrl(tab.url)
                }
            }
            existing.invalidate()
            return false
        }

        if (tab.url.isNotBlank()) {
            val recreated = getOrCreateWebView(tab)
            recreated.onResume()
            recreated.resumeTimers()
            if (recreated.url.isNullOrBlank()) {
                recreated.loadUrl(tab.url)
            } else {
                recreated.reload()
            }
            return true
        }
        return false
    }

    /**
     * Rebuilds a fresh WebView immediately after Android kills the WebView renderer process,
     * restoring state or reloading the current URL so the screen never remains white.
     */
    fun recoverAfterRendererGone(tab: BrowserTab, recoveryUrl: String): WebView {
        val targetUrl = recoveryUrl.ifBlank { tab.url }
        val freshView = getOrCreateWebView(tab.copy(url = targetUrl))
        freshView.visibility = View.VISIBLE
        freshView.onResume()
        freshView.resumeTimers()
        if (!freshView.url.isNullOrBlank()) {
            freshView.reload()
        } else if (targetUrl.isNotBlank() && !tab.isHome) {
            freshView.loadUrl(targetUrl)
        }
        return freshView
    }

    fun destroyTab(tabId: String, wasIncognito: Boolean, remainingIncognitoCount: Int) {
        savedStates.remove(tabId)
        activeDesktopFlags.remove(tabId)
        currentHosts.remove(tabId)
        incognitoTabIds.remove(tabId)
        pool.remove(tabId)?.let { detachAndDestroy(it, clearCache = wasIncognito) }

        if (wasIncognito && remainingIncognitoCount == 0) {
            clearIncognitoFootprint()
        }
    }

    fun destroyAll(clearIncognito: Boolean) {
        mainHandler.removeCallbacksAndMessages(null)
        savedStates.clear()
        activeDesktopFlags.clear()
        currentHosts.clear()
        incognitoTabIds.clear()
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
        Thread {
            pruneDirectoriesToMaxBytes(webViewCacheDirs(appContext), MAX_WEBVIEW_CACHE_BYTES)
        }.start()
    }

    private fun applyDataSaverSettings(settings: WebSettings, enabled: Boolean) {
        settings.loadsImagesAutomatically = !enabled
        settings.blockNetworkImage = enabled
    }

    private fun clearIncognitoFootprint() {
        runCatching {
            CookieManager.getInstance().removeSessionCookies(null)
            WebStorage.getInstance().deleteAllData()
        }
    }

    private fun detachAndDestroy(webView: WebView, clearCache: Boolean = false) {
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.stopLoading()
        webView.onPause()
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

    @SuppressLint("SetJavaScriptEnabled")
    private fun createConfiguredWebView(tab: BrowserTab): WebView {
        val webView = WebView(appContext).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isScrollbarFadingEnabled = true
            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
        }

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.setSupportMultipleWindows(true)
        settings.javaScriptCanOpenWindowsAutomatically = !isAdBlockEnabledProvider()
        settings.domStorageEnabled = true
        settings.setGeolocationEnabled(false)
        @Suppress("DEPRECATION")
        settings.saveFormData = false
        applyDataSaverSettings(settings, isDataSaverEnabledProvider())
        settings.builtInZoomControls = true
        settings.displayZoomControls = false
        settings.useWideViewPort = true
        settings.loadWithOverviewMode = true
        settings.mediaPlaybackRequiresUserGesture = true
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        settings.allowFileAccess = false
        settings.allowContentAccess = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            settings.safeBrowsingEnabled = true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            settings.offscreenPreRaster = false
        }

        updateCacheMode(webView, tab.isIncognito)
        applyDesktopModeIfNeeded(webView, tab.id, tab.isDesktopMode)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                callbacks.onProgressChanged(tab.id, newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onTitleReceived(tab.id, title)
                }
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
                        currentHosts[tab.id] = targetUri.host
                    }
                    return false
                }

                if (scheme == "about" || scheme == "data" || scheme == "blob" || scheme == "javascript") {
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
                currentHosts[tab.id] = runCatching { Uri.parse(safeUrl).host }.getOrNull()
                callbacks.onPageStarted(tab.id, safeUrl)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val safeUrl = url ?: view?.url.orEmpty()
                if (safeUrl == "about:blank") return
                runCatching { CookieManager.getInstance().flush() }
                if (!tab.isIncognito && view != null) {
                    val snapshot = Bundle()
                    if (view.saveState(snapshot) != null) {
                        savedStates[tab.id] = snapshot
                    }
                }
                val title = view?.title?.takeIf { it.isNotBlank() } ?: UrlUtils.extractDisplayDomain(safeUrl)
                if (isAdBlockEnabledProvider()) {
                    view?.evaluateJavascript(AdBlocker.COSMETIC_CLEANUP_JS, null)
                }
                enforceCacheLimitIfNeeded(force = false)
                callbacks.onPageFinished(
                    tabId = tab.id,
                    url = safeUrl,
                    title = title,
                    canGoBack = view?.canGoBack() == true,
                    canGoForward = view?.canGoForward() == true
                )
            }

            override fun onRenderProcessGone(
                view: WebView?,
                detail: RenderProcessGoneDetail?
            ): Boolean {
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

        private fun clearDiskCacheFilesAsync(context: Context) {
            Thread {
                pruneDirectoriesToMaxBytes(webViewCacheDirs(context), maxBytes = 0L)
            }.start()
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
                } catch (_: SecurityException) {
                    setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)
                }
            }
            val downloadId = dm.enqueue(request)
            return downloadId to fileName
        }
    }
}

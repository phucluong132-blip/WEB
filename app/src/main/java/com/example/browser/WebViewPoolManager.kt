package com.example.browser

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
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
import java.util.LinkedHashMap

interface WebViewEventCallbacks {
    fun onPageStarted(tabId: String, url: String)
    fun onPageFinished(tabId: String, url: String, title: String, canGoBack: Boolean, canGoForward: Boolean)
    fun onProgressChanged(tabId: String, progress: Int)
    fun onTitleReceived(tabId: String, title: String)
    fun onAdBlocked(tabId: String)
    fun onScrollDirectionChanged(tabId: String, hideToolbar: Boolean)
    fun onRendererCrashed(tabId: String)
    fun onDownloadRequested(
        tabId: String,
        isIncognito: Boolean,
        url: String,
        userAgent: String,
        contentDisposition: String,
        mimeType: String
    )
}

/**
 * RAM-aware WebView pool that keeps only a small LRU set of active WebViews in memory
 * and saves/destroys older background WebViews to minimize memory footprint on low-RAM devices.
 */
class WebViewPoolManager(
    private val context: Context,
    private val isAdBlockEnabledProvider: () -> Boolean,
    private val callbacks: WebViewEventCallbacks
) {
    private val maxPooledViews: Int = run {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        if (am?.isLowRamDevice == true) 2 else 4
    }

    private val savedStates = HashMap<String, Bundle>()
    private val activeDesktopFlags = HashMap<String, Boolean>()
    private val currentHosts = HashMap<String, String?>()
    private val incognitoTabIds = HashSet<String>()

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
            return existing
        }

        val webView = createConfiguredWebView(tab)
        pool[tab.id] = webView

        val saved = savedStates.remove(tab.id)
        if (saved != null) {
            webView.restoreState(saved)
        } else if (tab.url.isNotBlank() && !tab.isHome) {
            webView.loadUrl(tab.url)
        }
        return webView
    }

    fun getExisting(tabId: String): WebView? = pool[tabId]

    fun loadUrl(tab: BrowserTab, url: String) {
        val webView = getOrCreateWebView(tab)
        updateCacheMode(webView, tab.isIncognito)
        currentHosts[tab.id] = runCatching { Uri.parse(url).host }.getOrNull()
        webView.loadUrl(url)
    }

    fun pauseInactiveExcept(activeTabId: String?) {
        pool.forEach { (id, view) ->
            if (id == activeTabId) {
                view.onResume()
                view.resumeTimers()
            } else {
                view.onPause()
            }
        }
    }

    fun pauseTab(tabId: String?) {
        if (tabId == null) return
        pool[tabId]?.onPause()
    }

    fun pauseAll() {
        pool.values.forEach { it.onPause() }
    }

    fun resumeTab(tabId: String?) {
        if (tabId == null) return
        pool[tabId]?.let {
            it.onResume()
            it.resumeTimers()
        }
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
        savedStates.clear()
        activeDesktopFlags.clear()
        currentHosts.clear()
        incognitoTabIds.clear()
        pool.values.forEach { detachAndDestroy(it, clearCache = clearIncognito) }
        pool.clear()
        if (clearIncognito) {
            clearIncognitoFootprint()
        }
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
        webView.setOnScrollChangeListener(null)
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
        val webView = WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            // Enable hardware acceleration for smooth scrolling on all devices
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isScrollbarFadingEnabled = true
            scrollBarStyle = View.SCROLLBARS_INSIDE_OVERLAY
        }

        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.javaScriptCanOpenWindowsAutomatically = false
        settings.domStorageEnabled = true
        @Suppress("DEPRECATION")
        settings.databaseEnabled = false
        settings.setGeolocationEnabled(false)
        @Suppress("DEPRECATION")
        settings.saveFormData = false
        settings.loadsImagesAutomatically = true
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
            settings.offscreenPreRaster = false // Save RAM on low-end devices
        }

        updateCacheMode(webView, tab.isIncognito)
        applyDesktopModeIfNeeded(webView, tab.id, tab.isDesktopMode)

        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, false)

        var lastScrollY = 0
        var accumulatedDelta = 0
        webView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            val dy = scrollY - oldScrollY
            if (scrollY <= 12) {
                accumulatedDelta = 0
                callbacks.onScrollDirectionChanged(tab.id, false)
            } else {
                accumulatedDelta = if ((dy > 0 && accumulatedDelta < 0) || (dy < 0 && accumulatedDelta > 0)) {
                    dy
                } else {
                    accumulatedDelta + dy
                }
                if (accumulatedDelta > 42 && scrollY > lastScrollY) {
                    callbacks.onScrollDirectionChanged(tab.id, true)
                    accumulatedDelta = 0
                } else if (accumulatedDelta < -36) {
                    callbacks.onScrollDirectionChanged(tab.id, false)
                    accumulatedDelta = 0
                }
            }
            lastScrollY = scrollY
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
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val targetUri = request?.url ?: return false
                val scheme = targetUri.scheme?.lowercase() ?: return false
                if (scheme == "http" || scheme == "https") {
                    if (request.isForMainFrame) {
                        currentHosts[tab.id] = targetUri.host
                    }
                    return false
                }
                // Handle tel:, mailto:, etc. safely via external Intent
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW, targetUri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
                return true
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                if (isAdBlockEnabledProvider() && !request.isForMainFrame) {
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
                val title = view?.title?.takeIf { it.isNotBlank() } ?: UrlUtils.extractDisplayDomain(safeUrl)
                if (isAdBlockEnabledProvider()) {
                    view?.evaluateJavascript(AdBlocker.COSMETIC_CLEANUP_JS, null)
                }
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
                // Prevent whole-app crash if OS kills WebView renderer on low-RAM devices
                savedStates.remove(tab.id)
                pool.remove(tab.id)?.let { deadView ->
                    detachAndDestroy(deadView, clearCache = tab.isIncognito)
                }
                callbacks.onRendererCrashed(tab.id)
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

    private fun applyDesktopModeIfNeeded(webView: WebView, tabId: String, desktop: Boolean) {
        if (activeDesktopFlags[tabId] == desktop) return
        activeDesktopFlags[tabId] = desktop
        val settings = webView.settings
        if (desktop) {
            settings.userAgentString = DESKTOP_USER_AGENT
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
        } else {
            settings.userAgentString = null // Default mobile WebView UA
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
        }
    }

    private fun updateCacheMode(webView: WebView, isIncognito: Boolean) {
        webView.settings.cacheMode = when {
            isIncognito -> WebSettings.LOAD_NO_CACHE
            isNetworkAvailable() -> WebSettings.LOAD_DEFAULT
            else -> WebSettings.LOAD_CACHE_ELSE_NETWORK
        }
    }

    private fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/128.0.0.0 Safari/537.36"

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

package com.example.browser

import android.content.Context
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebViewDatabase
import org.json.JSONObject

/**
 * Isolates Normal cookies from Incognito sessions in a single lightweight WebView process.
 * Snapshots Normal cookies before entering Incognito, wipes active WebView storage for a
 * clean Incognito slate, and sequentially wipes Incognito traces before restoring Normal cookies on exit.
 */
class IncognitoCookieIsolator(private val context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "velo_cookie_vault",
        Context.MODE_PRIVATE
    )

    var isIncognitoSessionActive: Boolean
        get() = prefs.getBoolean(KEY_INCOGNITO_ACTIVE, false)
        private set(value) = prefs.edit().putBoolean(KEY_INCOGNITO_ACTIVE, value).apply()

    fun ensureWebViewCacheDirExists() {
        runCatching {
            val webViewCache = context.cacheDir.resolve("WebView")
            if (webViewCache.exists() && !webViewCache.isDirectory) {
                webViewCache.delete()
            }
            if (!webViewCache.exists()) {
                webViewCache.mkdirs()
            }
        }
    }

    fun restoreIfInterruptedInIncognito() {
        ensureWebViewCacheDirExists()
        if (isIncognitoSessionActive) {
            exitIncognitoAndRestoreNormal(isColdStartRecovery = true)
        }
    }

    fun enterIncognitoSession(normalUrlsToPreserve: List<String>) {
        if (isIncognitoSessionActive) return
        ensureWebViewCacheDirExists()

        val cm = CookieManager.getInstance()
        val snapshot = JSONObject()
        val uniqueOrigins = normalUrlsToPreserve
            .mapNotNull { extractOrigin(it) }
            .distinct()

        for (origin in uniqueOrigins) {
            val cookieStr = runCatching { cm.getCookie(origin) }.getOrNull()
            if (!cookieStr.isNullOrBlank()) {
                snapshot.put(origin, cookieStr)
            }
        }

        prefs.edit()
            .putString(KEY_NORMAL_COOKIE_SNAPSHOT, snapshot.toString())
            .putBoolean(KEY_INCOGNITO_ACTIVE, true)
            .apply()

        wipeActiveWebViewData(clearDiskCache = false)
    }

    fun exitIncognitoAndRestoreNormal(isColdStartRecovery: Boolean = false) {
        val rawSnapshot = prefs.getString(KEY_NORMAL_COOKIE_SNAPSHOT, null)
        prefs.edit()
            .remove(KEY_NORMAL_COOKIE_SNAPSHOT)
            .putBoolean(KEY_INCOGNITO_ACTIVE, false)
            .apply()

        ensureWebViewCacheDirExists()
        if (isColdStartRecovery) {
            runCatching {
                val defaultDir = context.cacheDir.resolve("WebView/Default")
                defaultDir.resolve("HTTP Cache").deleteRecursively()
                defaultDir.resolve("Code Cache").deleteRecursively()
            }
        }
        runCatching {
            WebStorage.getInstance().deleteAllData()
        }
        runCatching {
            @Suppress("DEPRECATION")
            WebViewDatabase.getInstance(context).clearFormData()
        }

        runCatching {
            val cm = CookieManager.getInstance()
            // Sequence cookie restore strictly inside removeAllCookies callback so
            // asynchronous cookie deletion never wipes restored normal session cookies.
            cm.removeAllCookies {
                if (!rawSnapshot.isNullOrBlank()) {
                    restoreCookieSnapshot(cm, rawSnapshot)
                } else {
                    cm.flush()
                }
            }
        }.onFailure {
            if (!rawSnapshot.isNullOrBlank()) {
                runCatching { restoreCookieSnapshot(CookieManager.getInstance(), rawSnapshot) }
            }
        }
    }

    private fun restoreCookieSnapshot(cm: CookieManager, rawSnapshot: String) {
        cm.setAcceptCookie(true)
        runCatching {
            val json = JSONObject(rawSnapshot)
            val keys = json.keys()
            while (keys.hasNext()) {
                val origin = keys.next()
                val cookieStr = json.optString(origin)
                splitCookieHeader(cookieStr).forEach { pair ->
                    cm.setCookie(origin, pair)
                }
            }
            cm.flush()
        }
    }

    fun wipeActiveWebViewData(clearDiskCache: Boolean) {
        ensureWebViewCacheDirExists()
        if (clearDiskCache) {
            runCatching {
                val defaultDir = context.cacheDir.resolve("WebView/Default")
                defaultDir.resolve("HTTP Cache").deleteRecursively()
                defaultDir.resolve("Code Cache").deleteRecursively()
            }
        }
        runCatching {
            val cm = CookieManager.getInstance()
            cm.removeAllCookies(null)
            cm.flush()
        }
        runCatching {
            WebStorage.getInstance().deleteAllData()
        }
        runCatching {
            @Suppress("DEPRECATION")
            WebViewDatabase.getInstance(context).clearFormData()
        }
    }

    companion object {
        private const val KEY_INCOGNITO_ACTIVE = "incognito_cookie_session_active"
        private const val KEY_NORMAL_COOKIE_SNAPSHOT = "normal_cookie_snapshot"

        fun extractOrigin(url: String): String? {
            if (url.isBlank()) return null
            return runCatching {
                val uri = Uri.parse(url)
                val scheme = uri.scheme?.lowercase() ?: return null
                val host = uri.host ?: return null
                if (scheme != "http" && scheme != "https") return null
                "$scheme://$host"
            }.getOrNull()
        }

        fun splitCookieHeader(rawCookieHeader: String): List<String> {
            if (rawCookieHeader.isBlank()) return emptyList()
            return rawCookieHeader.split(';')
                .map { it.trim() }
                .filter { it.contains('=') }
        }
    }
}

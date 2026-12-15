package com.example

import com.example.browser.AdBlocker
import com.example.browser.IncognitoCookieIsolator
import com.example.browser.ReaderExtractor
import com.example.browser.UrlUtils
import com.example.browser.WebViewPoolManager
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VeloWidthTier
import com.example.ui.theme.computeResponsiveMetrics
import com.example.update.AppUpdater
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BrowserCoreUnitTest {

    @Test
    fun adBlocker_blocksKnownTrackersAndAllowsCaptchas() {
        assertTrue(AdBlocker.isBlocked("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", "vnexpress.net"))
        assertTrue(AdBlocker.isBlocked("https://stats.g.doubleclick.net/r/collect", "example.com"))
        assertTrue(AdBlocker.isBlocked("https://analytics.google-analytics.com/collect", "wikipedia.org"))
        assertFalse(AdBlocker.isBlocked("https://vi.wikipedia.org/wiki/Android", "vi.wikipedia.org"))

        // Captcha providers & challenge scripts must never be blocked
        assertFalse(AdBlocker.isBlocked("https://www.google.com/recaptcha/api.js", "example.com"))
        assertFalse(AdBlocker.isBlocked("https://www.gstatic.com/recaptcha/releases/abc/recaptcha__vi.js", "example.com"))
        assertFalse(AdBlocker.isBlocked("https://www.recaptcha.net/recaptcha/api2/anchor", "example.com"))
        assertFalse(AdBlocker.isBlocked("https://challenges.cloudflare.com/turnstile/v0/api.js", "example.com"))
        assertFalse(AdBlocker.isBlocked("https://example.org/cdn-cgi/challenge-platform/h/g/orchestrate/chl_page/v1", "example.org"))
        assertFalse(AdBlocker.isBlocked("https://js.hcaptcha.com/1/api.js", "example.com"))
    }

    @Test
    fun urlUtils_resolvesDomainsAndSearchQueries() {
        assertEquals("https://github.com", UrlUtils.resolveInputToUrl("github.com"))
        assertEquals("https://vnexpress.net/tin-tuc", UrlUtils.resolveInputToUrl("https://vnexpress.net/tin-tuc"))
        val searchUrl = UrlUtils.resolveInputToUrl("trình duyệt android nhẹ")
        assertTrue(searchUrl.startsWith("https://www.google.com/search?q="))
        assertEquals("wikipedia.org", UrlUtils.extractDisplayDomain("https://www.wikipedia.org/wiki/Main_Page"))
    }

    @Test
    fun readerExtractor_parsesArticleJsonSafely() {
        val raw = "\"{\\\"title\\\":\\\"Velo Browser\\\",\\\"byline\\\":\\\"Tech\\\",\\\"url\\\":\\\"https://example.com\\\",\\\"paragraphs\\\":[\\\"First paragraph with enough words.\\\",\\\"## Heading Two\\\"]}\""
        val article = ReaderExtractor.parseExtractedJson(raw)
        assertNotNull(article)
        assertEquals("Velo Browser", article?.title)
        assertEquals(2, article?.paragraphs?.size)
    }

    @Test
    fun appUpdater_parsesVersionJsonCorrectly() {
        val json = """
            {
              "versionCode": 2,
              "versionName": "1.1.0",
              "changelog": ["Tối ưu RAM", "Thêm cập nhật trong ứng dụng"],
              "apkUrl": "https://github.com/velobrowser/velo-android/releases/download/v1.1.0/velo.apk"
            }
        """.trimIndent()
        val parsed = AppUpdater.parseVersionJson(json)
        assertNotNull(parsed)
        assertEquals(2, parsed?.versionCode)
        assertEquals("1.1.0", parsed?.versionName)
        assertEquals(2, parsed?.changelog?.size)
        assertNull(AppUpdater.parseVersionJson("{\"versionCode\":0}"))

        assertEquals(
            "https://raw.githubusercontent.com/phucluong132-blip/WEB/main/version.json",
            AppUpdater.DEFAULT_VERSION_JSON_URL
        )
        val rootStyleJson = """
            {
              "versionCode": 1,
              "versionName": "1.0",
              "changelog": "Phiên bản đầu tiên của trình duyệt Velo",
              "apkUrl": "https://github.com/phucluong132-blip/WEB/releases/latest/download/app-debug.apk"
            }
        """.trimIndent()
        val rootParsed = AppUpdater.parseVersionJson(rootStyleJson)
        assertNotNull(rootParsed)
        assertEquals(1, rootParsed?.versionCode)
        assertEquals("1.0", rootParsed?.versionName)
        assertEquals(listOf("Phiên bản đầu tiên của trình duyệt Velo"), rootParsed?.changelog)
    }

    @Test
    fun incognitoCookieIsolator_extractsOriginAndSplitsCookies() {
        assertEquals("https://github.com", IncognitoCookieIsolator.extractOrigin("https://github.com/velobrowser/app?tab=1"))
        assertEquals("http://example.org", IncognitoCookieIsolator.extractOrigin("http://example.org/login"))
        assertNull(IncognitoCookieIsolator.extractOrigin("file:///sdcard/test.html"))
        assertNull(IncognitoCookieIsolator.extractOrigin(""))

        val cookies = IncognitoCookieIsolator.splitCookieHeader("session=abc123; theme=dark; invalid; pref=1=2")
        assertEquals(listOf("session=abc123", "theme=dark", "pref=1=2"), cookies)
        assertTrue(IncognitoCookieIsolator.splitCookieHeader("   ").isEmpty())
    }

    @Test
    fun webViewUserAgent_stripsWvAndVersionMarkers() {
        val raw = "Mozilla/5.0 (Linux; Android 14; Pixel 7; wv) AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/131.0.6778.39 Mobile Safari/537.36"
        val cleaned = WebViewPoolManager.stripWebViewMarker(raw)
        assertFalse(cleaned.contains("; wv"))
        assertFalse(cleaned.contains("Version/4.0"))
        assertTrue(cleaned.contains("Chrome/131.0.6778.39"))
    }

    @Test
    fun appUpdater_stripsUtf8BomWhenParsing() {
        val bomJson = "\uFEFF{\"versionCode\": 2, \"versionName\": \"1.1\", \"changelog\": [\"Fix\"], \"apkUrl\": \"https://example.com/app.apk\"}"
        val parsed = AppUpdater.parseVersionJson(bomJson)
        assertNotNull(parsed)
        assertEquals(2, parsed?.versionCode)
    }

    @Test
    fun appUpdater_validatesApkZipMagicBytes() {
        assertTrue(AppUpdater.hasApkZipMagicBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04)))
        assertFalse(AppUpdater.hasApkZipMagicBytes("<!DOCTYPE html>".toByteArray()))
        assertFalse(AppUpdater.hasApkZipMagicBytes(byteArrayOf(0x50)))
    }

    @Test
    fun responsiveMetrics_adaptsAcrossPhoneAndTabletWidths() {
        val narrow = computeResponsiveMetrics(maxWidth = 320.dp, maxHeight = 580.dp)
        assertEquals(VeloWidthTier.COMPACT_NARROW, narrow.widthTier)
        assertTrue(narrow.isShortHeight)
        assertEquals(3, narrow.speedDialColumns)
        assertEquals(3, narrow.menuGridColumns)

        val standard = computeResponsiveMetrics(maxWidth = 411.dp, maxHeight = 890.dp)
        assertEquals(VeloWidthTier.COMPACT_STANDARD, standard.widthTier)
        assertFalse(standard.isShortHeight)
        assertEquals(4, standard.speedDialColumns)
        assertEquals(4, standard.menuGridColumns)

        val expanded = computeResponsiveMetrics(maxWidth = 720.dp, maxHeight = 1024.dp)
        assertEquals(VeloWidthTier.EXPANDED, expanded.widthTier)
        assertEquals(5, expanded.speedDialColumns)
        assertTrue(expanded.homeBrandFontSize > narrow.homeBrandFontSize)
        assertTrue(expanded.showFullTabStrip)
        assertFalse(narrow.showFullTabStrip)
        assertTrue(expanded.shelfHeight > narrow.shelfHeight)
    }

    @Test
    fun launcherCalculator_evaluatesMathAndRejectsUrls() {
        assertEquals("100", com.example.browser.LauncherCalculator.evaluate("25 * 4"))
        assertEquals("7.5", com.example.browser.LauncherCalculator.evaluate("(10 + 5) / 2"))
        assertEquals("2.5", com.example.browser.LauncherCalculator.evaluate("10÷4"))
        assertEquals("14", com.example.browser.LauncherCalculator.evaluate("2 + 3 × 4"))
        assertNull(com.example.browser.LauncherCalculator.evaluate("github.com"))
        assertNull(com.example.browser.LauncherCalculator.evaluate("2026"))
        assertNull(com.example.browser.LauncherCalculator.evaluate("10 / 0"))
    }

    @Test
    fun adBlocker_detectsPopupsAndDownloadableUrlsSafely() {
        assertTrue(AdBlocker.isPopupOrAdRedirect("https://popads.net/go/123", "example.com", isRedirect = true))
        assertTrue(AdBlocker.isPopupOrAdRedirect("https://promo.example.org/popunder?id=9", "news.vn", isRedirect = true))
        assertFalse(AdBlocker.isPopupOrAdRedirect("https://challenges.cloudflare.com/turnstile/v0/api.js", "news.vn", isRedirect = true))
        assertFalse(AdBlocker.isPopupOrAdRedirect("https://news.vn/article/123", "news.vn", isRedirect = false))

        assertTrue(AdBlocker.isDownloadableFileUrl("https://github.com/app/releases/download/v1.0/velo.apk"))
        assertTrue(AdBlocker.isDownloadableFileUrl("https://example.com/archive/docs.zip?token=abc"))
        assertTrue(AdBlocker.isDownloadableFileUrl("https://example.com/guide.pdf#page=2"))
        assertEquals(
            "application/vnd.android.package-archive",
            AdBlocker.guessDownloadMimeType("https://example.com/velo.apk")
        )
        assertFalse(AdBlocker.isDownloadableFileUrl("https://example.com/news/article.html"))
        assertFalse(AdBlocker.isDownloadableFileUrl("https://example.com/"))
    }

    @Test
    fun webViewCachePruner_enforcesMaxLimitAndDeletesOldestFirst() {
        val tempRoot = kotlin.io.path.createTempDirectory("velo_cache_test").toFile()
        try {
            val cacheSub = java.io.File(tempRoot, "HTTP Cache").apply { mkdirs() }
            val oldFile = java.io.File(cacheSub, "old.bin").apply {
                writeBytes(ByteArray(600))
                setLastModified(1_000L)
            }
            val newFile = java.io.File(cacheSub, "new.bin").apply {
                writeBytes(ByteArray(600))
                setLastModified(5_000L)
            }
            val deleted = WebViewPoolManager.pruneDirectoriesToMaxBytes(listOf(cacheSub), maxBytes = 800L)
            assertTrue(deleted >= 600L)
            assertFalse(oldFile.exists())
            assertTrue(newFile.exists())
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun externalIntentParser_sanitizesIntentUriAndExtractsFallback() {
        val parsed = WebViewPoolManager.parseSafeExternalIntent(
            "intent://scan/#Intent;scheme=zxing;package=com.google.zxing.client.android;S.browser_fallback_url=https%3A%2F%2Fexample.com%2Ffallback;end"
        )
        assertNotNull(parsed.intent)
        assertNull(parsed.intent?.component)
        assertNull(parsed.intent?.selector)
        assertEquals("com.google.zxing.client.android", parsed.packageName)
        assertEquals("https://example.com/fallback", parsed.browserFallbackUrl)
    }
}

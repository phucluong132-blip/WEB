package com.example

import androidx.compose.ui.unit.dp
import com.example.browser.AdBlocker
import com.example.browser.IncognitoCookieIsolator
import com.example.browser.QrCodeUtils
import com.example.browser.ReaderBlock
import com.example.browser.ReaderExtractor
import com.example.browser.SearchEngine
import com.example.browser.SearchSuggestHelper
import com.example.browser.UrlUtils
import com.example.browser.WebViewPoolManager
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
    fun urlUtils_resolvesDomainsAndSearchEnginesCorrectly() {
        assertEquals("https://github.com", UrlUtils.resolveInputToUrl("github.com"))
        assertEquals("https://vnexpress.net/tin-tuc", UrlUtils.resolveInputToUrl("https://vnexpress.net/tin-tuc"))
        assertEquals("file:///data/user/0/page.mht", UrlUtils.resolveInputToUrl("file:///data/user/0/page.mht"))

        val googleSearch = UrlUtils.resolveInputToUrl("trình duyệt android nhẹ", SearchEngine.GOOGLE)
        assertTrue(googleSearch.startsWith("https://www.google.com/search?q="))

        val ddgSearch = UrlUtils.resolveInputToUrl("kotlin compose", SearchEngine.DUCKDUCKGO)
        assertTrue(ddgSearch.startsWith("https://duckduckgo.com/?q="))

        val bingSearch = UrlUtils.resolveInputToUrl("android webview", SearchEngine.BING)
        assertTrue(bingSearch.startsWith("https://www.bing.com/search?q="))

        assertEquals("wikipedia.org", UrlUtils.extractDisplayDomain("https://www.wikipedia.org/wiki/Main_Page"))
        assertEquals("Trang ngoại tuyến", UrlUtils.extractDisplayDomain("file:///data/app/offline_pages/demo.mht"))

        val translated = UrlUtils.buildTranslateToVietnameseUrl("https://en.wikipedia.org/wiki/Android")
        assertTrue(translated.startsWith("https://translate.google.com/translate?sl=auto&tl=vi&u="))
        assertTrue(translated.contains("wikipedia.org"))
    }

    @Test
    fun searchSuggestHelper_parsesOpenSearchSuggestions() {
        val raw = """["android",["android studio","android auto","android","android 15"]]"""
        val suggestions = SearchSuggestHelper.parseOpenSearchSuggestJson(raw, originalQuery = "android")
        assertEquals(listOf("android studio", "android auto", "android 15"), suggestions)
        assertTrue(SearchSuggestHelper.parseOpenSearchSuggestJson("{}").isEmpty())
    }

    @Test
    fun readerExtractor_parsesArticleTextAndImages() {
        val rawJsJson = """
            {
              "title": "Tin công nghệ mới",
              "byline": "Velo Editorial",
              "url": "https://example.com/bai-viet",
              "blocks": [
                {"type": "text", "text": "Đoạn mở đầu dài hơn hai mươi bốn ký tự để kiểm tra bộ lọc."},
                {"type": "img", "url": "https://example.com/photo.jpg", "caption": "Ảnh minh họa"},
                {"type": "text", "text": "## Tiêu đề mục nhỏ"}
              ]
            }
        """.trimIndent()
        val parsed = ReaderExtractor.parseExtractedJson(rawJsJson)
        assertNotNull(parsed)
        assertEquals("Tin công nghệ mới", parsed?.title)
        assertEquals("Velo Editorial", parsed?.byline)
        assertEquals(3, parsed?.blocks?.size)
        assertTrue(parsed?.blocks?.get(0) is ReaderBlock.Paragraph)
        assertTrue(parsed?.blocks?.get(1) is ReaderBlock.ImageItem)
        assertEquals("Ảnh minh họa", (parsed?.blocks?.get(1) as ReaderBlock.ImageItem).caption)
        assertNull(ReaderExtractor.parseExtractedJson("null"))
    }

    @Test
    fun qrCodeUtils_generatesNonNullSquareBitmap() {
        val bitmap = QrCodeUtils.generateQrBitmap("https://github.com", sizePx = 128)
        assertNotNull(bitmap)
        assertEquals(128, bitmap?.width)
        assertEquals(128, bitmap?.height)
        assertNull(QrCodeUtils.generateQrBitmap("   ", sizePx = 128))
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
    fun adBlocker_detectsPopupsAndDownloadableUrlsSafely() {
        assertTrue(AdBlocker.isPopupOrAdRedirect("https://popads.net/go/123", "example.com", isRedirect = true))
        assertTrue(AdBlocker.isPopupOrAdRedirect("https://promo.example.org/popunder?id=9", "news.vn", isRedirect = true))
        assertFalse(AdBlocker.isPopupOrAdRedirect("https://popads.net/go/123", null, isRedirect = true))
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

    @Test
    fun cookieBannerCleanup_protectsMainContainersAndBiometricFallbackHandlesMissingHardware() {
        val js = AdBlocker.COOKIE_BANNER_CLEANUP_JS
        assertTrue(js.contains("tag === 'body'"))
        assertTrue(js.contains("tag === 'main'"))
        assertTrue(js.contains("el.querySelector('main, article')"))
        assertTrue(js.contains("cs.position === 'fixed'"))

        assertTrue(
            com.example.browser.IncognitoBiometricHelper.isRecoverableHardwareOrCredentialUnavailable(
                androidx.biometric.BiometricPrompt.ERROR_NO_BIOMETRICS
            )
        )
        assertTrue(
            com.example.browser.IncognitoBiometricHelper.isRecoverableHardwareOrCredentialUnavailable(
                androidx.biometric.BiometricPrompt.ERROR_HW_NOT_PRESENT
            )
        )
        assertFalse(
            com.example.browser.IncognitoBiometricHelper.isRecoverableHardwareOrCredentialUnavailable(
                androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED
            )
        )
    }

    @Test
    fun qrCodeUtils_unpacksStridedYuvAndDecodesGeneratedQrSafely() {
        val size = 120
        val bmp = QrCodeUtils.generateQrBitmap("https://velo.browser/qr-test", sizePx = size)
        assertNotNull(bmp)
        val bitmap = bmp!!

        // Convert bitmap to strided Y plane (rowStride = width + 24 padding bytes per row)
        val rowStride = size + 24
        val stridedY = ByteArray(rowStride * size) { 0x7F }
        for (y in 0 until size) {
            for (x in 0 until size) {
                val pixel = bitmap.getPixel(x, y)
                val lum = ((pixel shr 16) and 0xFF)
                stridedY[y * rowStride + x] = lum.toByte()
            }
        }

        val decoded = QrCodeUtils.decodeQrFromYuv(
            yPlaneBytes = stridedY,
            rowStride = rowStride,
            width = size,
            height = size,
            pixelStride = 1
        )
        assertEquals("https://velo.browser/qr-test", decoded)

        // Short/corrupted YUV buffer must safely return null instead of crashing
        val undersized = ByteArray(10)
        assertNull(QrCodeUtils.unpackYPlaneTightly(undersized, rowStride = 200, pixelStride = 1, width = 100, height = 100))
        assertNull(QrCodeUtils.decodeQrFromYuv(undersized, rowStride = 200, width = 100, height = 100))
    }

    @Test
    fun urlUtils_upgradesPublicHttpToHttpsButSkipsLocalHosts() {
        assertEquals("https://example.com/news?a=1", UrlUtils.upgradeToHttpsIfNeeded("http://example.com/news?a=1"))
        assertEquals("https://already-secure.org/path", UrlUtils.upgradeToHttpsIfNeeded("https://already-secure.org/path"))
        assertEquals("http://localhost:8080/dev", UrlUtils.upgradeToHttpsIfNeeded("http://localhost:8080/dev"))
        assertEquals("http://127.0.0.1:3000/", UrlUtils.upgradeToHttpsIfNeeded("http://127.0.0.1:3000/"))
        assertEquals("http://192.168.1.1/admin", UrlUtils.upgradeToHttpsIfNeeded("http://192.168.1.1/admin"))
        assertEquals("http://10.0.2.2:8080/", UrlUtils.upgradeToHttpsIfNeeded("http://10.0.2.2:8080/"))
        assertEquals("http://172.16.0.5/router", UrlUtils.upgradeToHttpsIfNeeded("http://172.16.0.5/router"))
    }
}

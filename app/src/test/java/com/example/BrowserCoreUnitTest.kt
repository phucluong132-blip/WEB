package com.example

import com.example.browser.AdBlocker
import com.example.browser.ReaderExtractor
import com.example.browser.UrlUtils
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
    fun adBlocker_blocksKnownTrackersAndSubdomains() {
        assertTrue(AdBlocker.isBlocked("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js", "vnexpress.net"))
        assertTrue(AdBlocker.isBlocked("https://stats.g.doubleclick.net/r/collect", "example.com"))
        assertTrue(AdBlocker.isBlocked("https://analytics.google-analytics.com/collect", "wikipedia.org"))
        assertFalse(AdBlocker.isBlocked("https://vi.wikipedia.org/wiki/Android", "vi.wikipedia.org"))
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
    }
}

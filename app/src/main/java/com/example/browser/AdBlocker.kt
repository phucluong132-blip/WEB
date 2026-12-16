package com.example.browser

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.net.URLEncoder

/**
 * Lightweight, zero-overhead ad, tracker & cookie-banner blocker using O(1) domain suffix lookup.
 */
object AdBlocker {

    private val blockedHosts: HashSet<String> = hashSetOf(
        // Major Ad Networks
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "amazon-adsystem.com",
        "adnxs.com",
        "adsrvr.org",
        "adform.net",
        "adcolony.com",
        "applovin.com",
        "adsterra.com",
        "adroll.com",
        "advertising.com",
        "bidswitch.net",
        "casalemedia.com",
        "criteo.com",
        "criteo.net",
        "doubleverify.com",
        "indexww.com",
        "lijit.com",
        "media.net",
        "mgid.com",
        "moatads.com",
        "mopub.com",
        "openx.net",
        "outbrain.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "pubmatic.com",
        "revcontent.com",
        "rubiconproject.com",
        "serving-sys.com",
        "sharethrough.com",
        "smartadserver.com",
        "spotxchange.com",
        "taboola.com",
        "teads.tv",
        "triplelift.com",
        "unityads.unity3d.com",
        "vungle.com",
        "yieldmo.com",
        "zedo.com",
        "33across.com",
        "ads.yahoo.com",
        "gemini.yahoo.com",
        "ads.twitter.com",
        "ads-api.twitter.com",
        "analytics.tiktok.com",
        "ads.tiktok.com",
        "admicro.vn",
        "eclick.vn",
        "adtima.vn",
        "polyad.net",
        "novanet.vn",
        "onclickads.net",
        "popmyads.com",
        "exoclick.com",
        "juicyads.com",
        "trafficjunky.net",
        "hilltopads.net",
        "admaven.com",
        "clickadu.com",
        // Trackers & Telemetry
        "google-analytics.com",
        "ssl.google-analytics.com",
        "googletagmanager.com",
        "googletagservices.com",
        "connect.facebook.net",
        "pixel.facebook.com",
        "scorecardresearch.com",
        "quantserve.com",
        "hotjar.com",
        "mixpanel.com",
        "amplitude.com",
        "adjust.com",
        "appsflyer.com",
        "branch.io",
        "chartbeat.com",
        "segment.io",
        "segment.com",
        "sentry.io",
        "bugsnag.com",
        "clarity.ms",
        "mc.yandex.ru",
        "omtrdc.net",
        "demdex.net",
        "krxd.net",
        "bluekai.com",
        "rlcdn.com",
        "tapad.com",
        "exelator.com",
        "mathtag.com",
        "turn.com",
        "addthis.com",
        "sharethis.com",
        "newrelic.com",
        "nr-data.net"
    )

    private val blockedPathKeywords = arrayOf(
        "/pagead/",
        "/adsid/",
        "/adserver/",
        "/ad_banner",
        "/popunder",
        "googlesyndication",
        "doubleclick.net"
    )

    private val redirectAdPathKeywords = arrayOf(
        "/popunder",
        "/popupad",
        "/adclick",
        "/adserver/",
        "/afu.php",
        "/redirectad"
    )

    private val downloadableExtensions: Map<String, String> = mapOf(
        ".apk" to "application/vnd.android.package-archive",
        ".zip" to "application/zip",
        ".rar" to "application/vnd.rar",
        ".7z" to "application/x-7z-compressed",
        ".tar" to "application/x-tar",
        ".gz" to "application/gzip",
        ".pdf" to "application/pdf",
        ".doc" to "application/msword",
        ".docx" to "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        ".xls" to "application/vnd.ms-excel",
        ".xlsx" to "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        ".ppt" to "application/vnd.ms-powerpoint",
        ".pptx" to "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        ".csv" to "text/csv",
        ".epub" to "application/epub+zip",
        ".mp3" to "audio/mpeg",
        ".m4a" to "audio/mp4",
        ".wav" to "audio/wav",
        ".mp4" to "video/mp4",
        ".mkv" to "video/x-matroska",
        ".mov" to "video/quicktime"
    )

    private val captchaAllowHosts = arrayOf(
        "recaptcha.net",
        "gstatic.com",
        "challenges.cloudflare.com",
        "hcaptcha.com",
        "arkoselabs.com",
        "funcaptcha.com",
        "geetest.com",
        "mtcaptcha.com"
    )

    private val captchaAllowPathKeywords = arrayOf(
        "/recaptcha/",
        "/cdn-cgi/challenge",
        "/hcaptcha/",
        "/turnstile/"
    )

    fun isBlocked(url: String, mainPageHost: String?): Boolean {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false

        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false
        if (mainPageHost != null && host == mainPageHost.lowercase().removePrefix("www.")) {
            return false
        }

        if (isCaptchaAllowed(host, url)) return false
        if (isBlockedHost(host)) return true

        val lowerUrl = url.lowercase()
        for (keyword in blockedPathKeywords) {
            if (lowerUrl.contains(keyword)) return true
        }
        return false
    }

    fun isPopupOrAdRedirect(url: String, currentHost: String?, isRedirect: Boolean): Boolean {
        if (currentHost == null) return false
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "http" && scheme != "https") return false

        val host = uri.host?.lowercase()?.removePrefix("www.") ?: return false
        if (host == currentHost.lowercase().removePrefix("www.")) {
            return false
        }
        if (isCaptchaAllowed(host, url)) return false
        if (isBlockedHost(host)) return true

        val lowerPath = uri.path.orEmpty().lowercase()
        for (keyword in redirectAdPathKeywords) {
            if (lowerPath.contains(keyword)) return true
        }
        if (isRedirect) {
            val lowerUrl = url.lowercase()
            for (keyword in blockedPathKeywords) {
                if (lowerUrl.contains(keyword)) return true
            }
        }
        return false
    }

    fun isDownloadableFileUrl(url: String): Boolean {
        return guessDownloadMimeType(url) != null
    }

    fun guessDownloadMimeType(url: String): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val path = uri.path?.lowercase()?.trim() ?: return null
        if (path.isBlank() || path.endsWith("/")) return null
        for ((ext, mime) in downloadableExtensions) {
            if (path.endsWith(ext)) return mime
        }
        return null
    }

    private fun isCaptchaAllowed(host: String, url: String): Boolean {
        for (allowHost in captchaAllowHosts) {
            if (host == allowHost || host.endsWith(".$allowHost")) {
                return true
            }
        }
        val lowerUrl = url.lowercase()
        for (allowKeyword in captchaAllowPathKeywords) {
            if (lowerUrl.contains(allowKeyword)) {
                return true
            }
        }
        return false
    }

    private fun isBlockedHost(host: String): Boolean {
        var current: String? = host
        while (current != null && current.contains('.')) {
            if (blockedHosts.contains(current)) return true
            val dotIndex = current.indexOf('.')
            current = if (dotIndex >= 0 && dotIndex + 1 < current.length) {
                current.substring(dotIndex + 1)
            } else {
                null
            }
        }
        return false
    }

    fun emptyResponse(): WebResourceResponse {
        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
    }

    const val COSMETIC_CLEANUP_JS: String = """
        (function() {
            try {
                if (document.getElementById('velo-adblock-style')) return;
                var style = document.createElement('style');
                style.id = 'velo-adblock-style';
                style.textContent = 'ins.adsbygoogle, [id^="google_ads_"], [id*="div-gpt-ad"], .adsbygoogle, .ad-banner, .ad-container, [data-ad-slot] { display: none !important; height: 0 !important; min-height: 0 !important; }';
                (document.head || document.documentElement).appendChild(style);
            } catch (e) {}
        })();
    """

    const val COOKIE_BANNER_CLEANUP_JS: String = """
        (function() {
            try {
                if (!document.getElementById('velo-cookie-style')) {
                    var style = document.createElement('style');
                    style.id = 'velo-cookie-style';
                    style.textContent = '#onetrust-banner-sdk, #onetrust-consent-sdk, #CybotCookiebotDialog, .cc-window, .qc-cmp2-container, .fc-consent-root { display: none !important; visibility: hidden !important; pointer-events: none !important; height: 0 !important; }';
                    (document.head || document.documentElement).appendChild(style);
                }
                var runCleanup = function() {
                    try {
                        var candidates = document.querySelectorAll('[id*="cookie-consent" i], [id*="cookie-banner" i], [id*="cookie-notice" i], [class*="cookie-consent" i], [class*="cookie-banner" i], [class*="cookie-notice" i], [aria-label*="cookie consent" i]');
                        for (var i = 0; i < candidates.length; i++) {
                            var el = candidates[i];
                            var tag = el.tagName ? el.tagName.toLowerCase() : '';
                            if (tag === 'html' || tag === 'body' || tag === 'main' || tag === 'article' || tag === 'section') continue;
                            if (el.querySelector('main, article')) continue;
                            var cs = getComputedStyle(el);
                            var role = (el.getAttribute('role') || '').toLowerCase();
                            if (cs.position === 'fixed' || cs.position === 'sticky' || role === 'dialog' || role === 'alertdialog') {
                                el.style.setProperty('display', 'none', 'important');
                                el.style.setProperty('visibility', 'hidden', 'important');
                                el.style.setProperty('pointer-events', 'none', 'important');
                            }
                        }
                        if (document.body && getComputedStyle(document.body).overflow === 'hidden') {
                            var blockers = document.querySelectorAll('#onetrust-consent-sdk, #CybotCookiebotDialog, .qc-cmp2-container, .fc-consent-root');
                            if (blockers.length > 0) {
                                document.documentElement.style.setProperty('overflow', 'auto', 'important');
                                document.body.style.setProperty('overflow', 'auto', 'important');
                            }
                        }
                    } catch (e) {}
                };
                runCleanup();
                if (!window.__veloCookieTimerScheduled) {
                    window.__veloCookieTimerScheduled = true;
                    setTimeout(runCleanup, 800);
                    setTimeout(runCleanup, 2000);
                }
            } catch (e) {}
        })();
    """

    const val FORCE_ZOOM_VIEWPORT_JS: String = """
        (function() {
            try {
                var metas = document.querySelectorAll('meta[name="viewport"]');
                if (metas.length > 0) {
                    var content = metas[0].getAttribute('content') || '';
                    content = content
                        .replace(/user-scalable\s*=\s*(no|0|false)/gi, 'user-scalable=yes')
                        .replace(/maximum-scale\s*=\s*[0-9.]+/gi, 'maximum-scale=5.0');
                    if (content.indexOf('user-scalable') === -1) {
                        content += ', user-scalable=yes';
                    }
                    metas[0].setAttribute('content', content);
                }
            } catch (e) {}
        })();
    """

    const val VIDEO_PLAYBACK_OBSERVER_JS: String = """
        (function() {
            try {
                if (window.__veloVideoHooked) return;
                window.__veloVideoHooked = true;
                var notify = function() {
                    try {
                        var videos = document.querySelectorAll('video');
                        var playing = false;
                        for (var i = 0; i < videos.length; i++) {
                            var v = videos[i];
                            if (!v.paused && !v.ended && v.readyState > 2) {
                                playing = true;
                                break;
                            }
                        }
                        if (window.VeloVideoBridge) {
                            window.VeloVideoBridge.onVideoStateChanged(playing);
                        }
                    } catch (e) {}
                };
                document.addEventListener('play', notify, true);
                document.addEventListener('pause', notify, true);
                document.addEventListener('ended', notify, true);
            } catch (e) {}
        })();
    """
}

object UrlUtils {
    private val domainPattern = Regex(
        "^(https?://)?([a-zA-Z0-9-]+\\.)+[a-zA-Z]{2,}(:\\d+)?(/.*)?$"
    )
    private val ipPattern = Regex(
        "^(https?://)?(\\d{1,3}\\.){3}\\d{1,3}(:\\d+)?(/.*)?$"
    )

    fun resolveInputToUrl(
        rawInput: String,
        searchEngine: SearchEngine = SearchEngine.GOOGLE
    ): String {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ""

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true) ||
            trimmed.startsWith("about:", ignoreCase = true) ||
            trimmed.startsWith("file://", ignoreCase = true)
        ) {
            return trimmed
        }

        if (!trimmed.contains(' ') &&
            (domainPattern.matches(trimmed) || ipPattern.matches(trimmed) || trimmed.startsWith("localhost", ignoreCase = true))
        ) {
            return "https://$trimmed"
        }

        val encoded = runCatching { URLEncoder.encode(trimmed, "UTF-8") }.getOrElse { trimmed }
        return "${searchEngine.queryUrlPrefix}$encoded"
    }

    fun buildTranslateToVietnameseUrl(pageUrl: String): String {
        val encoded = runCatching { URLEncoder.encode(pageUrl, "UTF-8") }.getOrElse { pageUrl }
        return "https://translate.google.com/translate?sl=auto&tl=vi&u=$encoded"
    }

    fun extractDisplayDomain(url: String): String {
        if (url.isBlank()) return ""
        if (url.startsWith("file://", ignoreCase = true)) return "Trang ngoại tuyến"
        return runCatching {
            val host = Uri.parse(url).host.orEmpty()
            host.removePrefix("www.").ifBlank { url }
        }.getOrDefault(url)
    }

    fun isHttps(url: String): Boolean = url.startsWith("https://", ignoreCase = true)

    fun upgradeToHttpsIfNeeded(url: String): String {
        if (!url.startsWith("http://", ignoreCase = true)) return url
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return url
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank() || isLocalOrPrivateHost(host)) return url
        return "https://" + url.substring(7)
    }

    private fun isLocalOrPrivateHost(host: String): Boolean {
        if (host == "localhost" || host == "127.0.0.1" || host.endsWith(".local")) return true
        if (host.startsWith("10.") || host.startsWith("192.168.")) return true
        if (host.startsWith("172.")) {
            val secondOctet = host.removePrefix("172.").substringBefore('.').toIntOrNull()
            if (secondOctet != null && secondOctet in 16..31) return true
        }
        return false
    }

    fun isLikelyQuery(input: String): Boolean {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return false
        if (trimmed.startsWith("http://", true) ||
            trimmed.startsWith("https://", true) ||
            trimmed.startsWith("file://", true)
        ) {
            return false
        }
        return trimmed.contains(' ') || (!domainPattern.matches(trimmed) && !ipPattern.matches(trimmed))
    }
}

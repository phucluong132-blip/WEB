package com.example.browser

import java.util.UUID

data class BrowserTab(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Trang chủ",
    val url: String = "",
    val isHome: Boolean = true,
    val isIncognito: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val blockedAdsCount: Int = 0,
    val renderGeneration: Int = 0
)

data class ClosedTabEntry(
    val title: String,
    val url: String,
    val closedAt: Long = System.currentTimeMillis()
)

enum class BrowserSheet {
    NONE,
    TAB_SWITCHER,
    OMNIBOX,
    MENU,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS,
    READER,
    QR_SCANNER
}

enum class TabFilter {
    NORMAL,
    INCOGNITO
}

enum class SearchEngine(val displayName: String, val queryUrlPrefix: String) {
    GOOGLE("Google", "https://www.google.com/search?q="),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q="),
    BING("Bing", "https://www.bing.com/search?q=")
}

enum class ReaderThemePreset {
    LIGHT,
    SEPIA,
    DARK
}

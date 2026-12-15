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

enum class BrowserSheet {
    NONE,
    TAB_SWITCHER,
    OMNIBOX,
    MENU,
    BOOKMARKS,
    HISTORY,
    DOWNLOADS
}

enum class TabFilter {
    NORMAL,
    INCOGNITO
}

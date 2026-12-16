package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.browser.SearchEngine
import com.example.ui.theme.ChromeOsThemeMode
import kotlinx.coroutines.flow.Flow

class BrowserPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("velo_prefs", Context.MODE_PRIVATE)

    var isAdBlockEnabled: Boolean
        get() = prefs.getBoolean(KEY_AD_BLOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_AD_BLOCK, value).apply()

    var totalAdsBlocked: Long
        get() = prefs.getLong(KEY_ADS_BLOCKED_TOTAL, 0L)
        set(value) = prefs.edit().putLong(KEY_ADS_BLOCKED_TOTAL, value).apply()

    var themeMode: ChromeOsThemeMode
        get() {
            val raw = prefs.getString(KEY_THEME_MODE, ChromeOsThemeMode.SYSTEM.name)
            return runCatching { ChromeOsThemeMode.valueOf(raw ?: ChromeOsThemeMode.SYSTEM.name) }
                .getOrDefault(ChromeOsThemeMode.SYSTEM)
        }
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.name).apply()

    var isDataSaverEnabled: Boolean
        get() = prefs.getBoolean(KEY_DATA_SAVER, false)
        set(value) = prefs.edit().putBoolean(KEY_DATA_SAVER, value).apply()

    var searchEngine: SearchEngine
        get() {
            val raw = prefs.getString(KEY_SEARCH_ENGINE, SearchEngine.GOOGLE.name)
            return runCatching { SearchEngine.valueOf(raw ?: SearchEngine.GOOGLE.name) }
                .getOrDefault(SearchEngine.GOOGLE)
        }
        set(value) = prefs.edit().putString(KEY_SEARCH_ENGINE, value.name).apply()

    var textZoomPercent: Int
        get() = prefs.getInt(KEY_TEXT_ZOOM_PERCENT, 100).coerceIn(80, 150)
        set(value) = prefs.edit().putInt(KEY_TEXT_ZOOM_PERCENT, value.coerceIn(80, 150)).apply()

    var isForceZoomEnabled: Boolean
        get() = prefs.getBoolean(KEY_FORCE_ZOOM, true)
        set(value) = prefs.edit().putBoolean(KEY_FORCE_ZOOM, value).apply()

    var isCookieBannerBlockEnabled: Boolean
        get() = prefs.getBoolean(KEY_COOKIE_BANNER_BLOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_COOKIE_BANNER_BLOCK, value).apply()

    var isIncognitoLockEnabled: Boolean
        get() = prefs.getBoolean(KEY_INCOGNITO_LOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_INCOGNITO_LOCK, value).apply()

    var autoClearOnExit: Boolean
        get() = prefs.getBoolean(KEY_AUTO_CLEAR_ON_EXIT, false)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_CLEAR_ON_EXIT, value).apply()

    var hasPendingExitCleanup: Boolean
        get() = prefs.getBoolean(KEY_PENDING_EXIT_CLEANUP, false)
        set(value) = prefs.edit().putBoolean(KEY_PENDING_EXIT_CLEANUP, value).apply()

    var isHttpsOnlyEnabled: Boolean
        get() = prefs.getBoolean(KEY_HTTPS_ONLY, true)
        set(value) = prefs.edit().putBoolean(KEY_HTTPS_ONLY, value).apply()

    var isBlockThirdPartyCookiesEnabled: Boolean
        get() = prefs.getBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, true)
        set(value) = prefs.edit().putBoolean(KEY_BLOCK_THIRD_PARTY_COOKIES, value).apply()

    private companion object {
        const val KEY_AD_BLOCK = "ad_block_enabled"
        const val KEY_ADS_BLOCKED_TOTAL = "ads_blocked_total"
        const val KEY_THEME_MODE = "chromeos_theme_mode"
        const val KEY_DATA_SAVER = "data_saver_enabled"
        const val KEY_SEARCH_ENGINE = "default_search_engine"
        const val KEY_TEXT_ZOOM_PERCENT = "text_zoom_percent"
        const val KEY_FORCE_ZOOM = "force_zoom_enabled"
        const val KEY_COOKIE_BANNER_BLOCK = "cookie_banner_block_enabled"
        const val KEY_INCOGNITO_LOCK = "incognito_lock_enabled"
        const val KEY_AUTO_CLEAR_ON_EXIT = "auto_clear_on_exit"
        const val KEY_PENDING_EXIT_CLEANUP = "pending_exit_cleanup"
        const val KEY_HTTPS_ONLY = "https_only_enabled"
        const val KEY_BLOCK_THIRD_PARTY_COOKIES = "block_third_party_cookies_enabled"
    }
}

class BrowserRepository(private val database: BrowserDatabase) {
    private val bookmarkDao = database.bookmarkDao()
    private val historyDao = database.historyDao()
    private val speedDialDao = database.speedDialDao()
    private val downloadDao = database.downloadDao()
    private val offlinePageDao = database.offlinePageDao()

    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val history: Flow<List<HistoryEntity>> = historyDao.observeRecent()
    val speedDials: Flow<List<SpeedDialEntity>> = speedDialDao.observeAll()
    val downloads: Flow<List<DownloadEntity>> = downloadDao.observeAll()
    val offlinePages: Flow<List<OfflinePageEntity>> = offlinePageDao.observeAll()

    fun observeIsBookmarked(url: String): Flow<Boolean> = bookmarkDao.observeIsBookmarked(url)

    suspend fun ensureDefaultSpeedDials() {
        if (speedDialDao.count() == 0) {
            speedDialDao.insertAll(defaultSpeedDials)
        }
    }

    suspend fun toggleBookmark(title: String, url: String, currentlyBookmarked: Boolean) {
        if (currentlyBookmarked) {
            bookmarkDao.deleteByUrl(url)
        } else {
            bookmarkDao.insert(BookmarkEntity(title = title.ifBlank { url }, url = url))
        }
    }

    suspend fun deleteBookmark(id: Long) = bookmarkDao.deleteById(id)

    suspend fun recordHistory(title: String, url: String) {
        if (url.isBlank() ||
            url.startsWith("about:") ||
            url.startsWith("data:") ||
            url.startsWith("file:")
        ) {
            return
        }
        historyDao.insert(
            HistoryEntity(
                title = title.ifBlank { url },
                url = url,
                visitedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun searchHistory(query: String): List<HistoryEntity> {
        if (query.isBlank()) return emptyList()
        return historyDao.search(query.trim())
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteById(id)

    suspend fun clearHistory() = historyDao.clearAll()

    suspend fun saveSpeedDial(title: String, url: String, accentHex: Long, existingId: Long? = null) {
        if (existingId != null) {
            speedDialDao.update(
                SpeedDialEntity(
                    id = existingId,
                    title = title,
                    url = url,
                    accentHex = accentHex,
                    sortOrder = existingId.toInt()
                )
            )
        } else {
            val nextOrder = speedDialDao.count() + 1
            speedDialDao.insert(
                SpeedDialEntity(
                    title = title,
                    url = url,
                    accentHex = accentHex,
                    sortOrder = nextOrder
                )
            )
        }
    }

    suspend fun deleteSpeedDial(id: Long) = speedDialDao.deleteById(id)

    suspend fun addDownload(
        systemDownloadId: Long,
        fileName: String,
        url: String,
        mimeType: String
    ): Long {
        return downloadDao.insert(
            DownloadEntity(
                systemDownloadId = systemDownloadId,
                fileName = fileName,
                url = url,
                mimeType = mimeType
            )
        )
    }

    suspend fun updateDownloadCompletionBySystemId(
        systemDownloadId: Long,
        status: String,
        fileSizeBytes: Long,
        localPath: String
    ) {
        downloadDao.updateCompletionBySystemId(systemDownloadId, status, fileSizeBytes, localPath)
    }

    suspend fun deleteDownload(id: Long) = downloadDao.deleteById(id)

    suspend fun clearDownloads() = downloadDao.clearAll()

    suspend fun saveOfflinePage(
        title: String,
        url: String,
        filePath: String,
        fileSizeBytes: Long
    ): Long {
        return offlinePageDao.insert(
            OfflinePageEntity(
                title = title.ifBlank { url },
                url = url,
                filePath = filePath,
                fileSizeBytes = fileSizeBytes
            )
        )
    }

    suspend fun deleteOfflinePage(id: Long) = offlinePageDao.deleteById(id)

    suspend fun clearOfflinePages() = offlinePageDao.clearAll()

    companion object {
        val defaultSpeedDials = listOf(
            SpeedDialEntity(
                title = "Google",
                url = "https://www.google.com",
                accentHex = 0xFF0EA5E9,
                sortOrder = 1
            ),
            SpeedDialEntity(
                title = "YouTube",
                url = "https://m.youtube.com",
                accentHex = 0xFFEF4444,
                sortOrder = 2
            ),
            SpeedDialEntity(
                title = "Wikipedia",
                url = "https://vi.wikipedia.org",
                accentHex = 0xFF64748B,
                sortOrder = 3
            ),
            SpeedDialEntity(
                title = "VnExpress",
                url = "https://vnexpress.net",
                accentHex = 0xFF9F1239,
                sortOrder = 4
            ),
            SpeedDialEntity(
                title = "GitHub",
                url = "https://github.com",
                accentHex = 0xFF1E293B,
                sortOrder = 5
            ),
            SpeedDialEntity(
                title = "Dịch",
                url = "https://translate.google.com",
                accentHex = 0xFF2563EB,
                sortOrder = 6
            ),
            SpeedDialEntity(
                title = "Reddit",
                url = "https://www.reddit.com",
                accentHex = 0xFFEA580C,
                sortOrder = 7
            ),
            SpeedDialEntity(
                title = "Tinhte",
                url = "https://tinhte.vn",
                accentHex = 0xFF0D9488,
                sortOrder = 8
            )
        )
    }
}

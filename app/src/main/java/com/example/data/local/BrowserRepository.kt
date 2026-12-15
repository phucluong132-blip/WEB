package com.example.data.local

import android.content.Context
import android.content.SharedPreferences
import com.example.ui.theme.ChromeOsThemeMode
import kotlinx.coroutines.flow.Flow

enum class ReaderThemePreset {
    LIGHT,
    SEPIA,
    DARK
}

class BrowserPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("velo_prefs", Context.MODE_PRIVATE)

    var isAdBlockEnabled: Boolean
        get() = prefs.getBoolean(KEY_AD_BLOCK, true)
        set(value) = prefs.edit().putBoolean(KEY_AD_BLOCK, value).apply()

    var isScrollToolbarEnabled: Boolean
        get() = prefs.getBoolean(KEY_SCROLL_TOOLBAR, true)
        set(value) = prefs.edit().putBoolean(KEY_SCROLL_TOOLBAR, value).apply()

    var totalAdsBlocked: Long
        get() = prefs.getLong(KEY_ADS_BLOCKED_TOTAL, 0L)
        set(value) = prefs.edit().putLong(KEY_ADS_BLOCKED_TOTAL, value).apply()

    var readerFontSizeSp: Int
        get() = prefs.getInt(KEY_READER_FONT_SIZE, 18)
        set(value) = prefs.edit().putInt(KEY_READER_FONT_SIZE, value.coerceIn(14, 28)).apply()

    var readerTheme: ReaderThemePreset
        get() {
            val raw = prefs.getString(KEY_READER_THEME, ReaderThemePreset.SEPIA.name)
            return runCatching { ReaderThemePreset.valueOf(raw ?: ReaderThemePreset.SEPIA.name) }
                .getOrDefault(ReaderThemePreset.SEPIA)
        }
        set(value) = prefs.edit().putString(KEY_READER_THEME, value.name).apply()

    var isDarkWebEnabled: Boolean
        get() = prefs.getBoolean(KEY_DARK_WEB, false)
        set(value) = prefs.edit().putBoolean(KEY_DARK_WEB, value).apply()

    var themeMode: ChromeOsThemeMode
        get() {
            val raw = prefs.getString(KEY_THEME_MODE, ChromeOsThemeMode.SYSTEM.name)
            return runCatching { ChromeOsThemeMode.valueOf(raw ?: ChromeOsThemeMode.SYSTEM.name) }
                .getOrDefault(ChromeOsThemeMode.SYSTEM)
        }
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value.name).apply()

    var isNightLightEnabled: Boolean
        get() = prefs.getBoolean(KEY_NIGHT_LIGHT, false)
        set(value) = prefs.edit().putBoolean(KEY_NIGHT_LIGHT, value).apply()

    var nightLightIntensity: Float
        get() = prefs.getFloat(KEY_NIGHT_LIGHT_INTENSITY, 0.35f).coerceIn(0.1f, 0.7f)
        set(value) = prefs.edit().putFloat(KEY_NIGHT_LIGHT_INTENSITY, value.coerceIn(0.1f, 0.7f)).apply()

    var pageZoomPercent: Int
        get() = prefs.getInt(KEY_PAGE_ZOOM, 100).coerceIn(75, 150)
        set(value) = prefs.edit().putInt(KEY_PAGE_ZOOM, value.coerceIn(75, 150)).apply()

    var isDataSaverEnabled: Boolean
        get() = prefs.getBoolean(KEY_DATA_SAVER, false)
        set(value) = prefs.edit().putBoolean(KEY_DATA_SAVER, value).apply()

    private companion object {
        const val KEY_AD_BLOCK = "ad_block_enabled"
        const val KEY_SCROLL_TOOLBAR = "scroll_toolbar_enabled"
        const val KEY_ADS_BLOCKED_TOTAL = "ads_blocked_total"
        const val KEY_READER_FONT_SIZE = "reader_font_size"
        const val KEY_READER_THEME = "reader_theme"
        const val KEY_DARK_WEB = "dark_web_enabled"
        const val KEY_THEME_MODE = "chromeos_theme_mode"
        const val KEY_NIGHT_LIGHT = "chromeos_night_light"
        const val KEY_NIGHT_LIGHT_INTENSITY = "chromeos_night_light_intensity"
        const val KEY_PAGE_ZOOM = "chromeos_page_zoom"
        const val KEY_DATA_SAVER = "data_saver_enabled"
    }
}

class BrowserRepository(private val database: BrowserDatabase) {
    private val bookmarkDao = database.bookmarkDao()
    private val historyDao = database.historyDao()
    private val speedDialDao = database.speedDialDao()
    private val downloadDao = database.downloadDao()

    val bookmarks: Flow<List<BookmarkEntity>> = bookmarkDao.observeAll()
    val history: Flow<List<HistoryEntity>> = historyDao.observeRecent()
    val speedDials: Flow<List<SpeedDialEntity>> = speedDialDao.observeAll()
    val downloads: Flow<List<DownloadEntity>> = downloadDao.observeAll()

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
        if (url.isBlank() || url.startsWith("about:") || url.startsWith("data:")) return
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

    suspend fun updateDownloadStatusBySystemId(systemDownloadId: Long, status: String) {
        downloadDao.updateStatusBySystemId(systemDownloadId, status)
    }

    suspend fun deleteDownload(id: Long) = downloadDao.deleteById(id)

    suspend fun clearDownloads() = downloadDao.clearAll()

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

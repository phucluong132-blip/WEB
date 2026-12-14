package com.example.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateMetadata(
    val versionCode: Int,
    val versionName: String,
    val changelog: List<String>,
    val apkUrl: String
)

sealed interface UpdateCheckResult {
    data class Available(val metadata: UpdateMetadata) : UpdateCheckResult
    data object UpToDate : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface UpdateDownloadState {
    data object Idle : UpdateDownloadState
    data class Downloading(
        val downloadId: Long,
        val progressPercent: Int?,
        val bytesDownloaded: Long,
        val totalBytes: Long
    ) : UpdateDownloadState

    data class ReadyToInstall(val apkFile: File) : UpdateDownloadState
    data class Failed(val message: String) : UpdateDownloadState
}

data class DownloadProgressSnapshot(
    val status: Int,
    val bytesDownloaded: Long,
    val totalBytes: Long
)

object AppUpdater {

    const val DEFAULT_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/phucluong132-blip/WEB/main/version.json"

    private const val MAX_REDIRECTS = 5

    suspend fun checkForUpdate(
        configUrl: String,
        currentVersionCode: Int
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val trimmedUrl = configUrl.trim()
        if (!trimmedUrl.startsWith("http://", true) && !trimmedUrl.startsWith("https://", true)) {
            return@withContext UpdateCheckResult.Error("Không thể kiểm tra cập nhật lúc này. Vui lòng thử lại sau.")
        }

        var currentUrl = trimmedUrl
        try {
            var redirects = 0
            while (redirects <= MAX_REDIRECTS) {
                var connection: HttpURLConnection? = null
                try {
                    connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        instanceFollowRedirects = false
                        connectTimeout = 8000
                        readTimeout = 8000
                        useCaches = false
                        setRequestProperty("Accept", "application/json")
                        setRequestProperty("User-Agent", "VeloBrowser-Android")
                    }

                    val code = connection.responseCode
                    if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                        code == HttpURLConnection.HTTP_MOVED_TEMP ||
                        code == HttpURLConnection.HTTP_SEE_OTHER ||
                        code == 307 ||
                        code == 308
                    ) {
                        val location = connection.getHeaderField("Location")
                        if (location.isNullOrBlank()) {
                            return@withContext UpdateCheckResult.Error("Không thể kết nối máy chủ cập nhật. Vui lòng thử lại sau.")
                        }
                        val nextUrl = URL(URL(currentUrl), location).toString()
                        if (!nextUrl.startsWith("http://", true) && !nextUrl.startsWith("https://", true)) {
                            return@withContext UpdateCheckResult.Error("Không thể kết nối máy chủ cập nhật. Vui lòng thử lại sau.")
                        }
                        currentUrl = nextUrl
                        redirects++
                        continue
                    }

                    if (code !in 200..299) {
                        return@withContext UpdateCheckResult.Error("Không thể kết nối máy chủ cập nhật. Vui lòng thử lại sau.")
                    }

                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val metadata = parseVersionJson(body)
                        ?: return@withContext UpdateCheckResult.Error("Dữ liệu phiên bản không hợp lệ")

                    return@withContext if (metadata.versionCode > currentVersionCode) {
                        UpdateCheckResult.Available(metadata)
                    } else {
                        UpdateCheckResult.UpToDate
                    }
                } finally {
                    connection?.disconnect()
                }
            }
            UpdateCheckResult.Error("Quá nhiều lần chuyển hướng khi kiểm tra cập nhật")
        } catch (_: Exception) {
            UpdateCheckResult.Error("Không thể kiểm tra cập nhật. Vui lòng thử lại sau.")
        }
    }

    fun parseVersionJson(rawJson: String): UpdateMetadata? {
        if (rawJson.isBlank()) return null
        return runCatching {
            val json = JSONObject(rawJson)
            val versionCode = json.optInt("versionCode", -1)
            val versionName = json.optString("versionName").trim()
            val apkUrl = json.optString("apkUrl").trim()

            if (versionCode <= 0 || versionName.isBlank()) return null
            if (!apkUrl.startsWith("http://", true) && !apkUrl.startsWith("https://", true)) {
                return null
            }

            val changelogItems = mutableListOf<String>()
            val rawChangelog = json.opt("changelog")
            when (rawChangelog) {
                is JSONArray -> {
                    for (i in 0 until rawChangelog.length()) {
                        val line = rawChangelog.optString(i).trim()
                        if (line.isNotEmpty()) changelogItems.add(line)
                    }
                }
                is String -> {
                    rawChangelog.lines()
                        .map { it.trim().removePrefix("-").removePrefix("•").trim() }
                        .filter { it.isNotEmpty() }
                        .forEach { changelogItems.add(it) }
                }
            }

            UpdateMetadata(
                versionCode = versionCode,
                versionName = versionName,
                changelog = changelogItems,
                apkUrl = apkUrl
            )
        }.getOrNull()
    }

    fun startApkDownload(
        context: Context,
        metadata: UpdateMetadata
    ): Pair<Long, File>? {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return null

        // Use app-scoped external cache directory so DownloadManager system service can write directly
        // without requiring broad storage permissions on Android 10+, and FileProvider can share it cleanly.
        val cacheBase = context.externalCacheDir
            ?: context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: return null

        val updatesDir = File(cacheBase, "updates").apply { if (!exists()) mkdirs() }
        val apkFile = File(updatesDir, "velo_update_v${metadata.versionCode}.apk")
        if (apkFile.exists()) {
            apkFile.delete()
        }

        return runCatching {
            val request = DownloadManager.Request(Uri.parse(metadata.apkUrl)).apply {
                setTitle("Velo ${metadata.versionName}")
                setDescription("Đang tải gói cài đặt bản cập nhật")
                addRequestHeader("User-Agent", "VeloBrowser-Android")
                setMimeType("application/vnd.android.package-archive")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationUri(Uri.fromFile(apkFile))
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
            }

            val downloadId = dm.enqueue(request)
            downloadId to apkFile
        }.getOrNull()
    }

    fun queryDownloadProgress(context: Context, downloadId: Long): DownloadProgressSnapshot? {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            ?: return null
        val query = DownloadManager.Query().setFilterById(downloadId)
        dm.query(query)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val downloadedIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else DownloadManager.STATUS_PENDING
                val downloaded = if (downloadedIdx >= 0) cursor.getLong(downloadedIdx) else 0L
                val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else -1L
                return DownloadProgressSnapshot(
                    status = status,
                    bytesDownloaded = downloaded,
                    totalBytes = total
                )
            }
        }
        return null
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createUnknownSourcesIntent(context: Context): Intent? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            null
        }
    }

    fun createInstallApkIntent(context: Context, apkFile: File): Intent {
        val contentUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}

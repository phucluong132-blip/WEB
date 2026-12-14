package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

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

object AppUpdater {

    const val DEFAULT_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/phucluong132-blip/WEB/main/version.json"

    private const val RELEASES_LATEST_VERSION_JSON_URL =
        "https://github.com/phucluong132-blip/WEB/releases/latest/download/version.json"

    private const val MAX_REDIRECTS = 8
    private const val MIN_VALID_APK_BYTES = 100L * 1024L

    private val VERSION_CANDIDATE_URLS = listOf(
        RELEASES_LATEST_VERSION_JSON_URL,
        DEFAULT_VERSION_JSON_URL,
        "https://cdn.jsdelivr.net/gh/phucluong132-blip/WEB@main/version.json",
        "https://raw.githubusercontent.com/phucluong132-blip/WEB/master/version.json"
    )

    suspend fun checkForUpdate(
        configUrl: String,
        currentVersionCode: Int
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val trimmedUrl = configUrl.trim()
        val candidates = if (trimmedUrl == DEFAULT_VERSION_JSON_URL) {
            VERSION_CANDIDATE_URLS
        } else {
            listOf(trimmedUrl)
        }

        var bestMetadata: UpdateMetadata? = null
        var hadNotFound = false
        var hadNetworkFailure = false

        for (candidate in candidates) {
            when (val outcome = fetchMetadataFromUrl(candidate)) {
                is FetchOutcome.Success -> {
                    val currentBest = bestMetadata
                    if (currentBest == null || outcome.metadata.versionCode > currentBest.versionCode) {
                        bestMetadata = outcome.metadata
                    }
                    // releases/latest/download/version.json is already authoritative if newer than installed
                    if (candidate == RELEASES_LATEST_VERSION_JSON_URL &&
                        outcome.metadata.versionCode > currentVersionCode
                    ) {
                        break
                    }
                }
                is FetchOutcome.NotFound -> hadNotFound = true
                is FetchOutcome.NetworkError -> hadNetworkFailure = true
            }
        }

        val resolved = bestMetadata
        if (resolved != null) {
            return@withContext if (resolved.versionCode > currentVersionCode) {
                UpdateCheckResult.Available(resolved)
            } else {
                UpdateCheckResult.UpToDate
            }
        }

        if (hadNetworkFailure && !hadNotFound) {
            UpdateCheckResult.Error("Không có kết nối mạng. Vui lòng kiểm tra Wi-Fi hoặc dữ liệu di động.")
        } else if (hadNotFound) {
            UpdateCheckResult.Error("Chưa tìm thấy thông tin phiên bản trên máy chủ cập nhật.")
        } else {
            UpdateCheckResult.Error("Không thể kiểm tra cập nhật. Vui lòng thử lại sau.")
        }
    }

    private sealed interface FetchOutcome {
        data class Success(val metadata: UpdateMetadata) : FetchOutcome
        data object NotFound : FetchOutcome
        data object NetworkError : FetchOutcome
    }

    private fun fetchMetadataFromUrl(startUrl: String): FetchOutcome {
        if (!startUrl.startsWith("http://", true) && !startUrl.startsWith("https://", true)) {
            return FetchOutcome.NetworkError
        }

        var currentUrl = if ((startUrl.contains("raw.githubusercontent.com") || startUrl.contains("cdn.jsdelivr.net")) &&
            !startUrl.contains('?')
        ) {
            "$startUrl?t=${System.currentTimeMillis() / 15000L}"
        } else {
            startUrl
        }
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
                        setRequestProperty("Accept", "application/json, text/plain, */*")
                        setRequestProperty("Cache-Control", "no-cache, no-store")
                        setRequestProperty("Pragma", "no-cache")
                        setRequestProperty("User-Agent", "VeloBrowser-Android")
                    }

                    val code = connection.responseCode
                    if (isRedirectCode(code)) {
                        val location = connection.getHeaderField("Location")
                        if (location.isNullOrBlank()) return FetchOutcome.NetworkError
                        val nextUrl = URL(URL(currentUrl), location).toString()
                        if (!nextUrl.startsWith("http://", true) && !nextUrl.startsWith("https://", true)) {
                            return FetchOutcome.NetworkError
                        }
                        currentUrl = nextUrl
                        redirects++
                        continue
                    }

                    if (code == HttpURLConnection.HTTP_NOT_FOUND || code == HttpURLConnection.HTTP_FORBIDDEN) {
                        return FetchOutcome.NotFound
                    }
                    if (code !in 200..299) {
                        return FetchOutcome.NetworkError
                    }

                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    val metadata = parseVersionJson(body) ?: return FetchOutcome.NetworkError
                    return FetchOutcome.Success(metadata)
                } finally {
                    connection?.disconnect()
                }
            }
            return FetchOutcome.NetworkError
        } catch (_: Exception) {
            return FetchOutcome.NetworkError
        }
    }

    fun parseVersionJson(rawJson: String): UpdateMetadata? {
        val cleaned = rawJson.trim().removePrefix("\uFEFF")
        if (cleaned.isBlank()) return null
        return runCatching {
            val json = JSONObject(cleaned)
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

    /**
     * Streams the APK directly via HTTPS into internal `cacheDir/updates/` (declared in file_paths.xml),
     * avoiding Android DownloadManager OEM quirks on external storage and validating ZIP/APK magic bytes.
     */
    suspend fun downloadApkDirectly(
        context: Context,
        metadata: UpdateMetadata,
        onProgress: (bytesDownloaded: Long, totalBytes: Long) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { if (!exists()) mkdirs() }
        // Clean stale update installers so internal cache stays lightweight
        updatesDir.listFiles()?.forEach { oldFile ->
            if (oldFile.isFile) oldFile.delete()
        }

        val finalApkFile = File(updatesDir, "velo_update_v${metadata.versionCode}.apk")
        val partFile = File(updatesDir, "velo_update_v${metadata.versionCode}.apk.part")

        var currentUrl = metadata.apkUrl.trim()
        var connection: HttpURLConnection? = null

        try {
            var redirects = 0
            while (redirects <= MAX_REDIRECTS) {
                coroutineContext.ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = false
                    connectTimeout = 15000
                    readTimeout = 30000
                    useCaches = false
                    setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                    setRequestProperty("User-Agent", "VeloBrowser-Android")
                }
                val code = conn.responseCode
                if (isRedirectCode(code)) {
                    val location = conn.getHeaderField("Location")
                    conn.disconnect()
                    if (location.isNullOrBlank()) {
                        return@withContext Result.failure(IllegalStateException("Liên kết tải xuống chuyển hướng không hợp lệ."))
                    }
                    val nextUrl = URL(URL(currentUrl), location).toString()
                    if (!nextUrl.startsWith("http://", true) && !nextUrl.startsWith("https://", true)) {
                        return@withContext Result.failure(IllegalStateException("Giao thức tải xuống không được hỗ trợ."))
                    }
                    currentUrl = nextUrl
                    redirects++
                    continue
                }
                connection = conn
                break
            }

            val activeConn = connection
                ?: return@withContext Result.failure(IllegalStateException("Quá nhiều chuyển hướng khi tải bản cập nhật."))

            val status = activeConn.responseCode
            if (status !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Máy chủ trả về lỗi ($status) khi tải APK."))
            }

            val totalBytes = activeConn.contentLengthLong.takeIf { it > 0L } ?: -1L
            onProgress(0L, totalBytes)

            val buffer = ByteArray(16 * 1024)
            var downloaded = 0L
            var lastEmitMs = 0L

            activeConn.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 100L) {
                            lastEmitMs = now
                            onProgress(downloaded, totalBytes)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(downloaded, totalBytes)

            if (!isValidApkFile(partFile)) {
                partFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Tệp tải về không phải gói cài đặt APK hợp lệ. Vui lòng thử lại.")
                )
            }

            if (finalApkFile.exists()) finalApkFile.delete()
            if (!partFile.renameTo(finalApkFile)) {
                partFile.copyTo(finalApkFile, overwrite = true)
                partFile.delete()
            }
            Result.success(finalApkFile)
        } catch (e: Exception) {
            partFile.delete()
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(
                IllegalStateException("Không thể tải bản cập nhật. Kiểm tra kết nối mạng và thử lại.")
            )
        } finally {
            connection?.disconnect()
        }
    }

    fun hasApkZipMagicBytes(header: ByteArray): Boolean {
        return header.size >= 2 && header[0] == 0x50.toByte() && header[1] == 0x4B.toByte()
    }

    fun isValidApkFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < MIN_VALID_APK_BYTES) {
            return false
        }
        return runCatching {
            val header = ByteArray(2)
            file.inputStream().use { input ->
                val count = input.read(header)
                count == 2 && hasApkZipMagicBytes(header)
            }
        }.getOrDefault(false)
    }

    private fun isRedirectCode(code: Int): Boolean {
        return code == HttpURLConnection.HTTP_MOVED_PERM ||
            code == HttpURLConnection.HTTP_MOVED_TEMP ||
            code == HttpURLConnection.HTTP_SEE_OTHER ||
            code == 307 ||
            code == 308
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

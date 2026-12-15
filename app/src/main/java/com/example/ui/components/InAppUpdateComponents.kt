package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.update.UpdateDownloadState
import com.example.update.UpdateMetadata
import java.io.File
import java.util.Locale

@Composable
fun UpdateAvailableDialog(
    metadata: UpdateMetadata,
    downloadState: UpdateDownloadState,
    canInstallPackages: Boolean,
    onDismiss: () -> Unit,
    onStartDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
    onRequestInstallPermission: () -> Unit
) {
    AlertDialog(
        onDismissRequest = {
            if (downloadState !is UpdateDownloadState.Downloading) {
                onDismiss()
            }
        },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.SystemUpdate,
                    contentDescription = stringResource(R.string.update_available_title),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
            }
        },
        title = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.update_available_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "v${metadata.versionName} • Mã ${metadata.versionCode} (Hiện tại: v${BuildConfig.VERSION_NAME})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 260.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UpdateChangelogList(changelog = metadata.changelog)
                UpdateDownloadStatusContent(
                    downloadState = downloadState,
                    canInstallPackages = canInstallPackages
                )
            }
        },
        confirmButton = {
            UpdateActionButton(
                downloadState = downloadState,
                canInstallPackages = canInstallPackages,
                onStartDownload = onStartDownload,
                onInstallApk = onInstallApk,
                onRequestInstallPermission = onRequestInstallPermission
            )
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("update_later_button")
            ) {
                Text(stringResource(R.string.update_later))
            }
        }
    )
}

@Composable
private fun UpdateChangelogList(changelog: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (changelog.isNotEmpty()) {
            Text(
                text = "Có gì mới:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            changelog.forEach { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            Text(
                text = "Cải thiện hiệu năng, tối ưu bộ nhớ và vá lỗi bảo mật cho trình duyệt Velo.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UpdateDownloadStatusContent(
    downloadState: UpdateDownloadState,
    canInstallPackages: Boolean
) {
    when (downloadState) {
        is UpdateDownloadState.Downloading -> {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val progressFraction = downloadState.progressPercent?.div(100f)
                if (progressFraction != null) {
                    LinearProgressIndicator(
                        progress = { progressFraction.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }
                val statusText = buildString {
                    append("Đang tải bản cập nhật")
                    if (downloadState.progressPercent != null) {
                        append(" ${downloadState.progressPercent}%")
                    }
                    if (downloadState.totalBytes > 0) {
                        append(" (${formatBytes(downloadState.bytesDownloaded)} / ${formatBytes(downloadState.totalBytes)})")
                    }
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        is UpdateDownloadState.ReadyToInstall -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (canInstallPackages) {
                            "Đã tải xong! Sẵn sàng cài đặt."
                        } else {
                            "Đã tải xong! Cần cấp quyền cài đặt ứng dụng từ nguồn này."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        is UpdateDownloadState.Failed -> {
            Text(
                text = downloadState.message,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        UpdateDownloadState.Idle -> Unit
    }
}

@Composable
private fun UpdateActionButton(
    downloadState: UpdateDownloadState,
    canInstallPackages: Boolean,
    onStartDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
    onRequestInstallPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (downloadState) {
        is UpdateDownloadState.Idle -> {
            Button(
                onClick = onStartDownload,
                modifier = modifier
                    .minimumInteractiveComponentSize()
                    .testTag("update_now_button")
            ) {
                Text(stringResource(R.string.update_now))
            }
        }
        is UpdateDownloadState.Downloading -> {
            Button(
                onClick = {},
                enabled = false,
                modifier = modifier.minimumInteractiveComponentSize()
            ) {
                Text("Đang tải...")
            }
        }
        is UpdateDownloadState.ReadyToInstall -> {
            Button(
                onClick = {
                    if (canInstallPackages) {
                        onInstallApk(downloadState.apkFile)
                    } else {
                        onRequestInstallPermission()
                    }
                },
                modifier = modifier
                    .minimumInteractiveComponentSize()
                    .testTag("install_apk_button")
            ) {
                Text(
                    stringResource(
                        if (canInstallPackages) R.string.install_apk else R.string.grant_install_permission
                    )
                )
            }
        }
        is UpdateDownloadState.Failed -> {
            Button(
                onClick = onStartDownload,
                modifier = modifier.minimumInteractiveComponentSize()
            ) {
                Text("Thử lại")
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.getDefault(), "%.1f MB", mb)
}

package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.ui.theme.ChromeOsThemeMode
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
                onRequestInstallPermission = onRequestInstallPermission,
                modifier = Modifier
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
fun AboutSettingsScreen(
    themeMode: ChromeOsThemeMode,
    isNightLightEnabled: Boolean,
    isDarkWebEnabled: Boolean,
    isAdBlockEnabled: Boolean,
    isDataSaverEnabled: Boolean = false,
    isScrollToolbarEnabled: Boolean,
    onSelectThemeMode: (ChromeOsThemeMode) -> Unit,
    onToggleNightLight: () -> Unit,
    onToggleDarkWeb: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleDataSaver: () -> Unit = {},
    onToggleScrollToolbar: () -> Unit,
    isCheckingUpdate: Boolean,
    updateStatusMessage: String?,
    availableUpdate: UpdateMetadata?,
    downloadState: UpdateDownloadState,
    canInstallPackages: Boolean,
    onCheckUpdates: () -> Unit,
    onStartDownload: () -> Unit,
    onInstallApk: (File) -> Unit,
    onRequestInstallPermission: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("about_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
                Text(
                    text = stringResource(R.string.settings_about_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ChromeOS Display & Privacy Preferences Card
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Brightness4,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Hiển thị & Quyền riêng tư Velo OS",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = themeMode == ChromeOsThemeMode.SYSTEM,
                                onClick = { onSelectThemeMode(ChromeOsThemeMode.SYSTEM) },
                                label = { Text("Hệ thống") }
                            )
                            FilterChip(
                                selected = themeMode == ChromeOsThemeMode.LIGHT,
                                onClick = { onSelectThemeMode(ChromeOsThemeMode.LIGHT) },
                                label = { Text("Nền sáng") }
                            )
                            FilterChip(
                                selected = themeMode == ChromeOsThemeMode.DARK,
                                onClick = { onSelectThemeMode(ChromeOsThemeMode.DARK) },
                                label = { Text("Nền tối") }
                            )
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                        SettingsToggleRow(
                            icon = Icons.Rounded.Nightlight,
                            title = "Ánh sáng ban đêm (Night Light)",
                            subtitle = "Làm ấm màn hình giúp dịu mắt vào ban đêm",
                            checked = isNightLightEnabled,
                            onCheckedChange = { onToggleNightLight() }
                        )
                        SettingsToggleRow(
                            icon = Icons.Rounded.DarkMode,
                            title = "Chế độ nền tối cho trang web",
                            subtitle = "Tự động chuyển nền tối cho các trang web nền sáng",
                            checked = isDarkWebEnabled,
                            onCheckedChange = { onToggleDarkWeb() }
                        )
                        SettingsToggleRow(
                            icon = Icons.Rounded.Shield,
                            title = "Chặn quảng cáo & pop-up",
                            subtitle = "Giảm tải trang, chặn chuyển hướng và theo dõi",
                            checked = isAdBlockEnabled,
                            onCheckedChange = { onToggleAdBlock() }
                        )
                        SettingsToggleRow(
                            icon = Icons.Rounded.DataSaverOn,
                            title = "Tiết kiệm dữ liệu (Chặn tải ảnh)",
                            subtitle = "Chặn tải ảnh tự động khi dùng mạng 4G yếu",
                            checked = isDataSaverEnabled,
                            onCheckedChange = { onToggleDataSaver() }
                        )
                        SettingsToggleRow(
                            icon = Icons.Rounded.SwapVert,
                            title = "Tự ẩn thanh điều hướng khi cuộn",
                            subtitle = "Mở rộng không gian đọc toàn màn hình",
                            checked = isScrollToolbarEnabled,
                            onCheckedChange = { onToggleScrollToolbar() }
                        )
                    }
                }

                // Version & Identity Card (GitHub update URL stays strictly hidden)
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Text(
                                    text = "Phiên bản ${BuildConfig.VERSION_NAME} (Mã ${BuildConfig.VERSION_CODE})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Text(
                            text = "Trình duyệt web phong cách ChromeOS tối giản trên nền Android System WebView, tối ưu RAM và bảo vệ quyền riêng tư.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = onCheckUpdates,
                            enabled = !isCheckingUpdate,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("manual_check_update_button")
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Đang kiểm tra...")
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.check_for_updates))
                            }
                        }

                        if (!updateStatusMessage.isNullOrBlank() && availableUpdate == null) {
                            val isUpToDate = updateStatusMessage.contains("mới nhất", ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isUpToDate) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (isUpToDate) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = updateStatusMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }

                // Inline Update Card shown automatically when a newer version is available
                AnimatedVisibility(visible = availableUpdate != null) {
                    if (availableUpdate != null) {
                        Card(
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("available_update_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SystemUpdate,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = stringResource(R.string.update_available_title),
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = "v${availableUpdate.versionName} • Mã ${availableUpdate.versionCode}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                }

                                UpdateChangelogList(changelog = availableUpdate.changelog)

                                UpdateDownloadStatusContent(
                                    downloadState = downloadState,
                                    canInstallPackages = canInstallPackages
                                )

                                UpdateActionButton(
                                    downloadState = downloadState,
                                    canInstallPackages = canInstallPackages,
                                    onStartDownload = onStartDownload,
                                    onInstallApk = onInstallApk,
                                    onRequestInstallPermission = onRequestInstallPermission,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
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

package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brightness4
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Nightlight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.BrowserTab
import com.example.browser.NetworkKind
import com.example.browser.SystemStatusSnapshot
import com.example.ui.theme.ChromeOsThemeMode
import com.example.ui.theme.IncognitoAlertAccent
import com.example.ui.theme.LocalVeloResponsive
import com.example.ui.theme.VeloWidthTier

private data class QuickSettingTileModel(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val isActive: Boolean,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun BrowserMenuSheet(
    activeTab: BrowserTab,
    themeMode: ChromeOsThemeMode,
    isNightLightEnabled: Boolean,
    nightLightIntensity: Float,
    pageZoomPercent: Int,
    systemStatus: SystemStatusSnapshot,
    isBookmarked: Boolean,
    isAdBlockEnabled: Boolean,
    isDataSaverEnabled: Boolean = false,
    isDarkWebEnabled: Boolean,
    isScrollToolbarEnabled: Boolean,
    totalAdsBlocked: Long,
    onDismiss: () -> Unit,
    onCycleThemeMode: () -> Unit,
    onToggleNightLight: () -> Unit,
    onNightLightIntensityChange: (Float) -> Unit,
    onAdjustPageZoom: (Int) -> Unit,
    onResetPageZoom: () -> Unit,
    onToggleBookmark: () -> Unit,
    onReload: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onOpenReaderMode: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onToggleDarkWeb: () -> Unit,
    onToggleIncognito: () -> Unit,
    onWipeAllIncognito: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleDataSaver: () -> Unit = {},
    onClearCache: () -> Unit = {},
    onToggleScrollToolbar: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAboutSettings: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val responsive = LocalVeloResponsive.current
    val isWide = responsive.widthTier == VeloWidthTier.MEDIUM || responsive.widthTier == VeloWidthTier.EXPANDED

    val themeLabel = when (themeMode) {
        ChromeOsThemeMode.SYSTEM -> "Hệ thống"
        ChromeOsThemeMode.LIGHT -> "Nền sáng"
        ChromeOsThemeMode.DARK -> "Nền tối"
    }

    val quickTiles = listOf(
        QuickSettingTileModel(
            icon = Icons.Rounded.Brightness4,
            title = "Giao diện",
            subtitle = themeLabel,
            isActive = themeMode != ChromeOsThemeMode.SYSTEM,
            testTag = "menu_theme_toggle",
            onClick = onCycleThemeMode
        ),
        QuickSettingTileModel(
            icon = Icons.Rounded.Nightlight,
            title = stringResource(R.string.chromeos_night_light),
            subtitle = if (isNightLightEnabled) "Đang bật" else "Đã tắt",
            isActive = isNightLightEnabled,
            testTag = "menu_night_light_toggle",
            onClick = onToggleNightLight
        ),
        QuickSettingTileModel(
            icon = Icons.Rounded.DarkMode,
            title = "Nền tối web",
            subtitle = if (isDarkWebEnabled) "Đang bật" else "Đã tắt",
            isActive = isDarkWebEnabled,
            testTag = "menu_dark_web_toggle",
            onClick = onToggleDarkWeb
        ),
        QuickSettingTileModel(
            icon = Icons.Rounded.Shield,
            title = "Chặn QC",
            subtitle = if (isAdBlockEnabled) "Chặn $totalAdsBlocked" else "Đã tắt",
            isActive = isAdBlockEnabled,
            testTag = "menu_adblock_toggle",
            onClick = onToggleAdBlock
        ),
        QuickSettingTileModel(
            icon = Icons.Rounded.DesktopWindows,
            title = "Máy tính",
            subtitle = if (activeTab.isDesktopMode) "Bản PC" else "Di động",
            isActive = activeTab.isDesktopMode,
            testTag = "menu_desktop_toggle",
            onClick = onToggleDesktopMode
        ),
        QuickSettingTileModel(
            icon = Icons.Rounded.VisibilityOff,
            title = "Ẩn danh",
            subtitle = if (activeTab.isIncognito) "Đang bật" else "Chế độ thường",
            isActive = activeTab.isIncognito,
            testTag = "menu_incognito_toggle",
            onClick = {
                onDismiss()
                onToggleIncognito()
            }
        ),
        QuickSettingTileModel(
            icon = Icons.Rounded.DataSaverOn,
            title = "Tiết kiệm 4G",
            subtitle = if (isDataSaverEnabled) "Chặn tải ảnh" else "Ảnh đầy đủ",
            isActive = isDataSaverEnabled,
            testTag = "menu_data_saver_toggle",
            onClick = onToggleDataSaver
        ),
        QuickSettingTileModel(
            icon = Icons.Rounded.CleaningServices,
            title = "Dọn đệm",
            subtitle = "Giới hạn 50MB",
            isActive = false,
            testTag = "menu_clear_cache_action",
            onClick = {
                onClearCache()
                onDismiss()
            }
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = if (isWide) Alignment.BottomEnd else Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 4.dp,
            border = BorderStroke(
                width = 0.75.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
            ),
            modifier = Modifier
                .navigationBarsPadding()
                .padding(
                    horizontal = responsive.bottomDockHorizontalPadding,
                    vertical = responsive.bottomDockVerticalPadding + 4.dp
                )
                .fillMaxWidth()
                .widthIn(max = 440.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // ChromeOS Quick Settings Header: Profile / Session + Settings Gear + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (activeTab.isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (activeTab.isIncognito) "Phiên ẩn danh Velo" else "Velo OS",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (systemStatus.dateLabel.isNotBlank()) {
                                Text(
                                    text = "${systemStatus.clockTime} • ${systemStatus.dateLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (activeTab.isIncognito) {
                            IconButton(
                                onClick = {
                                    onDismiss()
                                    onWipeAllIncognito()
                                },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("menu_wipe_incognito")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = stringResource(R.string.incognito_wipe_all_button),
                                    tint = IncognitoAlertAccent
                                )
                            }
                        }
                        IconButton(
                            onClick = onOpenAboutSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("menu_about_settings_nav")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.settings_about_title),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.close),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // 2x3 ChromeOS Quick Settings Pill Tiles
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    quickTiles.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            pair.forEach { tile ->
                                ChromeOsQuickTile(
                                    tile = tile,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Page Controls Strip when browsing a web page
                if (!activeTab.isHome) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MenuQuickPill(
                                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                label = if (isBookmarked) "Đã lưu" else "Lưu",
                                highlighted = isBookmarked,
                                onClick = {
                                    onToggleBookmark()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_bookmark_action")
                            )
                            MenuQuickPill(
                                icon = Icons.Rounded.FindInPage,
                                label = "Tìm chữ",
                                highlighted = false,
                                onClick = onOpenFindInPage,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_find_in_page")
                            )
                            MenuQuickPill(
                                icon = Icons.AutoMirrored.Rounded.ChromeReaderMode,
                                label = "Đọc sách",
                                highlighted = false,
                                onClick = onOpenReaderMode,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_reader_mode")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            MenuQuickPill(
                                icon = Icons.Rounded.Refresh,
                                label = stringResource(R.string.reload_page),
                                highlighted = false,
                                onClick = {
                                    onReload()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_reload_action")
                            )
                            MenuQuickPill(
                                icon = Icons.Rounded.ContentCopy,
                                label = "Sao chép",
                                highlighted = false,
                                onClick = onCopyUrl,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_copy_action")
                            )
                            MenuQuickPill(
                                icon = Icons.Rounded.Share,
                                label = stringResource(R.string.share_page),
                                highlighted = false,
                                onClick = {
                                    onShare()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_share_action")
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Page Zoom Control Row + Scroll Auto-Hide Toggle
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.chromeos_page_zoom),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                IconButton(
                                    onClick = { onAdjustPageZoom(-10) },
                                    enabled = pageZoomPercent > 75,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("zoom_out_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Remove,
                                        contentDescription = "Thu nhỏ",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable(onClick = onResetPageZoom)
                                ) {
                                    Text(
                                        text = "${pageZoomPercent}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onAdjustPageZoom(10) },
                                    enabled = pageZoomPercent < 150,
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("zoom_in_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Phóng to",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (isNightLightEnabled) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Nightlight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Slider(
                                    value = nightLightIntensity,
                                    onValueChange = onNightLightIntensityChange,
                                    valueRange = 0.1f..0.7f,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // OS Library & Scroll Toolbar Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MenuQuickPill(
                        icon = Icons.Rounded.Bookmarks,
                        label = "Dấu trang",
                        highlighted = false,
                        onClick = onOpenBookmarks,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_bookmarks_nav")
                    )
                    MenuQuickPill(
                        icon = Icons.Rounded.History,
                        label = "Lịch sử",
                        highlighted = false,
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_history_nav")
                    )
                    MenuQuickPill(
                        icon = Icons.Rounded.FolderOpen,
                        label = "Tải xuống",
                        highlighted = false,
                        onClick = onOpenDownloads,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_downloads_nav")
                    )
                    MenuQuickPill(
                        icon = Icons.Rounded.SwapVert,
                        label = "Ẩn thanh",
                        highlighted = isScrollToolbarEnabled,
                        onClick = onToggleScrollToolbar,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_scroll_toolbar_toggle")
                    )
                }

                // Live Android Hardware Status Footer (Battery & Network)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = when (systemStatus.networkKind) {
                                    NetworkKind.WIFI -> Icons.Rounded.Wifi
                                    NetworkKind.CELLULAR -> Icons.Rounded.SignalCellularAlt
                                    NetworkKind.OTHER -> Icons.Rounded.Wifi
                                    NetworkKind.OFFLINE -> Icons.Rounded.WifiOff
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = systemStatus.networkLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (systemStatus.isCharging) {
                                    Icons.Rounded.BatteryChargingFull
                                } else {
                                    Icons.Rounded.BatteryStd
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (systemStatus.isCharging) {
                                    "Pin ${systemStatus.batteryPercent}% • Đang sạc"
                                } else {
                                    "Pin ${systemStatus.batteryPercent}%"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChromeOsQuickTile(
    tile: QuickSettingTileModel,
    modifier: Modifier = Modifier
) {
    val bg = if (tile.isActive) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }
    val fg = if (tile.isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = if (tile.isActive) {
            BorderStroke(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        } else {
            null
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = tile.onClick)
            .testTag(tile.testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(
                        if (tile.isActive) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.title,
                    tint = if (tile.isActive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(17.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tile.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (tile.isActive) FontWeight.SemiBold else FontWeight.Medium,
                    color = fg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tile.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = fg.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MenuQuickPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

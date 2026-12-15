package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Cookie
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DataSaverOn
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import com.example.BuildConfig
import com.example.R
import com.example.browser.BrowserTab
import com.example.browser.SearchEngine
import com.example.ui.theme.ChromeOsThemeMode
import com.example.ui.theme.IncognitoAlertAccent
import com.example.ui.theme.LocalVeloResponsive
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrowserMenuSheet(
    activeTab: BrowserTab,
    themeMode: ChromeOsThemeMode,
    searchEngine: SearchEngine,
    textZoomPercent: Int,
    isBookmarked: Boolean,
    isAdBlockEnabled: Boolean,
    isDataSaverEnabled: Boolean,
    isCookieBannerBlockEnabled: Boolean,
    isForceZoomEnabled: Boolean,
    isIncognitoLockEnabled: Boolean,
    autoClearOnExit: Boolean,
    totalAdsBlocked: Long,
    isCheckingUpdate: Boolean,
    onDismiss: () -> Unit,
    onNewTab: (Boolean) -> Unit,
    onSelectThemeMode: (ChromeOsThemeMode) -> Unit,
    onSelectSearchEngine: (SearchEngine) -> Unit,
    onChangeTextZoom: (Int) -> Unit,
    onToggleBookmark: () -> Unit,
    onReload: () -> Unit,
    onClearCacheAndReload: () -> Unit,
    onOpenReaderMode: () -> Unit,
    onSaveOffline: () -> Unit,
    onTranslatePage: () -> Unit,
    onShareLink: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onWipeAllIncognito: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleDataSaver: () -> Unit,
    onToggleCookieBannerBlock: () -> Unit,
    onToggleForceZoom: () -> Unit,
    onToggleIncognitoLock: () -> Unit,
    onToggleAutoClearOnExit: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onCheckUpdates: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val responsive = LocalVeloResponsive.current
    val isWebPage = !activeTab.isHome && activeTab.url.isNotBlank()
    val isHttpWebPage = isWebPage && !activeTab.url.startsWith("file://", ignoreCase = true)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.36f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = responsive.maxSheetWidth)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                )

                // Quick Actions: New Tab / Incognito / Bookmark / Reload
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactActionTile(
                        icon = Icons.Rounded.Add,
                        label = stringResource(R.string.new_tab),
                        highlighted = false,
                        onClick = { onNewTab(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_new_tab")
                    )
                    CompactActionTile(
                        icon = Icons.Rounded.VisibilityOff,
                        label = stringResource(R.string.new_incognito_tab),
                        highlighted = activeTab.isIncognito,
                        onClick = { onNewTab(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_incognito_toggle")
                    )
                    if (isWebPage) {
                        if (isHttpWebPage) {
                            CompactActionTile(
                                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                label = if (isBookmarked) "Đã lưu" else "Dấu trang",
                                highlighted = isBookmarked,
                                onClick = {
                                    onToggleBookmark()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_bookmark_action")
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .combinedClickable(
                                    onClick = {
                                        onReload()
                                        onDismiss()
                                    },
                                    onLongClick = {
                                        onClearCacheAndReload()
                                        onDismiss()
                                    }
                                )
                                .testTag("menu_reload_action")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = stringResource(R.string.reload_page),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.reload_page),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }

                // Library Row: Dấu trang, Lịch sử, Tệp đã tải xuống
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactActionTile(
                        icon = Icons.Rounded.Bookmarks,
                        label = stringResource(R.string.bookmarks_title),
                        highlighted = false,
                        onClick = onOpenBookmarks,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_bookmarks_nav")
                    )
                    CompactActionTile(
                        icon = Icons.Rounded.History,
                        label = "Lịch sử",
                        highlighted = false,
                        onClick = onOpenHistory,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_history_nav")
                    )
                    CompactActionTile(
                        icon = Icons.Rounded.FolderOpen,
                        label = "Tệp đã tải xuống",
                        highlighted = false,
                        onClick = onOpenDownloads,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_downloads_nav")
                    )
                }

                if (activeTab.isIncognito) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = IncognitoAlertAccent.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onDismiss()
                                onWipeAllIncognito()
                            }
                            .testTag("menu_wipe_incognito")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = IncognitoAlertAccent,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.incognito_wipe_all_button),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = IncognitoAlertAccent
                            )
                        }
                    }
                }

                if (isWebPage) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))

                    // Page utility grid row: Reader / Share / Save Offline / Translate
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactActionTile(
                            icon = Icons.AutoMirrored.Rounded.ChromeReaderMode,
                            label = "Chế độ đọc",
                            highlighted = false,
                            onClick = onOpenReaderMode,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("menu_reader_mode")
                        )
                        if (isHttpWebPage) {
                            CompactActionTile(
                                icon = Icons.Rounded.Share,
                                label = "Chia sẻ",
                                highlighted = false,
                                onClick = onShareLink,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_share_action")
                            )
                            CompactActionTile(
                                icon = Icons.Rounded.DownloadForOffline,
                                label = "Lưu offline",
                                highlighted = false,
                                onClick = onSaveOffline,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_save_offline")
                            )
                            CompactActionTile(
                                icon = Icons.Rounded.Translate,
                                label = "Dịch trang",
                                highlighted = false,
                                onClick = onTranslatePage,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("menu_translate_vi")
                            )
                        }
                    }

                    MenuActionRow(
                        icon = Icons.Rounded.FindInPage,
                        title = "Tìm trong trang",
                        subtitle = null,
                        onClick = onOpenFindInPage,
                        modifier = Modifier.testTag("menu_find_in_page")
                    )

                    MenuToggleRow(
                        icon = Icons.Rounded.DesktopWindows,
                        title = "Trang web cho máy tính",
                        subtitle = if (activeTab.isDesktopMode) "Đang dùng giao diện Desktop" else "Giao diện di động",
                        checked = activeTab.isDesktopMode,
                        onToggle = onToggleDesktopMode,
                        modifier = Modifier.testTag("menu_desktop_toggle")
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))

                MenuToggleRow(
                    icon = Icons.Rounded.Shield,
                    title = "Chặn quảng cáo",
                    subtitle = if (isAdBlockEnabled) "Đang bật • Đã chặn $totalAdsBlocked" else "Đã tắt",
                    checked = isAdBlockEnabled,
                    onToggle = onToggleAdBlock,
                    modifier = Modifier.testTag("menu_adblock_toggle")
                )

                MenuToggleRow(
                    icon = Icons.Rounded.Cookie,
                    title = "Ẩn hộp thoại Cookie",
                    subtitle = if (isCookieBannerBlockEnabled) "Tự động ẩn thông báo cookie" else "Đang tắt",
                    checked = isCookieBannerBlockEnabled,
                    onToggle = onToggleCookieBannerBlock,
                    modifier = Modifier.testTag("menu_cookie_banner_toggle")
                )

                MenuToggleRow(
                    icon = Icons.Rounded.DataSaverOn,
                    title = "Tiết kiệm 4G (Không tải ảnh)",
                    subtitle = if (isDataSaverEnabled) "Đang chặn tải ảnh" else "Tải ảnh đầy đủ",
                    checked = isDataSaverEnabled,
                    onToggle = onToggleDataSaver,
                    modifier = Modifier.testTag("menu_data_saver_toggle")
                )

                MenuToggleRow(
                    icon = Icons.Rounded.ZoomIn,
                    title = "Ép phóng to bằng hai ngón",
                    subtitle = if (isForceZoomEnabled) "Cho phép zoom mọi trang web" else "Theo thiết lập gốc của trang",
                    checked = isForceZoomEnabled,
                    onToggle = onToggleForceZoom,
                    modifier = Modifier.testTag("menu_force_zoom_toggle")
                )

                MenuToggleRow(
                    icon = Icons.Rounded.Fingerprint,
                    title = "Khóa ẩn danh khi thoát nền",
                    subtitle = if (isIncognitoLockEnabled) "Bảo vệ bằng vân tay / PIN" else "Không khóa khi chuyển app",
                    checked = isIncognitoLockEnabled,
                    onToggle = onToggleIncognitoLock,
                    modifier = Modifier.testTag("menu_incognito_lock_toggle")
                )

                MenuToggleRow(
                    icon = Icons.Rounded.DeleteForever,
                    title = "Tự xóa lịch sử & cache khi thoát",
                    subtitle = if (autoClearOnExit) "Tự động dọn sạch khi đóng Velo" else "Giữ lại lịch sử và bộ nhớ đệm",
                    checked = autoClearOnExit,
                    onToggle = onToggleAutoClearOnExit,
                    modifier = Modifier.testTag("menu_auto_clear_exit_toggle")
                )

                // Text Zoom Slider (80% - 150%)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.FormatSize,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "Cỡ chữ trang web",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${textZoomPercent}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = textZoomPercent.toFloat(),
                        onValueChange = { onChangeTextZoom((it / 5f).roundToInt() * 5) },
                        valueRange = 80f..150f,
                        steps = 13,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("menu_text_zoom_slider")
                    )
                }

                // Default Search Engine inline selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Công cụ tìm kiếm mặc định",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SearchEngine.entries.forEach { engine ->
                            FilterChip(
                                selected = searchEngine == engine,
                                onClick = { onSelectSearchEngine(engine) },
                                label = {
                                    Text(
                                        text = engine.displayName,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("search_engine_chip_${engine.name.lowercase()}")
                            )
                        }
                    }
                }

                // Dark Mode inline selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "Chế độ tối",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = themeMode == ChromeOsThemeMode.SYSTEM,
                            onClick = { onSelectThemeMode(ChromeOsThemeMode.SYSTEM) },
                            label = { Text("Tự động") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_chip_system")
                        )
                        FilterChip(
                            selected = themeMode == ChromeOsThemeMode.LIGHT,
                            onClick = { onSelectThemeMode(ChromeOsThemeMode.LIGHT) },
                            label = { Text("Sáng") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_chip_light")
                        )
                        FilterChip(
                            selected = themeMode == ChromeOsThemeMode.DARK,
                            onClick = { onSelectThemeMode(ChromeOsThemeMode.DARK) },
                            label = { Text("Tối") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("theme_chip_dark")
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))

                // Check for Updates
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isCheckingUpdate) {
                            onCheckUpdates()
                        }
                        .testTag("menu_check_updates")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.check_for_updates),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Velo v${BuildConfig.VERSION_NAME}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (isCheckingUpdate) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactActionTile(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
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
                modifier = Modifier.size(20.dp)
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

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun MenuToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onToggle)
            .padding(horizontal = 4.dp, vertical = 4.dp),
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
                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
            onCheckedChange = { onToggle() }
        )
    }
}

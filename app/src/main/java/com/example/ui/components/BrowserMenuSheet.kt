package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.BrowserTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserMenuSheet(
    activeTab: BrowserTab,
    isBookmarked: Boolean,
    isAdBlockEnabled: Boolean,
    isScrollToolbarEnabled: Boolean,
    totalAdsBlocked: Long,
    onDismiss: () -> Unit,
    onToggleBookmark: () -> Unit,
    onReload: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onOpenReaderMode: () -> Unit,
    onToggleIncognito: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleScrollToolbar: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAboutSettings: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            // Quick Action Row (when on a webpage)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MenuQuickTile(
                    icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    label = if (isBookmarked) "Đã lưu" else "Dấu trang",
                    enabled = !activeTab.isHome,
                    highlighted = isBookmarked,
                    onClick = {
                        onToggleBookmark()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_bookmark_action")
                )
                MenuQuickTile(
                    icon = Icons.Rounded.Refresh,
                    label = "Tải lại",
                    enabled = !activeTab.isHome,
                    highlighted = false,
                    onClick = {
                        onReload()
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_reload_action")
                )
                MenuQuickTile(
                    icon = Icons.Rounded.ContentCopy,
                    label = "Sao chép",
                    enabled = !activeTab.isHome,
                    highlighted = false,
                    onClick = onCopyUrl,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("menu_copy_action")
                )
                MenuQuickTile(
                    icon = Icons.Rounded.Share,
                    label = "Chia sẻ",
                    enabled = !activeTab.isHome,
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

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Spacer(modifier = Modifier.height(8.dp))

            // Mode Toggles
            MenuToggleRow(
                icon = Icons.Rounded.DesktopWindows,
                title = stringResource(R.string.desktop_site),
                subtitle = if (activeTab.isDesktopMode) "Đang hiển thị bản máy tính" else "Tối ưu cho màn hình di động",
                checked = activeTab.isDesktopMode,
                onToggle = onToggleDesktopMode,
                testTag = "menu_desktop_toggle"
            )

            MenuActionRow(
                icon = Icons.AutoMirrored.Rounded.ChromeReaderMode,
                title = stringResource(R.string.reader_mode),
                subtitle = "Loại bỏ chi tiết thừa, tập trung đọc bài",
                enabled = !activeTab.isHome,
                onClick = onOpenReaderMode,
                testTag = "menu_reader_mode"
            )

            MenuToggleRow(
                icon = Icons.Rounded.VisibilityOff,
                title = stringResource(R.string.incognito_mode),
                subtitle = "Không lưu lịch sử & cookie",
                checked = activeTab.isIncognito,
                onToggle = {
                    onDismiss()
                    onToggleIncognito()
                },
                testTag = "menu_incognito_toggle"
            )

            MenuToggleRow(
                icon = Icons.Rounded.Shield,
                title = stringResource(R.string.ad_blocker),
                subtitle = "Đã chặn $totalAdsBlocked quảng cáo & trình theo dõi",
                checked = isAdBlockEnabled,
                onToggle = onToggleAdBlock,
                testTag = "menu_adblock_toggle"
            )

            MenuToggleRow(
                icon = Icons.Rounded.SwapVert,
                title = "Tự động ẩn thanh công cụ",
                subtitle = "Ẩn thanh điều hướng khi cuộn xuống",
                checked = isScrollToolbarEnabled,
                onToggle = onToggleScrollToolbar,
                testTag = "menu_scroll_toolbar_toggle"
            )

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            Spacer(modifier = Modifier.height(8.dp))

            // Library Destinations
            MenuActionRow(
                icon = Icons.Rounded.Bookmarks,
                title = stringResource(R.string.bookmarks_title),
                subtitle = "Trang web đã lưu cục bộ",
                enabled = true,
                onClick = onOpenBookmarks,
                testTag = "menu_bookmarks_nav"
            )
            MenuActionRow(
                icon = Icons.Rounded.History,
                title = stringResource(R.string.history_title),
                subtitle = "Các trang đã truy cập gần đây",
                enabled = true,
                onClick = onOpenHistory,
                testTag = "menu_history_nav"
            )
            MenuActionRow(
                icon = Icons.Rounded.Download,
                title = stringResource(R.string.downloads_title),
                subtitle = "Quản lý tệp đã tải về",
                enabled = true,
                onClick = onOpenDownloads,
                testTag = "menu_downloads_nav"
            )
            MenuActionRow(
                icon = Icons.Rounded.Info,
                title = stringResource(R.string.settings_about_title),
                subtitle = "Phiên bản hiện tại & kiểm tra cập nhật",
                enabled = true,
                onClick = onOpenAboutSettings,
                testTag = "menu_about_settings_nav"
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MenuQuickTile(
    icon: ImageVector,
    label: String,
    enabled: Boolean,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = when {
            highlighted -> MaterialTheme.colorScheme.primaryContainer
            enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        },
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    highlighted -> MaterialTheme.colorScheme.primary
                    enabled -> MaterialTheme.colorScheme.onSurface
                    else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                },
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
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
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .minimumInteractiveComponentSize()
            .clickable(onClick = onToggle)
            .padding(horizontal = 8.dp, vertical = 10.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() }
        )
    }
}

@Composable
private fun MenuActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .minimumInteractiveComponentSize()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

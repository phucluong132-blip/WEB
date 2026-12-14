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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FindInPage
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.ui.theme.LocalVeloResponsive

private data class GridMenuAction(
    val icon: ImageVector,
    val label: String,
    val badge: String? = null,
    val isActive: Boolean = false,
    val enabled: Boolean = true,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
fun BrowserMenuSheet(
    activeTab: BrowserTab,
    isBookmarked: Boolean,
    isAdBlockEnabled: Boolean,
    isDarkWebEnabled: Boolean,
    isScrollToolbarEnabled: Boolean,
    totalAdsBlocked: Long,
    onDismiss: () -> Unit,
    onToggleBookmark: () -> Unit,
    onReload: () -> Unit,
    onShare: () -> Unit,
    onCopyUrl: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onOpenReaderMode: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onToggleDarkWeb: () -> Unit,
    onToggleIncognito: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleScrollToolbar: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAboutSettings: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    val responsive = LocalVeloResponsive.current
    val columns = responsive.menuGridColumns

    val gridItems = listOf(
        GridMenuAction(
            icon = Icons.AutoMirrored.Rounded.ChromeReaderMode,
            label = "Đọc sách",
            enabled = !activeTab.isHome,
            testTag = "menu_reader_mode",
            onClick = onOpenReaderMode
        ),
        GridMenuAction(
            icon = Icons.Rounded.FindInPage,
            label = "Tìm trang",
            enabled = !activeTab.isHome,
            testTag = "menu_find_in_page",
            onClick = onOpenFindInPage
        ),
        GridMenuAction(
            icon = Icons.Rounded.DarkMode,
            label = "Nền tối web",
            isActive = isDarkWebEnabled,
            testTag = "menu_dark_web_toggle",
            onClick = onToggleDarkWeb
        ),
        GridMenuAction(
            icon = Icons.Rounded.DesktopWindows,
            label = "Máy tính",
            isActive = activeTab.isDesktopMode,
            testTag = "menu_desktop_toggle",
            onClick = onToggleDesktopMode
        ),
        GridMenuAction(
            icon = Icons.Rounded.Shield,
            label = "Chặn QC",
            badge = if (isAdBlockEnabled && totalAdsBlocked > 0) totalAdsBlocked.toString() else null,
            isActive = isAdBlockEnabled,
            testTag = "menu_adblock_toggle",
            onClick = onToggleAdBlock
        ),
        GridMenuAction(
            icon = Icons.Rounded.VisibilityOff,
            label = "Ẩn danh",
            isActive = activeTab.isIncognito,
            testTag = "menu_incognito_toggle",
            onClick = {
                onDismiss()
                onToggleIncognito()
            }
        ),
        GridMenuAction(
            icon = Icons.Rounded.Bookmarks,
            label = "Dấu trang",
            testTag = "menu_bookmarks_nav",
            onClick = onOpenBookmarks
        ),
        GridMenuAction(
            icon = Icons.Rounded.History,
            label = "Lịch sử",
            testTag = "menu_history_nav",
            onClick = onOpenHistory
        ),
        GridMenuAction(
            icon = Icons.Rounded.Download,
            label = "Tải xuống",
            testTag = "menu_downloads_nav",
            onClick = onOpenDownloads
        ),
        GridMenuAction(
            icon = Icons.Rounded.SwapVert,
            label = "Ẩn thanh",
            isActive = isScrollToolbarEnabled,
            testTag = "menu_scroll_toolbar_toggle",
            onClick = onToggleScrollToolbar
        ),
        GridMenuAction(
            icon = Icons.Rounded.Info,
            label = "Cài đặt",
            testTag = "menu_about_settings_nav",
            onClick = onOpenAboutSettings
        )
    )

    // Scrim + Compact Floating Popover Card anchored cleanly above bottom edge
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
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
                .widthIn(max = 520.dp)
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
                // Page Quick Action Strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MenuQuickPill(
                        icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                        label = if (isBookmarked) "Đã lưu" else "Lưu trang",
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
                    MenuQuickPill(
                        icon = Icons.Rounded.Refresh,
                        label = stringResource(R.string.reload_page),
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
                    MenuQuickPill(
                        icon = Icons.Rounded.ContentCopy,
                        label = "Sao chép",
                        enabled = !activeTab.isHome,
                        highlighted = false,
                        onClick = onCopyUrl,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("menu_copy_action")
                    )
                    MenuQuickPill(
                        icon = Icons.Rounded.Share,
                        label = stringResource(R.string.share_page),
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

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                // Compact Floating Icon Grid
                val rows = gridItems.chunked(columns)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { item ->
                                MenuGridTile(
                                    action = item,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(columns - rowItems.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuQuickPill(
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
            enabled -> MaterialTheme.colorScheme.surfaceVariant
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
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
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun MenuGridTile(
    action: GridMenuAction,
    modifier: Modifier = Modifier
) {
    val containerColor = when {
        !action.enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        action.isActive -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
    }
    val contentColor = when {
        !action.enabled -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
        action.isActive -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = if (action.isActive) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
        } else {
            null
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = action.enabled, onClick = action.onClick)
            .testTag(action.testTag)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = action.icon,
                    contentDescription = action.label,
                    tint = if (action.isActive && action.enabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        contentColor
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (action.badge != null) "${action.label} (${action.badge})" else action.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (action.isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
            )
        }
    }
}

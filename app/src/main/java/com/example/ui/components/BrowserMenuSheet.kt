package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Undo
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
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.browser.UrlUtils
import com.example.ui.theme.ChromeOsThemeMode
import com.example.ui.theme.IncognitoAlertAccent
import com.example.ui.theme.LocalVeloResponsive
import kotlin.math.roundToInt

private enum class MenuPanel {
    MAIN,
    SETTINGS
}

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
    isHttpsOnlyEnabled: Boolean,
    isBlockThirdPartyCookiesEnabled: Boolean,
    isIncognitoLockEnabled: Boolean,
    autoClearOnExit: Boolean,
    totalAdsBlocked: Long,
    hasRecentlyClosedTabs: Boolean,
    isCheckingUpdate: Boolean,
    initialSettingsPanel: Boolean = false,
    onDismiss: () -> Unit,
    onNewTab: (Boolean) -> Unit,
    onReopenLastClosedTab: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onBackWeb: () -> Unit,
    onForwardWeb: () -> Unit,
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
    onOpenPageInfo: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onOpenFindInPage: () -> Unit,
    onWipeAllIncognito: () -> Unit,
    onOpenClearDataDialog: () -> Unit,
    onToggleAdBlock: () -> Unit,
    onToggleDataSaver: () -> Unit,
    onToggleCookieBannerBlock: () -> Unit,
    onToggleForceZoom: () -> Unit,
    onToggleHttpsOnly: () -> Unit,
    onToggleBlockThirdPartyCookies: () -> Unit,
    onToggleIncognitoLock: () -> Unit,
    onToggleAutoClearOnExit: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    onCheckUpdates: () -> Unit
) {
    var activePanel by remember(initialSettingsPanel) {
        mutableStateOf(if (initialSettingsPanel) MenuPanel.SETTINGS else MenuPanel.MAIN)
    }

    BackHandler {
        if (activePanel == MenuPanel.SETTINGS) {
            activePanel = MenuPanel.MAIN
        } else {
            onDismiss()
        }
    }

    val responsive = LocalVeloResponsive.current
    val isWebPage = !activeTab.isHome && activeTab.url.isNotBlank()
    val isHttpWebPage = isWebPage && !activeTab.url.startsWith("file://", ignoreCase = true)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            border = BorderStroke(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = responsive.maxSheetWidth)
                .heightIn(max = 640.dp)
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
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 10.dp, bottom = 6.dp)
                        .size(width = 36.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                )

                AnimatedContent(
                    targetState = activePanel,
                    transitionSpec = {
                        if (targetState == MenuPanel.SETTINGS) {
                            (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally { -it / 3 } + fadeOut())
                        } else {
                            (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                                (slideOutHorizontally { it / 3 } + fadeOut())
                        }
                    },
                    label = "menu_panel_transition"
                ) { panel ->
                    when (panel) {
                        MenuPanel.MAIN -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Top 5-Button Browser Navigation + Page Security Strip (when on a webpage)
                                if (isWebPage) {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .clickable(onClick = onOpenPageInfo)
                                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                                                    .testTag("menu_page_info_row"),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                val isHttps = UrlUtils.isHttps(activeTab.url)
                                                Icon(
                                                    imageVector = if (isHttps) Icons.Rounded.Lock else Icons.Rounded.WarningAmber,
                                                    contentDescription = null,
                                                    tint = if (isHttps) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(
                                                    text = UrlUtils.extractDisplayDomain(activeTab.url),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                if (isAdBlockEnabled && activeTab.blockedAdsCount > 0) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = MaterialTheme.colorScheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            text = "Chặn ${activeTab.blockedAdsCount} QC",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))

                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceEvenly,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        onBackWeb()
                                                        onDismiss()
                                                    },
                                                    enabled = activeTab.canGoBack,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("menu_nav_back")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                        contentDescription = stringResource(R.string.back),
                                                        tint = if (activeTab.canGoBack) {
                                                            MaterialTheme.colorScheme.onSurface
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
                                                        }
                                                    )
                                                }

                                                IconButton(
                                                    onClick = {
                                                        onForwardWeb()
                                                        onDismiss()
                                                    },
                                                    enabled = activeTab.canGoForward,
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .testTag("menu_nav_forward")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                        contentDescription = "Tiến tới",
                                                        tint = if (activeTab.canGoForward) {
                                                            MaterialTheme.colorScheme.onSurface
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
                                                        }
                                                    )
                                                }

                                                Box(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .clip(RoundedCornerShape(50))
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
                                                        .testTag("menu_reload_action"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Refresh,
                                                        contentDescription = stringResource(R.string.reload_page),
                                                        tint = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }

                                                if (isHttpWebPage) {
                                                    IconButton(
                                                        onClick = {
                                                            onToggleBookmark()
                                                            onDismiss()
                                                        },
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("menu_bookmark_action")
                                                    ) {
                                                        Icon(
                                                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                                                            contentDescription = "Dấu trang",
                                                            tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }

                                                    IconButton(
                                                        onClick = onShareLink,
                                                        modifier = Modifier
                                                            .minimumInteractiveComponentSize()
                                                            .testTag("menu_share_action")
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Share,
                                                            contentDescription = "Chia sẻ",
                                                            tint = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                // Primary Grid Row 1: Tab mới | Ẩn danh | Quét QR
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MenuTile(
                                        icon = Icons.Rounded.Add,
                                        label = stringResource(R.string.new_tab),
                                        highlighted = false,
                                        onClick = { onNewTab(false) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("menu_new_tab")
                                    )
                                    MenuTile(
                                        icon = Icons.Rounded.VisibilityOff,
                                        label = "Ẩn danh",
                                        highlighted = activeTab.isIncognito,
                                        onClick = { onNewTab(true) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("menu_incognito_toggle")
                                    )
                                    MenuTile(
                                        icon = Icons.Rounded.QrCodeScanner,
                                        label = "Quét mã QR",
                                        highlighted = false,
                                        onClick = onOpenQrScanner,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("menu_qr_scan_action")
                                    )
                                }

                                // Primary Grid Row 2: Dấu trang | Lịch sử | Tệp tải xuống
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MenuTile(
                                        icon = Icons.Rounded.Bookmarks,
                                        label = stringResource(R.string.bookmarks_title),
                                        highlighted = false,
                                        onClick = onOpenBookmarks,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("menu_bookmarks_nav")
                                    )
                                    MenuTile(
                                        icon = Icons.Rounded.History,
                                        label = "Lịch sử",
                                        highlighted = false,
                                        onClick = onOpenHistory,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("menu_history_nav")
                                    )
                                    MenuTile(
                                        icon = Icons.Rounded.FolderOpen,
                                        label = "Tải xuống",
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
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = stringResource(R.string.incognito_wipe_all_button),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = IncognitoAlertAccent
                                            )
                                        }
                                    }
                                }

                                if (isWebPage) {
                                    // Webpage Tools Grid
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            MenuTile(
                                                icon = Icons.AutoMirrored.Rounded.ChromeReaderMode,
                                                label = "Chế độ đọc",
                                                highlighted = false,
                                                onClick = onOpenReaderMode,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("menu_reader_mode")
                                            )
                                            MenuTile(
                                                icon = Icons.Rounded.DesktopWindows,
                                                label = "Máy tính",
                                                highlighted = activeTab.isDesktopMode,
                                                onClick = onToggleDesktopMode,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("menu_desktop_toggle")
                                            )
                                            MenuTile(
                                                icon = Icons.Rounded.FindInPage,
                                                label = "Tìm chữ",
                                                highlighted = false,
                                                onClick = onOpenFindInPage,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("menu_find_in_page")
                                            )
                                        }

                                        if (isHttpWebPage) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                MenuTile(
                                                    icon = Icons.Rounded.DownloadForOffline,
                                                    label = "Lưu offline",
                                                    highlighted = false,
                                                    onClick = onSaveOffline,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("menu_save_offline")
                                                )
                                                MenuTile(
                                                    icon = Icons.Rounded.Translate,
                                                    label = "Dịch Việt",
                                                    highlighted = false,
                                                    onClick = onTranslatePage,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("menu_translate_vi")
                                                )
                                                if (hasRecentlyClosedTabs) {
                                                    MenuTile(
                                                        icon = Icons.AutoMirrored.Rounded.Undo,
                                                        label = "Mở lại tab",
                                                        highlighted = false,
                                                        onClick = {
                                                            onReopenLastClosedTab()
                                                            onDismiss()
                                                        },
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("menu_reopen_tab")
                                                    )
                                                } else {
                                                    MenuTile(
                                                        icon = Icons.Rounded.Shield,
                                                        label = "Bảo mật",
                                                        highlighted = UrlUtils.isHttps(activeTab.url),
                                                        onClick = onOpenPageInfo,
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .testTag("menu_page_security_tile")
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else if (hasRecentlyClosedTabs) {
                                    MenuActionRow(
                                        icon = Icons.AutoMirrored.Rounded.Undo,
                                        title = "Mở lại tab vừa đóng",
                                        subtitle = "Khôi phục trang web bạn vừa đóng gần đây",
                                        onClick = {
                                            onReopenLastClosedTab()
                                            onDismiss()
                                        },
                                        modifier = Modifier.testTag("menu_reopen_tab")
                                    )
                                }

                                // Quick Protection Card
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        MenuToggleRow(
                                            icon = Icons.Rounded.Shield,
                                            title = "Chặn quảng cáo & theo dõi",
                                            subtitle = if (isAdBlockEnabled) "Đang bật • Đã chặn $totalAdsBlocked" else "Đã tắt",
                                            checked = isAdBlockEnabled,
                                            onToggle = onToggleAdBlock,
                                            modifier = Modifier.testTag("menu_adblock_toggle")
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                                        MenuToggleRow(
                                            icon = Icons.Rounded.DataSaverOn,
                                            title = "Tiết kiệm 4G (Chặn tải ảnh)",
                                            subtitle = if (isDataSaverEnabled) "Đang chặn tải ảnh" else "Hiển thị ảnh đầy đủ",
                                            checked = isDataSaverEnabled,
                                            onToggle = onToggleDataSaver,
                                            modifier = Modifier.testTag("menu_data_saver_toggle")
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                                        MenuActionRow(
                                            icon = Icons.Rounded.DeleteSweep,
                                            title = "Xóa dữ liệu duyệt web",
                                            subtitle = "Lịch sử, cookie, bộ nhớ đệm...",
                                            onClick = onOpenClearDataDialog,
                                            modifier = Modifier.testTag("menu_clear_data_action")
                                        )
                                    }
                                }

                                // Footer Navigation: Settings & Security + Check Updates
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { activePanel = MenuPanel.SETTINGS }
                                            .testTag("menu_open_settings")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Settings,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Cài đặt & Bảo mật",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable(enabled = !isCheckingUpdate) { onCheckUpdates() }
                                            .testTag("menu_check_updates")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (isCheckingUpdate) {
                                                CircularProgressIndicator(
                                                    strokeWidth = 2.dp,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            } else {
                                                Icon(
                                                    imageVector = Icons.Rounded.SystemUpdate,
                                                    contentDescription = stringResource(R.string.check_for_updates),
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = "v${BuildConfig.VERSION_NAME}",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        MenuPanel.SETTINGS -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { activePanel = MenuPanel.MAIN },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("menu_settings_back")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = stringResource(R.string.back)
                                        )
                                    }
                                    Text(
                                        text = "Cài đặt & Bảo mật",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                Text(
                                    text = "BẢO MẬT & QUYỀN RIÊNG TƯ",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )

                                MenuToggleRow(
                                    icon = Icons.Rounded.Https,
                                    title = "Chỉ dùng kết nối HTTPS",
                                    subtitle = if (isHttpsOnlyEnabled) "Tự động nâng cấp HTTP sang HTTPS an toàn" else "Cho phép mở trang HTTP không mã hóa",
                                    checked = isHttpsOnlyEnabled,
                                    onToggle = onToggleHttpsOnly,
                                    modifier = Modifier.testTag("menu_https_only_toggle")
                                )

                                MenuToggleRow(
                                    icon = Icons.Rounded.Lock,
                                    title = "Chặn Cookie bên thứ ba",
                                    subtitle = if (isBlockThirdPartyCookiesEnabled) "Ngăn theo dõi chéo giữa các trang web" else "Cho phép mọi cookie bên thứ ba",
                                    checked = isBlockThirdPartyCookiesEnabled,
                                    onToggle = onToggleBlockThirdPartyCookies,
                                    modifier = Modifier.testTag("menu_3p_cookie_toggle")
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
                                    icon = Icons.Rounded.Fingerprint,
                                    title = "Khóa ẩn danh khi thoát nền",
                                    subtitle = if (isIncognitoLockEnabled) "Che và yêu cầu vân tay / PIN khi quay lại" else "Không khóa khi chuyển ứng dụng",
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

                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f))

                                Text(
                                    text = "HIỂN THỊ & TÌM KIẾM",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                                                text = "Cỡ chữ trang web (${textZoomPercent}%)",
                                                style = MaterialTheme.typography.bodyLarge
                                            )
                                        }
                                        if (textZoomPercent != 100) {
                                            TextButton(
                                                onClick = { onChangeTextZoom(100) },
                                                modifier = Modifier.minimumInteractiveComponentSize()
                                            ) {
                                                Text("Mặc định")
                                            }
                                        }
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

                                MenuToggleRow(
                                    icon = Icons.Rounded.ZoomIn,
                                    title = "Ép phóng to bằng hai ngón",
                                    subtitle = if (isForceZoomEnabled) "Cho phép zoom mọi trang web" else "Theo thiết lập gốc của trang",
                                    checked = isForceZoomEnabled,
                                    onToggle = onToggleForceZoom,
                                    modifier = Modifier.testTag("menu_force_zoom_toggle")
                                )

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
                                            style = MaterialTheme.typography.bodyLarge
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
                                            text = "Chế độ giao diện",
                                            style = MaterialTheme.typography.bodyLarge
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
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MenuTile(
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
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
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
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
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
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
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
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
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

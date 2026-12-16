package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.browser.BrowserTab
import com.example.browser.UrlUtils
import com.example.ui.theme.IncognitoPrimaryContainer
import com.example.ui.theme.LocalVeloResponsive

@Composable
fun BottomBrowserBar(
    activeTab: BrowserTab,
    tabCount: Int,
    onBackClick: () -> Unit,
    onHomeClick: () -> Unit,
    onOmniboxClick: () -> Unit,
    onQrScanClick: () -> Unit,
    onSwipeAdjacentTab: (Boolean) -> Unit,
    onTabsClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val responsive = LocalVeloResponsive.current
    val canGoBack = !activeTab.isHome
    val currentSwipeHandler by rememberUpdatedState(onSwipeAdjacentTab)
    var accumulatedDrag by remember { mutableFloatStateOf(0f) }

    val pillColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (activeTab.isIncognito) {
            IncognitoPrimaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
        },
        label = "bottom_pill_color"
    )
    val pillBorderColor by androidx.compose.animation.animateColorAsState(
        targetValue = if (activeTab.isIncognito) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
        } else {
            MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)
        },
        label = "bottom_pill_border"
    )
    val animatedProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = (activeTab.progress.coerceIn(5, 100)) / 100f,
        label = "page_progress_anim"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!activeTab.isHome && activeTab.isLoading) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            } else {
                HorizontalDivider(
                    thickness = 0.5.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = responsive.maxSheetWidth)
                    .navigationBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // 1. Back (<)
                IconButton(
                    onClick = onBackClick,
                    enabled = canGoBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nav_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = stringResource(R.string.back),
                        tint = if (canGoBack) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.32f)
                        },
                        modifier = Modifier.size(26.dp)
                    )
                }

                // 2. Home
                IconButton(
                    onClick = onHomeClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nav_home_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Home,
                        contentDescription = stringResource(R.string.home),
                        tint = if (activeTab.isHome) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(22.dp)
                    )
                }

                // 3. Rounded Center Address / Search Pill (supports horizontal swipe to switch tabs + inline QR)
                val displayText = when {
                    activeTab.isHome && activeTab.isIncognito -> "Ẩn danh • Tìm hoặc nhập URL"
                    activeTab.isHome || activeTab.url.isBlank() -> "Tìm kiếm hoặc nhập URL"
                    else -> UrlUtils.extractDisplayDomain(activeTab.url)
                }
                val isHttps = !activeTab.isHome && activeTab.url.startsWith("https://", ignoreCase = true)

                Surface(
                    shape = RoundedCornerShape(50),
                    color = pillColor,
                    border = BorderStroke(
                        width = if (activeTab.isIncognito) 1.dp else 0.75.dp,
                        color = pillBorderColor
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .pointerInput(activeTab.id) {
                            detectHorizontalDragGestures(
                                onDragStart = { accumulatedDrag = 0f },
                                onDragCancel = { accumulatedDrag = 0f },
                                onHorizontalDrag = { _, dragAmount ->
                                    accumulatedDrag += dragAmount
                                },
                                onDragEnd = {
                                    if (accumulatedDrag > 68f) {
                                        currentSwipeHandler(true)
                                    } else if (accumulatedDrag < -68f) {
                                        currentSwipeHandler(false)
                                    }
                                    accumulatedDrag = 0f
                                }
                            )
                        }
                        .clickable(onClick = onOmniboxClick)
                        .testTag("bottom_url_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 12.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = when {
                                activeTab.isIncognito -> Icons.Rounded.VisibilityOff
                                isHttps -> Icons.Rounded.Lock
                                else -> Icons.Rounded.Search
                            },
                            contentDescription = null,
                            tint = when {
                                activeTab.isIncognito || isHttps -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = displayText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (activeTab.isHome && !activeTab.isIncognito) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onQrScanClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bottom_qr_scan_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = "Quét mã QR",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // 4. Rounded-Square Tab Counter
                val tabLabel = if (tabCount > 99) "99+" else tabCount.toString()
                val tabContentDesc = "Đang mở $tabCount tab"
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClick = onTabsClick)
                        .semantics { contentDescription = tabContentDesc }
                        .testTag("nav_tabs_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .border(
                                width = 1.75.dp,
                                color = if (activeTab.isIncognito) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                shape = RoundedCornerShape(6.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tabLabel,
                            fontSize = if (tabCount >= 10) 10.sp else 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (activeTab.isIncognito) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1
                        )
                    }
                }

                // 5. Menu (⋮)
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("nav_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.menu),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

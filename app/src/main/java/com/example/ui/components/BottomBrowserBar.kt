package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.BrowserTab
import com.example.browser.UrlUtils
import com.example.ui.theme.IncognitoAlertAccent
import com.example.ui.theme.LocalVeloResponsive

@Composable
fun BottomBrowserBar(
    activeTab: BrowserTab,
    tabCount: Int,
    isToolbarHidden: Boolean,
    onOmniboxClick: () -> Unit,
    onBackClick: () -> Unit,
    onForwardClick: () -> Unit,
    onHomeClick: () -> Unit,
    onReloadOrStopClick: () -> Unit,
    onWipeAllIncognitoClick: () -> Unit,
    onTabSwitcherClick: () -> Unit,
    onMenuClick: () -> Unit,
    onRevealToolbarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val responsive = LocalVeloResponsive.current

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
        // Floating Minimalist Bottom Omni-bar + 5-Action Navigation Dock
        AnimatedVisibility(
            visible = !isToolbarHidden,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
            ) + fadeIn(),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(stiffness = Spring.StiffnessMedium)
            ) + fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(
                        horizontal = responsive.bottomDockHorizontalPadding,
                        vertical = responsive.bottomDockVerticalPadding
                    ),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                    tonalElevation = 4.dp,
                    shadowElevation = 10.dp,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = responsive.maxSheetWidth)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (activeTab.isLoading && !activeTab.isHome) {
                            LinearProgressIndicator(
                                progress = { (activeTab.progress.coerceIn(5, 100)) / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(2.5.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            // Single Unified Omni-bar Pill
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(responsive.omniboxPillHeight)
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable(onClick = onOmniboxClick)
                                    .testTag("bottom_url_bar")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 14.dp, end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when {
                                            activeTab.isIncognito -> Icons.Rounded.VisibilityOff
                                            activeTab.isHome -> Icons.Rounded.Search
                                            UrlUtils.isHttps(activeTab.url) -> Icons.Rounded.Lock
                                            else -> Icons.Rounded.Public
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            activeTab.isIncognito -> MaterialTheme.colorScheme.primary
                                            activeTab.isHome -> MaterialTheme.colorScheme.primary
                                            UrlUtils.isHttps(activeTab.url) -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )

                                    Spacer(modifier = Modifier.width(8.dp))

                                    Text(
                                        text = if (activeTab.isHome) {
                                            if (activeTab.isIncognito) {
                                                "Tìm kiếm ẩn danh hoặc nhập URL"
                                            } else {
                                                stringResource(R.string.search_hint)
                                            }
                                        } else {
                                            UrlUtils.extractDisplayDomain(activeTab.url).ifBlank { activeTab.title }
                                        },
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = responsive.omniboxTextSize
                                        ),
                                        color = if (activeTab.isHome) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )

                                    if (activeTab.isDesktopMode && !activeTab.isHome) {
                                        Icon(
                                            imageVector = Icons.Rounded.DesktopWindows,
                                            contentDescription = stringResource(R.string.desktop_site),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .padding(horizontal = 4.dp)
                                                .size(16.dp)
                                        )
                                    }

                                    if (!activeTab.isHome) {
                                        IconButton(
                                            onClick = onReloadOrStopClick,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("url_reload_button")
                                        ) {
                                            Icon(
                                                imageVector = if (activeTab.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                                                contentDescription = stringResource(
                                                    if (activeTab.isLoading) R.string.stop_loading else R.string.reload_page
                                                ),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    if (activeTab.isIncognito) {
                                        IconButton(
                                            onClick = onWipeAllIncognitoClick,
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("nav_wipe_incognito_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteSweep,
                                                contentDescription = stringResource(R.string.incognito_wipe_all_button),
                                                tint = IncognitoAlertAccent,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Clean 5-Item Essential Navigation Row: Back, Forward, Home, Tabs, Menu
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = onBackClick,
                                    enabled = !activeTab.isHome,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("nav_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.back),
                                        tint = if (!activeTab.isHome) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                                        }
                                    )
                                }

                                IconButton(
                                    onClick = onForwardClick,
                                    enabled = activeTab.canGoForward,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("nav_forward_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = stringResource(R.string.forward),
                                        tint = if (activeTab.canGoForward) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
                                        }
                                    )
                                }

                                IconButton(
                                    onClick = onHomeClick,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("nav_home_button")
                                ) {
                                    Icon(
                                        imageVector = if (activeTab.isHome) Icons.Rounded.Home else Icons.Outlined.Home,
                                        contentDescription = stringResource(R.string.home),
                                        tint = if (activeTab.isHome) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }

                                // Tab Switcher with live count badge
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(onClick = onTabSwitcherClick)
                                        .testTag("nav_tabs_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(25.dp)
                                            .border(
                                                width = 2.dp,
                                                color = if (activeTab.isIncognito) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                shape = RoundedCornerShape(8.dp)
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = if (tabCount > 99) "99+" else tabCount.toString(),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (activeTab.isIncognito) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = onMenuClick,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("nav_menu_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MoreVert,
                                        contentDescription = stringResource(R.string.menu),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compact Centered Domain Strip when scrolling down to maximize reading area
        AnimatedVisibility(
            visible = isToolbarHidden,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                tonalElevation = 4.dp,
                shadowElevation = 8.dp,
                border = BorderStroke(
                    width = 0.75.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onRevealToolbarClick)
                    .testTag("reveal_toolbar_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = when {
                            activeTab.isIncognito -> Icons.Rounded.VisibilityOff
                            UrlUtils.isHttps(activeTab.url) -> Icons.Rounded.Lock
                            else -> Icons.Rounded.Public
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = UrlUtils.extractDisplayDomain(activeTab.url).ifBlank { activeTab.title },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 220.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = "Hiện thanh điều hướng",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

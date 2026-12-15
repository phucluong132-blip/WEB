package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.browser.BrowserSheet
import com.example.browser.BrowserTab
import com.example.browser.NetworkKind
import com.example.browser.SystemStatusSnapshot
import com.example.browser.UrlUtils
import com.example.ui.theme.LocalVeloResponsive
import com.example.ui.theme.VeloWidthTier

@Composable
fun ChromeOsShelf(
    activeTab: BrowserTab,
    activeSheet: BrowserSheet,
    tabCount: Int,
    isToolbarHidden: Boolean,
    systemStatus: SystemStatusSnapshot,
    onLauncherClick: () -> Unit,
    onTabsOverviewClick: () -> Unit,
    onHomeClick: () -> Unit,
    onBookmarksClick: () -> Unit,
    onDownloadsClick: () -> Unit,
    onQuickSettingsClick: () -> Unit,
    onRevealToolbarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val responsive = LocalVeloResponsive.current
    val isNarrow = responsive.widthTier == VeloWidthTier.COMPACT_NARROW

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
    ) {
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
                    shape = RoundedCornerShape(30.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 6.dp,
                    shadowElevation = 12.dp,
                    border = BorderStroke(
                        width = 0.75.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = responsive.maxSheetWidth)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(responsive.shelfHeight)
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Left: ChromeOS Circular Everything Launcher Button
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f))
                                .clickable(onClick = onLauncherClick)
                                .testTag("launcher_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = 2.dp,
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = stringResource(R.string.chromeos_launcher_desc),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }

                        // Center: Pinned ChromeOS App Dock
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 2.dp else 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Desktop / Home
                            ShelfAppIcon(
                                icon = Icons.Rounded.Home,
                                contentDescription = stringResource(R.string.home),
                                isActive = activeTab.isHome && activeSheet == BrowserSheet.NONE,
                                onClick = onHomeClick,
                                testTag = "shelf_home_button"
                            )

                            // ChromeOS Browser / Overview Tab Counter App
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable(onClick = onTabsOverviewClick)
                                    .testTag("shelf_tabs_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (!activeTab.isHome && activeSheet == BrowserSheet.NONE) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .border(
                                                    width = 1.75.dp,
                                                    color = if (!activeTab.isHome || activeTab.isIncognito) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                    shape = RoundedCornerShape(6.dp)
                                                ),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = if (tabCount > 99) "99+" else tabCount.toString(),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (!activeTab.isHome || activeTab.isIncognito) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    ShelfActiveDot(active = !activeTab.isHome || activeSheet == BrowserSheet.TAB_SWITCHER)
                                }
                            }

                            // Bookmarks App
                            if (!isNarrow) {
                                ShelfAppIcon(
                                    icon = Icons.Rounded.Bookmarks,
                                    contentDescription = stringResource(R.string.bookmarks_title),
                                    isActive = activeSheet == BrowserSheet.BOOKMARKS,
                                    onClick = onBookmarksClick,
                                    testTag = "shelf_bookmarks_button"
                                )
                            }

                            // Files / Downloads App
                            ShelfAppIcon(
                                icon = Icons.Rounded.FolderOpen,
                                contentDescription = stringResource(R.string.chromeos_files_title),
                                isActive = activeSheet == BrowserSheet.DOWNLOADS,
                                onClick = onDownloadsClick,
                                testTag = "shelf_downloads_button"
                            )
                        }

                        // Right: ChromeOS Status Area / System Tray Pill
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (activeSheet == BrowserSheet.MENU) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f)
                            },
                            border = BorderStroke(
                                width = 0.5.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable(onClick = onQuickSettingsClick)
                                .testTag("shelf_quick_settings_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(
                                    horizontal = if (isNarrow) 10.dp else 12.dp,
                                    vertical = 7.dp
                                ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 5.dp else 7.dp)
                            ) {
                                if (activeTab.isIncognito) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = stringResource(R.string.incognito_mode),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }

                                Icon(
                                    imageVector = when (systemStatus.networkKind) {
                                        NetworkKind.WIFI -> Icons.Rounded.Wifi
                                        NetworkKind.CELLULAR -> Icons.Rounded.SignalCellularAlt
                                        NetworkKind.OTHER -> Icons.Rounded.Wifi
                                        NetworkKind.OFFLINE -> Icons.Rounded.WifiOff
                                    },
                                    contentDescription = systemStatus.networkLabel,
                                    tint = if (systemStatus.networkKind == NetworkKind.OFFLINE) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(15.dp)
                                )

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = when {
                                            systemStatus.isCharging -> Icons.Rounded.BatteryChargingFull
                                            systemStatus.batteryPercent <= 15 -> Icons.Rounded.BatteryAlert
                                            systemStatus.batteryPercent >= 90 -> Icons.Rounded.BatteryFull
                                            else -> Icons.Rounded.BatteryStd
                                        },
                                        contentDescription = "Pin ${systemStatus.batteryPercent}%",
                                        tint = when {
                                            systemStatus.isCharging -> MaterialTheme.colorScheme.primary
                                            systemStatus.batteryPercent <= 15 -> MaterialTheme.colorScheme.error
                                            else -> MaterialTheme.colorScheme.onSurface
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    if (!isNarrow) {
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = "${systemStatus.batteryPercent}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }

                                Text(
                                    text = systemStatus.clockTime,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Compact Floating Restore Pill when reading full-screen
        AnimatedVisibility(
            visible = isToolbarHidden,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp)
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
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = UrlUtils.extractDisplayDomain(activeTab.url).ifBlank { activeTab.title },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 200.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "• ${systemStatus.clockTime}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(4.dp))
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

@Composable
private fun ShelfAppIcon(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(
                        if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            ShelfActiveDot(active = isActive)
        }
    }
}

@Composable
private fun ShelfActiveDot(active: Boolean) {
    Box(
        modifier = Modifier
            .width(if (active) 12.dp else 4.dp)
            .height(3.dp)
            .clip(RoundedCornerShape(50))
            .background(
                if (active) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.22f)
                }
            )
    )
}

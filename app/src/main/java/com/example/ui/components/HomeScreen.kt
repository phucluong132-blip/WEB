package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SpeedDialEntity
import com.example.ui.theme.LocalVeloResponsive
import com.example.ui.theme.SpeedDialPalette

@Composable
fun HomeScreen(
    isIncognito: Boolean,
    speedDials: List<SpeedDialEntity>,
    onOpenSearch: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onWipeAllIncognito: () -> Unit,
    onSpeedDialClick: (SpeedDialEntity) -> Unit,
    onSaveSpeedDial: (title: String, url: String, accentHex: Long, existingId: Long?) -> Unit,
    onDeleteSpeedDial: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val responsive = LocalVeloResponsive.current
    var editingDial by remember { mutableStateOf<SpeedDialEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .padding(horizontal = responsive.screenHorizontalPadding),
        contentAlignment = Alignment.TopCenter
    ) {
        if (isIncognito) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = responsive.maxSheetWidth)
                    .padding(bottom = responsive.homeBottomClearance),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.incognito_banner),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.incognito_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(modifier = Modifier.height(22.dp))
                MinimalSearchPill(
                    isIncognito = true,
                    onClick = onOpenSearch
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onOpenQrScanner,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text("Quét QR")
                    }
                    OutlinedButton(
                        onClick = onWipeAllIncognito,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("incognito_home_wipe_button")
                    ) {
                        Text(
                            text = "Thoát & xóa ẩn danh",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        } else {
            val columns = responsive.speedDialColumns
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = responsive.maxSheetWidth),
                contentPadding = PaddingValues(
                    top = responsive.homeBrandTopPadding + 16.dp,
                    bottom = responsive.homeBottomClearance
                ),
                horizontalArrangement = Arrangement.spacedBy(responsive.speedDialSpacing),
                verticalArrangement = Arrangement.spacedBy(responsive.speedDialSpacing + 4.dp)
            ) {
                item(span = { GridItemSpan(columns) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontSize = responsive.homeBrandFontSize
                            ),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        MinimalSearchPill(
                            isIncognito = false,
                            onClick = onOpenSearch
                        )
                    }
                }

                items(speedDials, key = { it.id }) { dial ->
                    SpeedDialTile(
                        dial = dial,
                        tileSize = responsive.speedDialTileSize,
                        cornerRadius = responsive.speedDialCornerRadius,
                        onClick = { onSpeedDialClick(dial) },
                        onLongClick = { editingDial = dial }
                    )
                }

                item(key = "add_speed_dial") {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(RoundedCornerShape(responsive.speedDialCornerRadius))
                            .minimumInteractiveComponentSize()
                            .clickable { showAddDialog = true }
                            .padding(vertical = 4.dp)
                            .testTag("add_speed_dial_button")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(responsive.speedDialCornerRadius),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(
                                width = 0.75.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            ),
                            modifier = Modifier.size(responsive.speedDialTileSize)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.add_shortcut),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.add_shortcut),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog || editingDial != null) {
        SpeedDialEditorDialog(
            existing = editingDial,
            onDismiss = {
                showAddDialog = false
                editingDial = null
            },
            onSave = { title, url, colorHex ->
                onSaveSpeedDial(title, url, colorHex, editingDial?.id)
                showAddDialog = false
                editingDial = null
            },
            onDelete = {
                editingDial?.let { onDeleteSpeedDial(it.id) }
                showAddDialog = false
                editingDial = null
            }
        )
    }
}

@Composable
private fun MinimalSearchPill(
    isIncognito: Boolean,
    onClick: () -> Unit
) {
    val responsive = LocalVeloResponsive.current
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(responsive.omniboxPillHeight + 6.dp)
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag("home_search_pill")
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (isIncognito) {
                    "Tìm kiếm ẩn danh hoặc nhập URL"
                } else {
                    stringResource(R.string.search_hint)
                },
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = responsive.omniboxTextSize
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpeedDialTile(
    dial: SpeedDialEntity,
    tileSize: Dp,
    cornerRadius: Dp,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val accent = Color(dial.accentHex)
    val initial = dial.title.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "W"

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(cornerRadius))
            .minimumInteractiveComponentSize()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 4.dp)
            .testTag("speed_dial_${dial.id}")
    ) {
        Surface(
            shape = RoundedCornerShape(cornerRadius),
            color = accent.copy(alpha = 0.14f),
            modifier = Modifier.size(tileSize)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = accent
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = dial.title,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpeedDialEditorDialog(
    existing: SpeedDialEntity?,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String, accentHex: Long) -> Unit,
    onDelete: () -> Unit
) {
    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var url by remember(existing) { mutableStateOf(existing?.url.orEmpty()) }
    var selectedColor by remember(existing) {
        mutableLongStateOf(existing?.accentHex ?: SpeedDialPalette.first())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = if (existing == null) "Thêm lối tắt web" else "Chỉnh sửa lối tắt web",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tên hiển thị") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Địa chỉ web (URL)") },
                    placeholder = { Text("https://example.com") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Màu biểu tượng",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpeedDialPalette.forEach { hex ->
                        val isSelected = hex == selectedColor
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .then(
                                        if (isSelected) {
                                            Modifier.border(
                                                2.5.dp,
                                                MaterialTheme.colorScheme.onSurface,
                                                CircleShape
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, url, selectedColor) },
                enabled = title.isNotBlank() && url.isNotBlank(),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (existing != null) {
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(stringResource(R.string.delete), color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    )
}

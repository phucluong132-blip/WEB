package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.BookmarkEntity
import com.example.data.local.DownloadEntity
import com.example.data.local.HistoryEntity
import com.example.data.local.OfflinePageEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024f)
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
    }
}

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkEntity>,
    offlinePages: List<OfflinePageEntity>,
    onOpenUrl: (String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onOpenOfflinePage: (OfflinePageEntity) -> Unit,
    onDeleteOfflinePage: (OfflinePageEntity) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    var search by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Bookmarks, 1 = Offline Pages

    val filteredBookmarks = remember(search, bookmarks) {
        if (search.isBlank()) bookmarks
        else bookmarks.filter {
            it.title.contains(search, true) || it.url.contains(search, true)
        }
    }
    val filteredOffline = remember(search, offlinePages) {
        if (search.isBlank()) offlinePages
        else offlinePages.filter {
            it.title.contains(search, true) || it.url.contains(search, true)
        }
    }
    val formatter = remember { SimpleDateFormat("HH:mm • dd/MM", Locale.getDefault()) }

    LibraryScaffold(
        title = stringResource(R.string.bookmarks_title),
        onBack = onDismiss,
        searchQuery = search,
        onSearchChange = { search = it },
        headerChips = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Dấu trang (${bookmarks.size})") },
                    modifier = Modifier.testTag("bookmarks_tab_chip")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Trang ngoại tuyến (${offlinePages.size})") },
                    modifier = Modifier.testTag("offline_pages_tab_chip")
                )
            }
        },
        emptyIcon = if (selectedTab == 0) Icons.Rounded.Bookmark else Icons.Rounded.DownloadForOffline,
        emptyTitle = if (selectedTab == 0) "Chưa có dấu trang nào" else "Chưa có trang đọc ngoại tuyến",
        emptyTip = if (selectedTab == 0) {
            "Nhấn biểu tượng dấu trang trong menu khi đang duyệt web để lưu lại."
        } else {
            "Chọn \"Lưu offline\" trong menu ⋮ khi mở một trang web để đọc khi không có mạng."
        },
        isEmpty = if (selectedTab == 0) filteredBookmarks.isEmpty() else filteredOffline.isEmpty()
    ) {
        if (selectedTab == 0) {
            items(filteredBookmarks, key = { "bm_${it.id}" }) { item ->
                LibraryItemCard(
                    icon = Icons.Rounded.Bookmark,
                    title = item.title,
                    subtitle = item.url,
                    trailingText = null,
                    onClick = { onOpenUrl(item.url) },
                    onDelete = { onDeleteBookmark(item.id) }
                )
            }
        } else {
            items(filteredOffline, key = { "off_${it.id}" }) { page ->
                val sizeLabel = formatByteSize(page.fileSizeBytes)
                val dateLabel = formatter.format(Date(page.savedAt))
                LibraryItemCard(
                    icon = Icons.Rounded.DownloadForOffline,
                    title = page.title,
                    subtitle = page.url,
                    trailingText = if (sizeLabel.isNotBlank()) "$sizeLabel • $dateLabel" else dateLabel,
                    actionIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = { onOpenOfflinePage(page) },
                    onDelete = { onDeleteOfflinePage(page) }
                )
            }
        }
    }
}

@Composable
fun HistoryScreen(
    history: List<HistoryEntity>,
    onOpenUrl: (String) -> Unit,
    onDeleteHistoryItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    var search by remember { mutableStateOf("") }
    val filtered = remember(search, history) {
        if (search.isBlank()) history
        else history.filter {
            it.title.contains(search, true) || it.url.contains(search, true)
        }
    }
    val formatter = remember { SimpleDateFormat("HH:mm • dd/MM", Locale.getDefault()) }

    LibraryScaffold(
        title = stringResource(R.string.history_title),
        onBack = onDismiss,
        searchQuery = search,
        onSearchChange = { search = it },
        actionButton = if (history.isNotEmpty()) {
            {
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("clear_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.clear_history),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        } else null,
        emptyIcon = Icons.Rounded.History,
        emptyTitle = "Lịch sử trống",
        emptyTip = "Các trang bạn truy cập ở chế độ thường sẽ hiển thị tại đây.",
        isEmpty = filtered.isEmpty()
    ) {
        items(filtered, key = { it.id }) { item ->
            LibraryItemCard(
                icon = Icons.Rounded.History,
                title = item.title,
                subtitle = item.url,
                trailingText = formatter.format(Date(item.visitedAt)),
                onClick = { onOpenUrl(item.url) },
                onDelete = { onDeleteHistoryItem(item.id) }
            )
        }
    }
}

@Composable
fun DownloadsScreen(
    downloads: List<DownloadEntity>,
    offlinePages: List<OfflinePageEntity>,
    onOpenDownload: (DownloadEntity) -> Unit,
    onDeleteDownload: (DownloadEntity) -> Unit,
    onOpenOfflinePage: (OfflinePageEntity) -> Unit,
    onDeleteOfflinePage: (OfflinePageEntity) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)
    var search by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Files, 1 = Offline Pages

    val filteredDownloads = remember(search, downloads) {
        if (search.isBlank()) downloads
        else downloads.filter {
            it.fileName.contains(search, true) || it.url.contains(search, true)
        }
    }
    val filteredOffline = remember(search, offlinePages) {
        if (search.isBlank()) offlinePages
        else offlinePages.filter {
            it.title.contains(search, true) || it.url.contains(search, true)
        }
    }
    val formatter = remember { SimpleDateFormat("HH:mm • dd/MM", Locale.getDefault()) }

    LibraryScaffold(
        title = stringResource(R.string.downloads_title),
        onBack = onDismiss,
        searchQuery = search,
        onSearchChange = { search = it },
        headerChips = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    label = { Text("Tệp đã tải (${downloads.size})") },
                    modifier = Modifier.testTag("downloads_files_chip")
                )
                FilterChip(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    label = { Text("Trang ngoại tuyến (${offlinePages.size})") },
                    modifier = Modifier.testTag("downloads_offline_chip")
                )
            }
        },
        actionButton = if (selectedTab == 0 && downloads.isNotEmpty()) {
            {
                TextButton(
                    onClick = onClearAll,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(
                        text = stringResource(R.string.clear_downloads),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        } else null,
        emptyIcon = if (selectedTab == 0) Icons.Rounded.FolderOpen else Icons.Rounded.DownloadForOffline,
        emptyTitle = if (selectedTab == 0) "Chưa có tệp tải xuống" else "Chưa có trang đọc ngoại tuyến",
        emptyTip = if (selectedTab == 0) {
            "Các tệp bạn tải về từ trình duyệt sẽ xuất hiện tại đây và có thể mở trực tiếp."
        } else {
            "Chọn \"Lưu offline\" trong menu ⋮ khi đang xem web để đọc lại mọi lúc."
        },
        isEmpty = if (selectedTab == 0) filteredDownloads.isEmpty() else filteredOffline.isEmpty()
    ) {
        if (selectedTab == 0) {
            items(filteredDownloads, key = { "dl_${it.id}" }) { item ->
                val sizeLabel = formatByteSize(item.fileSizeBytes)
                val statusAndSize = if (sizeLabel.isNotBlank()) "${item.status} • $sizeLabel" else item.status
                LibraryItemCard(
                    icon = Icons.Rounded.FolderOpen,
                    title = item.fileName,
                    subtitle = "$statusAndSize • ${item.url}",
                    trailingText = formatter.format(Date(item.createdAt)),
                    actionIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = { onOpenDownload(item) },
                    onDelete = { onDeleteDownload(item) }
                )
            }
        } else {
            items(filteredOffline, key = { "off_${it.id}" }) { page ->
                val sizeLabel = formatByteSize(page.fileSizeBytes)
                val dateLabel = formatter.format(Date(page.savedAt))
                LibraryItemCard(
                    icon = Icons.Rounded.DownloadForOffline,
                    title = page.title,
                    subtitle = page.url,
                    trailingText = if (sizeLabel.isNotBlank()) "$sizeLabel • $dateLabel" else dateLabel,
                    actionIcon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = { onOpenOfflinePage(page) },
                    onDelete = { onDeleteOfflinePage(page) }
                )
            }
        }
    }
}

@Composable
private fun LibraryScaffold(
    title: String,
    onBack: () -> Unit,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    emptyIcon: ImageVector,
    emptyTitle: String,
    emptyTip: String,
    isEmpty: Boolean,
    headerChips: (@Composable () -> Unit)? = null,
    actionButton: (@Composable () -> Unit)? = null,
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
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
                    onClick = onBack,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                actionButton?.invoke()
            }

            headerChips?.invoke()

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Tìm trong $title...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )

            if (isEmpty) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = emptyIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = emptyTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = emptyTip,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
private fun LibraryItemCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingText: String?,
    actionIcon: ImageVector? = null,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!trailingText.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = trailingText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            if (actionIcon != null) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = "Mở",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(18.dp)
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

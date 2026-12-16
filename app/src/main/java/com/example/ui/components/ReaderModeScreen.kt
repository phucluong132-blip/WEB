package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.browser.ReaderArticle
import com.example.browser.ReaderBlock
import com.example.browser.ReaderThemePreset
import com.example.ui.theme.ReaderDarkBg
import com.example.ui.theme.ReaderDarkFg
import com.example.ui.theme.ReaderLightBg
import com.example.ui.theme.ReaderLightFg
import com.example.ui.theme.ReaderSepiaBg
import com.example.ui.theme.ReaderSepiaFg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL

@Composable
fun ReaderModeScreen(
    article: ReaderArticle?,
    isLoading: Boolean,
    fontSizeSp: Int,
    themePreset: ReaderThemePreset,
    onAdjustFontSize: (Int) -> Unit,
    onSelectTheme: (ReaderThemePreset) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onDismiss)

    val (bgColor, fgColor) = when (themePreset) {
        ReaderThemePreset.LIGHT -> ReaderLightBg to ReaderLightFg
        ReaderThemePreset.SEPIA -> ReaderSepiaBg to ReaderSepiaFg
        ReaderThemePreset.DARK -> ReaderDarkBg to ReaderDarkFg
    }

    Surface(
        color = bgColor,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reader_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            tint = fgColor
                        )
                    }
                    Text(
                        text = "Chế độ đọc",
                        style = MaterialTheme.typography.titleMedium,
                        color = fgColor
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReaderColorChip(
                        color = ReaderLightBg,
                        selected = themePreset == ReaderThemePreset.LIGHT,
                        fgBorder = fgColor,
                        onClick = { onSelectTheme(ReaderThemePreset.LIGHT) },
                        testTag = "reader_theme_light"
                    )
                    ReaderColorChip(
                        color = ReaderSepiaBg,
                        selected = themePreset == ReaderThemePreset.SEPIA,
                        fgBorder = fgColor,
                        onClick = { onSelectTheme(ReaderThemePreset.SEPIA) },
                        testTag = "reader_theme_sepia"
                    )
                    ReaderColorChip(
                        color = ReaderDarkBg,
                        selected = themePreset == ReaderThemePreset.DARK,
                        fgBorder = fgColor,
                        onClick = { onSelectTheme(ReaderThemePreset.DARK) },
                        testTag = "reader_theme_dark"
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    IconButton(
                        onClick = { onAdjustFontSize(-2) },
                        enabled = fontSizeSp > 14,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reader_font_down")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Remove,
                            contentDescription = "Giảm cỡ chữ",
                            tint = fgColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "${fontSizeSp}",
                        style = MaterialTheme.typography.labelLarge,
                        color = fgColor
                    )
                    IconButton(
                        onClick = { onAdjustFontSize(2) },
                        enabled = fontSizeSp < 28,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("reader_font_up")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Tăng cỡ chữ",
                            tint = fgColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = fgColor.copy(alpha = 0.14f))

            if (isLoading) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (article == null || article.blocks.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Trang này không có đủ nội dung bài viết để hiển thị ở chế độ đọc.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = fgColor.copy(alpha = 0.78f)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 700.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "reader_header") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = article.title,
                                fontSize = (fontSizeSp + 7).sp,
                                lineHeight = (fontSizeSp + 14).sp,
                                fontWeight = FontWeight.Bold,
                                color = fgColor
                            )
                            if (article.byline.isNotBlank()) {
                                Text(
                                    text = article.byline,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fgColor.copy(alpha = 0.68f)
                                )
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(top = 6.dp),
                                color = fgColor.copy(alpha = 0.12f)
                            )
                        }
                    }

                    itemsIndexed(
                        items = article.blocks,
                        key = { index, _ -> "reader_block_$index" }
                    ) { _, block ->
                        when (block) {
                            is ReaderBlock.Paragraph -> {
                                val isHeading = block.text.startsWith("## ")
                                val cleanText = if (isHeading) block.text.removePrefix("## ") else block.text
                                Text(
                                    text = cleanText,
                                    fontSize = if (isHeading) (fontSizeSp + 3).sp else fontSizeSp.sp,
                                    lineHeight = if (isHeading) (fontSizeSp + 10).sp else (fontSizeSp * 1.55f).sp,
                                    fontWeight = if (isHeading) FontWeight.SemiBold else FontWeight.Normal,
                                    color = fgColor
                                )
                            }

                            is ReaderBlock.ImageItem -> {
                                ReaderArticleImage(
                                    imageUrl = block.url,
                                    caption = block.caption,
                                    fgColor = fgColor
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderArticleImage(
    imageUrl: String,
    caption: String,
    fgColor: Color
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = imageUrl) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val conn = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 5000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
                }
                try {
                    if (conn.responseCode in 200..299) {
                        val maxBytes = 5 * 1024 * 1024
                        val bytes = conn.inputStream.use { stream ->
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(8192)
                            var total = 0
                            while (true) {
                                val read = stream.read(buf)
                                if (read <= 0) break
                                total += read
                                if (total > maxBytes) return@use null
                                out.write(buf, 0, read)
                            }
                            out.toByteArray()
                        } ?: return@runCatching null

                        val boundsOpts = BitmapFactory.Options().apply {
                            inJustDecodeBounds = true
                        }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
                        if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) {
                            return@runCatching null
                        }
                        val maxEdge = 1080
                        var sampleSize = 1
                        while (boundsOpts.outWidth / sampleSize > maxEdge ||
                            boundsOpts.outHeight / sampleSize > maxEdge
                        ) {
                            sampleSize *= 2
                        }
                        val decodeOpts = BitmapFactory.Options().apply {
                            inSampleSize = sampleSize
                        }
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                    } else null
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
        }
    }

    val loaded = bitmap
    if (loaded != null) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Image(
                bitmap = loaded.asImageBitmap(),
                contentDescription = caption.ifBlank { "Hình ảnh bài viết" },
                contentScale = ContentScale.FillWidth,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelMedium,
                    color = fgColor.copy(alpha = 0.68f)
                )
            }
        }
    }
}

@Composable
private fun ReaderColorChip(
    color: Color,
    selected: Boolean,
    fgBorder: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else fgBorder.copy(alpha = 0.35f),
                    shape = CircleShape
                )
        )
    }
}

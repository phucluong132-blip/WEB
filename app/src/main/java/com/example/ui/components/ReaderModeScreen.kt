package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.TextDecrease
import androidx.compose.material.icons.rounded.TextIncrease
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.browser.ReaderArticle
import com.example.data.local.ReaderThemePreset
import com.example.ui.theme.PlusJakartaSansFamily
import com.example.ui.theme.ReaderDarkBg
import com.example.ui.theme.ReaderDarkFg
import com.example.ui.theme.ReaderLightBg
import com.example.ui.theme.ReaderLightFg
import com.example.ui.theme.ReaderSepiaBg
import com.example.ui.theme.ReaderSepiaFg
import com.example.ui.theme.SpaceGroteskFamily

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
    val secondaryColor = fgColor.copy(alpha = 0.68f)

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
            // Top Controls Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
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
                        text = stringResource(R.string.reader_mode),
                        style = MaterialTheme.typography.titleMedium,
                        color = fgColor
                    )
                }

                // Font Size + Theme Switcher
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = { onAdjustFontSize(-2) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TextDecrease,
                            contentDescription = "Giảm cỡ chữ",
                            tint = fgColor
                        )
                    }
                    IconButton(
                        onClick = { onAdjustFontSize(2) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TextIncrease,
                            contentDescription = "Tăng cỡ chữ",
                            tint = fgColor
                        )
                    }

                    ReaderThemeDot(
                        color = ReaderLightBg,
                        selected = themePreset == ReaderThemePreset.LIGHT,
                        borderColor = fgColor,
                        onClick = { onSelectTheme(ReaderThemePreset.LIGHT) }
                    )
                    ReaderThemeDot(
                        color = ReaderSepiaBg,
                        selected = themePreset == ReaderThemePreset.SEPIA,
                        borderColor = fgColor,
                        onClick = { onSelectTheme(ReaderThemePreset.SEPIA) }
                    )
                    ReaderThemeDot(
                        color = ReaderDarkBg,
                        selected = themePreset == ReaderThemePreset.DARK,
                        borderColor = fgColor,
                        onClick = { onSelectTheme(ReaderThemePreset.DARK) }
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
            }

            HorizontalDivider(color = fgColor.copy(alpha = 0.12f))

            if (isLoading) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Đang tối ưu nội dung bài viết...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = secondaryColor
                        )
                    }
                }
            } else if (article == null || article.paragraphs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Không trích xuất được bài viết dài trên trang này. Hãy thử lại khi trang tải xong hoàn toàn.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = secondaryColor
                    )
                }
            } else {
                val readMinutes = (article.wordCount / 200).coerceAtLeast(1)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .widthIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 22.dp)
                ) {
                    Text(
                        text = article.title,
                        fontFamily = SpaceGroteskFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = (fontSizeSp + 8).sp,
                        lineHeight = (fontSizeSp + 15).sp,
                        color = fgColor
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    val meta = buildString {
                        if (article.byline.isNotBlank()) append("${article.byline} • ")
                        append("Khoảng $readMinutes phút đọc")
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelLarge,
                        color = secondaryColor
                    )

                    Spacer(modifier = Modifier.height(18.dp))
                    HorizontalDivider(color = fgColor.copy(alpha = 0.12f))
                    Spacer(modifier = Modifier.height(18.dp))

                    article.paragraphs.forEach { block ->
                        when {
                            block.startsWith("## ") -> {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = block.removePrefix("## "),
                                    fontFamily = SpaceGroteskFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = (fontSizeSp + 3).sp,
                                    lineHeight = (fontSizeSp + 10).sp,
                                    color = fgColor
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                            }
                            block.startsWith("> ") -> {
                                Surface(
                                    color = fgColor.copy(alpha = 0.06f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 6.dp)
                                ) {
                                    Text(
                                        text = block.removePrefix("> "),
                                        fontFamily = PlusJakartaSansFamily,
                                        fontStyle = FontStyle.Italic,
                                        fontSize = fontSizeSp.sp,
                                        lineHeight = (fontSizeSp * 1.55f).sp,
                                        color = secondaryColor,
                                        modifier = Modifier.padding(14.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            else -> {
                                Text(
                                    text = block,
                                    fontFamily = PlusJakartaSansFamily,
                                    fontSize = fontSizeSp.sp,
                                    lineHeight = (fontSizeSp * 1.6f).sp,
                                    color = fgColor
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ReaderThemeDot(
    color: Color,
    selected: Boolean,
    borderColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(color)
                .border(
                    width = if (selected) 2.5.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else borderColor.copy(alpha = 0.35f),
                    shape = CircleShape
                )
        )
    }
}

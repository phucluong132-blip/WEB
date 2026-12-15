package com.example.ui.theme

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class VeloWidthTier {
    COMPACT_NARROW,
    COMPACT_STANDARD,
    MEDIUM,
    EXPANDED
}

@Immutable
data class VeloResponsiveMetrics(
    val widthTier: VeloWidthTier = VeloWidthTier.COMPACT_STANDARD,
    val isShortHeight: Boolean = false,
    val screenHorizontalPadding: Dp = 16.dp,
    val speedDialColumns: Int = 4,
    val speedDialTileSize: Dp = 60.dp,
    val speedDialCornerRadius: Dp = 22.dp,
    val speedDialSpacing: Dp = 12.dp,
    val homeBrandTopPadding: Dp = 26.dp,
    val homeBrandBottomPadding: Dp = 20.dp,
    val homeBrandFontSize: TextUnit = 42.sp,
    val bottomDockHorizontalPadding: Dp = 14.dp,
    val bottomDockVerticalPadding: Dp = 10.dp,
    val omniboxPillHeight: Dp = 50.dp,
    val omniboxTextSize: TextUnit = 15.sp,
    val menuGridColumns: Int = 3,
    val homeBottomClearance: Dp = 110.dp,
    val maxSheetWidth: Dp = 680.dp,
    val showFullTabStrip: Boolean = false,
    val shelfHeight: Dp = 58.dp
)

val LocalVeloResponsive = compositionLocalOf { VeloResponsiveMetrics() }

fun computeResponsiveMetrics(maxWidth: Dp, maxHeight: Dp): VeloResponsiveMetrics {
    val widthTier = when {
        maxWidth < 360.dp -> VeloWidthTier.COMPACT_NARROW
        maxWidth < 430.dp -> VeloWidthTier.COMPACT_STANDARD
        maxWidth < 600.dp -> VeloWidthTier.MEDIUM
        else -> VeloWidthTier.EXPANDED
    }
    val isShort = maxHeight < 660.dp

    return when (widthTier) {
        VeloWidthTier.COMPACT_NARROW -> VeloResponsiveMetrics(
            widthTier = widthTier,
            isShortHeight = isShort,
            screenHorizontalPadding = 12.dp,
            speedDialColumns = if (maxWidth < 330.dp) 3 else 4,
            speedDialTileSize = 52.dp,
            speedDialCornerRadius = 18.dp,
            speedDialSpacing = 8.dp,
            homeBrandTopPadding = if (isShort) 10.dp else 18.dp,
            homeBrandBottomPadding = if (isShort) 10.dp else 16.dp,
            homeBrandFontSize = if (isShort) 32.sp else 36.sp,
            bottomDockHorizontalPadding = 10.dp,
            bottomDockVerticalPadding = 8.dp,
            omniboxPillHeight = 44.dp,
            omniboxTextSize = 14.sp,
            menuGridColumns = 3,
            homeBottomClearance = 104.dp,
            maxSheetWidth = 560.dp,
            showFullTabStrip = false,
            shelfHeight = 54.dp
        )

        VeloWidthTier.COMPACT_STANDARD -> VeloResponsiveMetrics(
            widthTier = widthTier,
            isShortHeight = isShort,
            screenHorizontalPadding = 16.dp,
            speedDialColumns = 4,
            speedDialTileSize = if (isShort) 54.dp else 60.dp,
            speedDialCornerRadius = 21.dp,
            speedDialSpacing = 12.dp,
            homeBrandTopPadding = if (isShort) 12.dp else 24.dp,
            homeBrandBottomPadding = if (isShort) 12.dp else 18.dp,
            homeBrandFontSize = if (isShort) 36.sp else 42.sp,
            bottomDockHorizontalPadding = 14.dp,
            bottomDockVerticalPadding = 10.dp,
            omniboxPillHeight = 45.dp,
            omniboxTextSize = 15.sp,
            menuGridColumns = if (maxWidth >= 400.dp) 4 else 3,
            homeBottomClearance = 110.dp,
            maxSheetWidth = 600.dp,
            showFullTabStrip = false,
            shelfHeight = 58.dp
        )

        VeloWidthTier.MEDIUM -> VeloResponsiveMetrics(
            widthTier = widthTier,
            isShortHeight = isShort,
            screenHorizontalPadding = 22.dp,
            speedDialColumns = 4,
            speedDialTileSize = 64.dp,
            speedDialCornerRadius = 22.dp,
            speedDialSpacing = 16.dp,
            homeBrandTopPadding = if (isShort) 14.dp else 30.dp,
            homeBrandBottomPadding = if (isShort) 14.dp else 22.dp,
            homeBrandFontSize = 46.sp,
            bottomDockHorizontalPadding = 18.dp,
            bottomDockVerticalPadding = 12.dp,
            omniboxPillHeight = 46.dp,
            omniboxTextSize = 16.sp,
            menuGridColumns = 4,
            homeBottomClearance = 114.dp,
            maxSheetWidth = 640.dp,
            showFullTabStrip = true,
            shelfHeight = 60.dp
        )

        VeloWidthTier.EXPANDED -> VeloResponsiveMetrics(
            widthTier = widthTier,
            isShortHeight = isShort,
            screenHorizontalPadding = 28.dp,
            speedDialColumns = 5,
            speedDialTileSize = 66.dp,
            speedDialCornerRadius = 22.dp,
            speedDialSpacing = 18.dp,
            homeBrandTopPadding = if (isShort) 16.dp else 34.dp,
            homeBrandBottomPadding = if (isShort) 16.dp else 24.dp,
            homeBrandFontSize = 48.sp,
            bottomDockHorizontalPadding = 24.dp,
            bottomDockVerticalPadding = 14.dp,
            omniboxPillHeight = 46.dp,
            omniboxTextSize = 16.sp,
            menuGridColumns = 4,
            homeBottomClearance = 116.dp,
            maxSheetWidth = 720.dp,
            showFullTabStrip = true,
            shelfHeight = 62.dp
        )
    }
}

@Composable
fun ProvideVeloResponsiveMetrics(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val metrics = computeResponsiveMetrics(maxWidth = maxWidth, maxHeight = maxHeight)
        CompositionLocalProvider(LocalVeloResponsive provides metrics) {
            content()
        }
    }
}

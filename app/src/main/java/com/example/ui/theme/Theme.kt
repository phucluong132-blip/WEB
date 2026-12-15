package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = VeloDarkPrimary,
    onPrimary = VeloDarkOnPrimary,
    primaryContainer = VeloDarkPrimaryContainer,
    onPrimaryContainer = VeloDarkOnPrimaryContainer,
    secondary = VeloDarkSecondary,
    onSecondary = VeloDarkOnSecondary,
    secondaryContainer = VeloDarkSecondaryContainer,
    onSecondaryContainer = VeloDarkOnSecondaryContainer,
    tertiary = VeloDarkTertiary,
    background = VeloDarkBackground,
    surface = VeloDarkSurface,
    surfaceVariant = VeloDarkSurfaceVariant,
    surfaceContainerLowest = VeloDarkBackground,
    surfaceContainerLow = VeloDarkSurface,
    surfaceContainer = VeloDarkSurface,
    surfaceContainerHigh = VeloDarkSurfaceVariant,
    surfaceContainerHighest = VeloDarkSurfaceVariant,
    onBackground = VeloDarkOnSurface,
    onSurface = VeloDarkOnSurface,
    onSurfaceVariant = VeloDarkOnSurfaceVariant,
    outline = VeloDarkOutline
)

private val LightColorScheme = lightColorScheme(
    primary = VeloLightPrimary,
    onPrimary = VeloLightOnPrimary,
    primaryContainer = VeloLightPrimaryContainer,
    onPrimaryContainer = VeloLightOnPrimaryContainer,
    secondary = VeloLightSecondary,
    onSecondary = VeloLightOnSecondary,
    secondaryContainer = VeloLightSecondaryContainer,
    onSecondaryContainer = VeloLightOnSecondaryContainer,
    tertiary = VeloLightTertiary,
    background = VeloLightBackground,
    surface = VeloLightSurface,
    surfaceVariant = VeloLightSurfaceVariant,
    surfaceContainerLowest = VeloLightSurface,
    surfaceContainerLow = VeloLightBackground,
    surfaceContainer = VeloLightSurface,
    surfaceContainerHigh = VeloLightSurfaceVariant,
    surfaceContainerHighest = VeloLightSurfaceVariant,
    onBackground = VeloLightOnSurface,
    onSurface = VeloLightOnSurface,
    onSurfaceVariant = VeloLightOnSurfaceVariant,
    outline = VeloLightOutline
)

private val IncognitoColorScheme = darkColorScheme(
    primary = IncognitoPrimary,
    onPrimary = IncognitoOnPrimary,
    primaryContainer = IncognitoPrimaryContainer,
    onPrimaryContainer = IncognitoOnPrimaryContainer,
    secondary = IncognitoPrimary,
    onSecondary = IncognitoOnPrimary,
    secondaryContainer = IncognitoSurfaceVariant,
    onSecondaryContainer = IncognitoOnSurface,
    tertiary = IncognitoPrimary,
    background = IncognitoBackground,
    surface = IncognitoSurface,
    surfaceVariant = IncognitoSurfaceVariant,
    surfaceContainerLowest = IncognitoBackground,
    surfaceContainerLow = IncognitoSurface,
    surfaceContainer = IncognitoSurface,
    surfaceContainerHigh = IncognitoSurfaceVariant,
    surfaceContainerHighest = IncognitoSurfaceVariant,
    onBackground = IncognitoOnSurface,
    onSurface = IncognitoOnSurface,
    onSurfaceVariant = IncognitoOnSurfaceVariant,
    outline = IncognitoOutline
)

val VeloShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

enum class ChromeOsThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Composable
fun VeloBrowserTheme(
    isIncognito: Boolean = false,
    themeMode: ChromeOsThemeMode = ChromeOsThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themeMode) {
        ChromeOsThemeMode.SYSTEM -> systemDark
        ChromeOsThemeMode.LIGHT -> false
        ChromeOsThemeMode.DARK -> true
    }
    val colorScheme = when {
        isIncognito -> IncognitoColorScheme
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) {
                val dyn = dynamicDarkColorScheme(context)
                DarkColorScheme.copy(
                    primary = dyn.primary,
                    onPrimary = dyn.onPrimary,
                    primaryContainer = dyn.primaryContainer,
                    onPrimaryContainer = dyn.onPrimaryContainer,
                    tertiary = dyn.tertiary
                )
            } else {
                val dyn = dynamicLightColorScheme(context)
                LightColorScheme.copy(
                    primary = dyn.primary,
                    onPrimary = dyn.onPrimary,
                    primaryContainer = dyn.primaryContainer,
                    onPrimaryContainer = dyn.onPrimaryContainer,
                    tertiary = dyn.tertiary
                )
            }
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = VeloTypography,
        shapes = VeloShapes,
        content = content
    )
}

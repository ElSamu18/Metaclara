package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class MetaClaraExtendedColors(
    val cardBorder: Color,
    val surfaceElevated: Color,
    val emeraldSoft: Color,
    val amberSoft: Color,
    val coralSoft: Color,
    val textSecondary: Color,
    val isDark: Boolean
)

val LocalExtendedColors = staticCompositionLocalOf {
    MetaClaraExtendedColors(
        cardBorder = DarkBorder,
        surfaceElevated = DarkSurfaceElevated,
        emeraldSoft = EmeraldSoftDark,
        amberSoft = AmberSoftDark,
        coralSoft = CoralSoftDark,
        textSecondary = DarkTextSecondary,
        isDark = true
    )
}

private val MetaClaraDarkScheme = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF042218),
    primaryContainer = EmeraldSoftDark,
    onPrimaryContainer = EmeraldPrimary,
    secondary = AmberAlert,
    onSecondary = Color(0xFF281800),
    secondaryContainer = AmberSoftDark,
    onSecondaryContainer = AmberAlert,
    tertiary = SkyInfo,
    onTertiary = Color(0xFF06202C),
    error = CoralDanger,
    onError = Color(0xFFFFFFFF),
    errorContainer = CoralSoftDark,
    onErrorContainer = CoralDanger,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkBorder
)

private val MetaClaraLightScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = EmeraldSoftLight,
    onPrimaryContainer = EmeraldDark,
    secondary = AmberAlert,
    onSecondary = Color(0xFF281800),
    secondaryContainer = AmberSoftLight,
    onSecondaryContainer = Color(0xFF92400E),
    tertiary = SkyInfo,
    onTertiary = Color(0xFFFFFFFF),
    error = CoralDanger,
    onError = Color(0xFFFFFFFF),
    errorContainer = CoralSoftLight,
    onErrorContainer = Color(0xFFBE123C),
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightTextSecondary,
    outline = LightBorder
)

val MetaClaraShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MetaClaraTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MetaClaraDarkScheme else MetaClaraLightScheme
    val extendedColors = if (darkTheme) {
        MetaClaraExtendedColors(
            cardBorder = DarkBorder,
            surfaceElevated = DarkSurfaceElevated,
            emeraldSoft = EmeraldSoftDark,
            amberSoft = AmberSoftDark,
            coralSoft = CoralSoftDark,
            textSecondary = DarkTextSecondary,
            isDark = true
        )
    } else {
        MetaClaraExtendedColors(
            cardBorder = LightBorder,
            surfaceElevated = LightSurfaceElevated,
            emeraldSoft = EmeraldSoftLight,
            amberSoft = AmberSoftLight,
            coralSoft = CoralSoftLight,
            textSecondary = LightTextSecondary,
            isDark = false
        )
    }

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MetaClaraTypography,
            shapes = MetaClaraShapes,
            content = content
        )
    }
}

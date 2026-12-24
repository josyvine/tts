package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
data class StudioExtendedColors(
    val border: Color,
    val muted: Color,
    val primarySoft: Color,
    val successBg: Color,
    val successText: Color,
    val successDot: Color,
    val danger: Color,
    val dangerSoft: Color,
    val dangerBorder: Color,
    val infoBg: Color,
    val infoBorder: Color,
    val infoText: Color,
    val customBadgeBg: Color,
    val customBadgeText: Color,
    val chipBg: Color,
    val chipBorder: Color,
    val outputStart: Color,
    val outputEnd: Color,
    val blockBg: Color,
    val isDark: Boolean
)

val LightExtendedColors = StudioExtendedColors(
    border = StudioBorder,
    muted = StudioMuted,
    primarySoft = StudioPrimarySoft,
    successBg = StudioSuccessBg,
    successText = StudioSuccessText,
    successDot = StudioSuccessDot,
    danger = StudioDanger,
    dangerSoft = StudioDangerSoft,
    dangerBorder = StudioDangerBorder,
    infoBg = StudioInfoBg,
    infoBorder = StudioInfoBorder,
    infoText = StudioInfoText,
    customBadgeBg = StudioCustomBadgeBg,
    customBadgeText = StudioCustomBadgeText,
    chipBg = StudioChipBg,
    chipBorder = StudioChipBorder,
    outputStart = StudioOutputStart,
    outputEnd = StudioOutputEnd,
    blockBg = StudioBlockBg,
    isDark = false
)

val DarkExtendedColors = StudioExtendedColors(
    border = StudioDarkBorder,
    muted = StudioDarkMuted,
    primarySoft = StudioDarkPrimarySoft,
    successBg = StudioDarkSuccessBg,
    successText = StudioDarkSuccessText,
    successDot = Color(0xFF4ADE80),
    danger = StudioDarkDanger,
    dangerSoft = StudioDarkDangerSoft,
    dangerBorder = StudioDarkDangerBorder,
    infoBg = StudioDarkInfoBg,
    infoBorder = StudioDarkInfoBorder,
    infoText = StudioDarkInfoText,
    customBadgeBg = StudioDarkCustomBadgeBg,
    customBadgeText = StudioDarkCustomBadgeText,
    chipBg = Color(0xFF172554),
    chipBorder = Color(0xFF1E40AF),
    outputStart = StudioDarkOutputStart,
    outputEnd = StudioDarkOutputEnd,
    blockBg = Color(0xFF0F172A),
    isDark = true
)

val LocalStudioColors = staticCompositionLocalOf { LightExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = StudioDarkPrimary,
    onPrimary = Color(0xFF0B1120),
    primaryContainer = StudioDarkPrimarySoft,
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF042F2E),
    background = StudioDarkBackground,
    onBackground = StudioDarkText,
    surface = StudioDarkSurface,
    onSurface = StudioDarkText,
    surfaceVariant = StudioDarkSurfaceVariant,
    onSurfaceVariant = StudioDarkMuted,
    outline = StudioDarkBorder,
    outlineVariant = Color(0xFF1E293B),
    error = StudioDarkDanger,
    errorContainer = StudioDarkDangerSoft,
    onErrorContainer = StudioDarkDanger
)

private val LightColorScheme = lightColorScheme(
    primary = StudioPrimary,
    onPrimary = StudioOnPrimary,
    primaryContainer = StudioPrimarySoft,
    onPrimaryContainer = StudioPrimaryDark,
    secondary = StudioCustomBadgeText,
    onSecondary = Color.White,
    background = StudioBackground,
    onBackground = StudioText,
    surface = StudioSurface,
    onSurface = StudioText,
    surfaceVariant = StudioSurfaceVariant,
    onSurfaceVariant = StudioMuted,
    outline = StudioBorder,
    outlineVariant = StudioBorder,
    error = StudioDanger,
    errorContainer = StudioDangerSoft,
    onErrorContainer = StudioDanger
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp),
    extraLarge = RoundedCornerShape(18.dp)
)

object StudioTheme {
    val colors: StudioExtendedColors
        @Composable get() = LocalStudioColors.current
}

@Composable
fun TtsStudioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalStudioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = StudioShapes,
            content = content
        )
    }
}

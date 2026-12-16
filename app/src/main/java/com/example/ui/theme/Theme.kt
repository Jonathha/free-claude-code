package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class FccSemanticColors(
    val bg: Color,
    val panel: Color,
    val panelStrong: Color,
    val card: Color,
    val input: Color,
    val textStrong: Color,
    val muted: Color,
    val line: Color,
    val lineStrong: Color,
    val accent: Color,
    val accentMuted: Color,
    val warn: Color,
    val warnBg: Color,
    val error: Color,
    val errorBg: Color,
    val info: Color,
    val infoBg: Color,
    val orange: Color,
    val isDark: Boolean,
)

private val DarkFccColors = FccSemanticColors(
    bg = FccDarkBg,
    panel = FccDarkPanel,
    panelStrong = FccDarkPanelStrong,
    card = FccDarkCard,
    input = FccDarkInput,
    textStrong = FccDarkTextStrong,
    muted = FccDarkMuted,
    line = FccDarkLine,
    lineStrong = FccDarkLineStrong,
    accent = FccAccent,
    accentMuted = FccAccentMuted,
    warn = FccWarn,
    warnBg = FccWarnBg,
    error = FccError,
    errorBg = FccErrorBg,
    info = FccInfo,
    infoBg = FccInfoBg,
    orange = FccBrandOrange,
    isDark = true,
)

private val LightFccColors = FccSemanticColors(
    bg = FccLightBg,
    panel = FccLightPanel,
    panelStrong = FccLightPanelStrong,
    card = FccLightCard,
    input = FccLightInput,
    textStrong = FccLightTextStrong,
    muted = FccLightMuted,
    line = FccLightLine,
    lineStrong = FccLightLineStrong,
    accent = FccAccentDark,
    accentMuted = FccAccentMuted,
    warn = Color(0xFFD97706),
    warnBg = Color(0x1AD97706),
    error = Color(0xFFDC2626),
    errorBg = Color(0x1ADC2626),
    info = Color(0xFF2563EB),
    infoBg = Color(0x1A2563EB),
    orange = Color(0xFFEA580C),
    isDark = false,
)

val LocalFccColors = staticCompositionLocalOf { DarkFccColors }

private val DarkColorScheme = darkColorScheme(
    primary = FccAccent,
    onPrimary = Color(0xFF042F1E),
    primaryContainer = Color(0xFF064E3B),
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = FccBrandOrange,
    onSecondary = Color(0xFF2D1200),
    tertiary = FccInfo,
    background = FccDarkBg,
    onBackground = FccDarkText,
    surface = FccDarkPanel,
    onSurface = FccDarkText,
    surfaceVariant = FccDarkPanelStrong,
    onSurfaceVariant = FccDarkMuted,
    outline = FccDarkLineStrong,
    outlineVariant = FccDarkLine,
    error = FccError,
    onError = Color.White,
)

private val LightColorScheme = lightColorScheme(
    primary = FccAccentDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = Color(0xFFEA580C),
    onSecondary = Color.White,
    tertiary = Color(0xFF2563EB),
    background = FccLightBg,
    onBackground = FccLightText,
    surface = FccLightPanel,
    onSurface = FccLightText,
    surfaceVariant = FccLightPanelStrong,
    onSurfaceVariant = FccLightMuted,
    outline = FccLightLineStrong,
    outlineVariant = FccLightLine,
    error = Color(0xFFDC2626),
    onError = Color.White,
)

@Composable
fun FccTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semantic = if (darkTheme) DarkFccColors else LightFccColors

    CompositionLocalProvider(LocalFccColors provides semantic) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}

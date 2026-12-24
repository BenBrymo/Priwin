package com.predictengines.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import com.predictengines.app.BuildConfig

private val PredictEnginesColorScheme = darkColorScheme(
    primary = IndigoPrimary,
    onPrimary = OnAccent,
    secondary = VioletAccent,
    onSecondary = OnAccent,
    background = DeepSpace,
    onBackground = TextPrimary,
    surface = MidnightSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardSurface,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
    error = LossRed
)

/**
 * Priwin Picks colour schemes. Besides the main roles they fill in the "surface container" roles, so dialogs,
 * menus, sheets and text fields use the app's own Ice Violet neutrals instead of Material's default tints.
 * Built each time (not once) so a switch between dark and light is picked up straight away.
 */
private fun liteScheme(light: Boolean): ColorScheme = if (light) lightColorScheme(
    primary = IndigoPrimary, onPrimary = OnAccent,
    secondary = VioletAccent, onSecondary = Color.White,
    background = DeepSpace, onBackground = TextPrimary,
    surface = MidnightSurface, onSurface = TextPrimary,
    surfaceVariant = CardSurfaceAlt, onSurfaceVariant = TextSecondary,
    secondaryContainer = CardSurfaceAlt, onSecondaryContainer = TextPrimary,
    outline = OutlineSubtle, outlineVariant = OutlineSubtle, error = LossRed,
    primaryContainer = Color(0xFFE4E0F2), onPrimaryContainer = Color(0xFF30264E), inversePrimary = Color(0xFFC1B4F4),
    // white first, then pale lavender steps for grouping
    surfaceDim = Color(0xFFDEDAEC), surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFBFAFE),
    surfaceContainer = Color(0xFFF7F6FD), surfaceContainerHigh = Color(0xFFF4F2FC), surfaceContainerHighest = Color(0xFFECE9F8)
) else darkColorScheme(
    primary = IndigoPrimary, onPrimary = OnAccent,
    secondary = VioletAccent, onSecondary = OnAccent,
    background = DeepSpace, onBackground = TextPrimary,
    surface = MidnightSurface, onSurface = TextPrimary,
    surfaceVariant = CardSurface, onSurfaceVariant = TextSecondary,
    secondaryContainer = CardSurfaceAlt, onSecondaryContainer = TextPrimary,
    outline = OutlineSubtle, outlineVariant = OutlineSubtle, error = LossRed,
    primaryContainer = Color(0xFF30264E), onPrimaryContainer = Color(0xFFF3F1FB), inversePrimary = Color(0xFF57458B),
    // deep ink, then layered steps up to the raised violet
    surfaceDim = Color(0xFF171426), surfaceBright = Color(0xFF3A3159),
    surfaceContainerLowest = Color(0xFF171426), surfaceContainerLow = Color(0xFF1C1830),
    surfaceContainer = Color(0xFF211C38), surfaceContainerHigh = Color(0xFF292247), surfaceContainerHighest = Color(0xFF30264E)
)

/** Priwin is dark-only and keeps its own scheme exactly as it was; Priwin Picks can also be light (Settings > Appearance). */
@Composable
fun PredictEnginesTheme(content: @Composable () -> Unit) {
    val sysDark = isSystemInDarkTheme()
    SideEffect { ThemeMode.systemDark = sysDark }
    val scheme = if (BuildConfig.LITE) liteScheme(ThemeMode.isLight) else PredictEnginesColorScheme
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
}

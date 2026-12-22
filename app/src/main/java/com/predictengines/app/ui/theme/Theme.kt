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
 * menus, sheets and text fields use the app's own greys instead of Material's default purple-tinted ones.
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
    // light to deep: white, the page grey, then three steps down to the secondary surface and a little beyond
    surfaceDim = Color(0xFFDDE1DA), surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFF7F8FA),
    surfaceContainer = Color(0xFFF2F4F1), surfaceContainerHigh = Color(0xFFEEF1EC), surfaceContainerHighest = Color(0xFFE6EAE3)
) else darkColorScheme(
    primary = IndigoPrimary, onPrimary = OnAccent,
    secondary = VioletAccent, onSecondary = OnAccent,
    background = DeepSpace, onBackground = TextPrimary,
    surface = MidnightSurface, onSurface = TextPrimary,
    surfaceVariant = CardSurface, onSurfaceVariant = TextSecondary,
    secondaryContainer = CardSurfaceAlt, onSecondaryContainer = TextPrimary,
    outline = OutlineSubtle, outlineVariant = OutlineSubtle, error = LossRed,
    surfaceDim = Color(0xFF0A0A0A), surfaceBright = Color(0xFF2E2E2E),
    surfaceContainerLowest = Color(0xFF0A0A0A), surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF1A1A1A), surfaceContainerHigh = Color(0xFF242424), surfaceContainerHighest = Color(0xFF2E2E2E)
)

/** Priwin is dark-only and keeps its own scheme exactly as it was; Priwin Picks can also be light (Settings > Appearance). */
@Composable
fun PredictEnginesTheme(content: @Composable () -> Unit) {
    val sysDark = isSystemInDarkTheme()
    SideEffect { ThemeMode.systemDark = sysDark }
    val scheme = if (BuildConfig.LITE) liteScheme(ThemeMode.isLight) else PredictEnginesColorScheme
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
}

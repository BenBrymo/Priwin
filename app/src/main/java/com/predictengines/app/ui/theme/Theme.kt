package com.predictengines.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect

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

/** Priwin is dark-only; Priwin Picks can also be light (Settings > Appearance). The colours themselves follow [ThemeMode]. */
@Composable
fun PredictEnginesTheme(content: @Composable () -> Unit) {
    val sysDark = isSystemInDarkTheme()
    SideEffect { ThemeMode.systemDark = sysDark }
    val scheme = if (ThemeMode.isLight) lightColorScheme(
        primary = IndigoPrimary, onPrimary = androidx.compose.ui.graphics.Color.White,
        secondary = VioletAccent, onSecondary = androidx.compose.ui.graphics.Color.White,
        background = DeepSpace, onBackground = TextPrimary,
        surface = MidnightSurface, onSurface = TextPrimary,
        surfaceVariant = CardSurfaceAlt, onSurfaceVariant = TextSecondary,
        outline = OutlineSubtle, error = LossRed
    ) else PredictEnginesColorScheme
    MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
}

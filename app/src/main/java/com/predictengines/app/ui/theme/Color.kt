package com.predictengines.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.predictengines.app.BuildConfig

// Base surfaces
val DeepSpace: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFF7F8FA) else Color(0xFF0A0A0A)) else Color(0xFF0B0E1A)
val MidnightSurface: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFFFFFFF) else Color(0xFF121212)) else Color(0xFF141830)
val CardSurface: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFFFFFFF) else Color(0xFF1A1A1A)) else Color(0xFF1B2040)
val CardSurfaceAlt: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFEEF1EC) else Color(0xFF242424)) else Color(0xFF20264A)
val OutlineSubtle: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFD9DED6) else Color(0xFF2E2E2E)) else Color(0xFF2E3560)

// Brand
val IndigoPrimary: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF159B50) else Color(0xFF1ED760)) else Color(0xFF6366F1)
val IndigoPrimaryDim: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF0B7D37) else Color(0xFF1AA34A)) else Color(0xFF4F46E5)
val VioletAccent: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF0B8A3C) else Color(0xFF1DB954)) else Color(0xFF8B5CF6)

// Engine accent colors
val BrymoAccent = Color(0xFFFF9F45) // warm amber - heuristic/tag engine
val PoissonAccent = Color(0xFF22D3A5) // teal/green - statistical engine
val StatsAccent = Color(0xFF38BDF8) // sky blue - stats-file engine

// Semantic
val WinGreen: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF0E9F46) else Color(0xFF1ED760)) else Color(0xFF34D399)
val DrawAmber: Color get() = if (ThemeMode.isLight) Color(0xFFB7791F) else Color(0xFFFBBF24)
val LossRed: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFD9363E) else Color(0xFFFF5A5F)) else Color(0xFFF87171)

val TextPrimary: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF111411) else Color(0xFFFFFFFF)) else Color(0xFFF3F4F8)
val TextSecondary: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF4A524A) else Color(0xFFC4C4C4)) else Color(0xFFA5ABC7)
val TextMuted: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF6B736A) else Color(0xFFA3A3A3)) else Color(0xFF6E749A)

/** Text and icons on top of the accent colour: black on the bright green of Priwin Picks (dark), near-black on its light-mode green (white was only 3.6:1), white on Priwin's indigo. */
val OnAccent: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF111411) else Color(0xFF000000)) else Color(0xFFF3F4F8)

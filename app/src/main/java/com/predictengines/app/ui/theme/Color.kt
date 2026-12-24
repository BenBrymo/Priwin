package com.predictengines.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.predictengines.app.BuildConfig

// Base surfaces
val DeepSpace: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFFFFFFF) else Color(0xFF171426)) else Color(0xFF0B0E1A)
val MidnightSurface: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFFFFFFF) else Color(0xFF211C38)) else Color(0xFF141830)
val CardSurface: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFFFFFFF) else Color(0xFF211C38)) else Color(0xFF1B2040)
val CardSurfaceAlt: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFF4F2FC) else Color(0xFF30264E)) else Color(0xFF20264A)
val OutlineSubtle: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFE4E0F2) else Color(0xFF3A3159)) else Color(0xFF2E3560)

// Brand
val IndigoPrimary: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF57458B) else Color(0xFFC1B4F4)) else Color(0xFF6366F1)
val IndigoPrimaryDim: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF30264E) else Color(0xFF8973C9)) else Color(0xFF4F46E5)
val VioletAccent: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF57458B) else Color(0xFFC1B4F4)) else Color(0xFF8B5CF6)

// Engine accent colors
val BrymoAccent = Color(0xFFFF9F45) // warm amber - heuristic/tag engine
val PoissonAccent = Color(0xFF22D3A5) // teal/green - statistical engine
val StatsAccent = Color(0xFF38BDF8) // sky blue - stats-file engine

// Semantic
val WinGreen: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF0E9F46) else Color(0xFF1ED760)) else Color(0xFF34D399)
val DrawAmber: Color get() = if (ThemeMode.isLight) Color(0xFFB7791F) else Color(0xFFFBBF24)
val LossRed: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFD9363E) else Color(0xFFFF5A5F)) else Color(0xFFF87171)

val TextPrimary: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF171426) else Color(0xFFF3F1FB)) else Color(0xFFF3F4F8)
val TextSecondary: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF4C4668) else Color(0xFFC9C3E0)) else Color(0xFFA5ABC7)
val TextMuted: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF615B7D) else Color(0xFFA9A2C6)) else Color(0xFF6E749A)

/** Text and icons on top of the accent colour: white on Priwin Picks' deep violet (light), deep ink on its lavender (dark), white on Priwin's indigo. */
val OnAccent: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFFFFFFFF) else Color(0xFF171426)) else Color(0xFFF3F4F8)

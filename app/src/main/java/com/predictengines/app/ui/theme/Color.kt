package com.predictengines.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.predictengines.app.BuildConfig

// Base surfaces
val DeepSpace = if (BuildConfig.LITE) Color(0xFF0A0A0A) else Color(0xFF0B0E1A)
val MidnightSurface = if (BuildConfig.LITE) Color(0xFF121212) else Color(0xFF141830)
val CardSurface = if (BuildConfig.LITE) Color(0xFF1A1A1A) else Color(0xFF1B2040)
val CardSurfaceAlt = if (BuildConfig.LITE) Color(0xFF242424) else Color(0xFF20264A)
val OutlineSubtle = if (BuildConfig.LITE) Color(0xFF2E2E2E) else Color(0xFF2E3560)

// Brand
val IndigoPrimary = if (BuildConfig.LITE) Color(0xFF1ED760) else Color(0xFF6366F1)
val IndigoPrimaryDim = if (BuildConfig.LITE) Color(0xFF1AA34A) else Color(0xFF4F46E5)
val VioletAccent = if (BuildConfig.LITE) Color(0xFF1DB954) else Color(0xFF8B5CF6)

// Engine accent colors
val BrymoAccent = Color(0xFFFF9F45) // warm amber - heuristic/tag engine
val PoissonAccent = Color(0xFF22D3A5) // teal/green - statistical engine
val StatsAccent = Color(0xFF38BDF8) // sky blue - stats-file engine

// Semantic
val WinGreen = if (BuildConfig.LITE) Color(0xFF1ED760) else Color(0xFF34D399)
val DrawAmber = Color(0xFFFBBF24)
val LossRed = if (BuildConfig.LITE) Color(0xFFFF5A5F) else Color(0xFFF87171)

val TextPrimary = if (BuildConfig.LITE) Color(0xFFFFFFFF) else Color(0xFFF3F4F8)
val TextSecondary = if (BuildConfig.LITE) Color(0xFFB3B3B3) else Color(0xFFA5ABC7)
val TextMuted = if (BuildConfig.LITE) Color(0xFF7A7A7A) else Color(0xFF6E749A)

/** Text and icons on top of the accent colour: black on the bright green of Priwin Picks, white on Priwin's indigo. */
val OnAccent = if (BuildConfig.LITE) Color(0xFF000000) else Color(0xFFF3F4F8)

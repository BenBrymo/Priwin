package com.predictengines.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.predictengines.app.BuildConfig

/*
 * Design tokens. Nothing here changes how an existing screen looks: these are names for values, so new and
 * updated components can share one scale. The colour getters in Color.kt stay the source of truth; the
 * names below are flavor-neutral aliases for them (Priwin is indigo and always dark, Priwin Picks is Ice
 * Violet and can be light).
 */

/** Space between and inside things, on a 4 dp scale. */
object Spacing {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp
}

/**
 * Corner radii. [card] keeps each app's current look (Priwin 20 dp, Priwin Picks 14 dp).
 * [button] matches the real button shapes: they are written as a percentage of the shortest side
 * (`RoundedCornerShape(50)` for Priwin Picks = a full pill, `RoundedCornerShape(16)` for Priwin = 16% of the
 * 50 dp height = 8 dp), so as dp that is a pill (50 dp, clamped to half the height) and 8 dp.
 */
object Radius {
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 24.dp
    val pill: Dp = 50.dp
    val card: Dp get() = if (BuildConfig.LITE) 14.dp else 20.dp
    val button: Dp get() = if (BuildConfig.LITE) 50.dp else 8.dp
}

/** Sizes that matter for tapping. */
object Sizing {
    /** The smallest comfortable touch target. */
    val minTouch: Dp = 48.dp
    val buttonHeight: Dp = 50.dp
    val iconSmall: Dp = 18.dp
    val icon: Dp = 24.dp
    /** The pill behind the selected bottom-bar item. */
    val navIndicatorHeight: Dp = 32.dp
}

// ---- flavor-neutral colour names (same values as the getters in Color.kt) ----

/** The brand colour for fills, buttons and indicators: indigo in Priwin, violet in Priwin Picks. */
val BrandPrimary: Color get() = IndigoPrimary

/** The raised "second level" surface (chips, inset boxes). */
val SurfaceSecondary: Color get() = CardSurfaceAlt

/** Caution colour. Lighter in dark mode, darker in light mode so it stays readable. */
val WarningAmber: Color get() = DrawAmber

/** The brand colour for SMALL TEXT. Priwin Picks' violet reads well as text in both themes, so it is the same colour. */
val BrandPrimaryText: Color get() = IndigoPrimary

/**
 * Priwin Picks' gradient, deep violet to violet ink, with white content on it. Only for primary actions and the
 * Stake Plan hero, never for ordinary surfaces.
 */
val BrandGradient: List<Color> = listOf(Color(0xFF57458B), Color(0xFF30264E))

// ---- Patch 2: borders and status text ----

/**
 * The border of a control (an outlined button), strong enough to see against the page and cards: at least 3:1
 * on every surface it can sit on (dark #171426 / #211C38 / #30264E gives 4.2 / 3.8 / 3.3; light #FFFFFF / #F4F2FC
 * gives 4.1 / 3.7). Only Priwin Picks uses it.
 */
val OutlineStrong: Color get() = if (BuildConfig.LITE) (if (ThemeMode.isLight) Color(0xFF807A9C) else Color(0xFF7D75A0)) else OutlineSubtle

/*
 * Text colours for status labels. Each is drawn on a faint tint of itself (16% dark, 12% light) and stays at
 * 4.5:1 or better on cards, the page and the second-level surface in both themes. The light-mode ones are
 * deeper than the normal green, red and amber, which are too pale for small text on white.
 */
val StatusSuccessText: Color get() = if (ThemeMode.isLight) Color(0xFF0A6B30) else Color(0xFF1ED760)
val StatusDangerText: Color get() = if (ThemeMode.isLight) Color(0xFFB42318) else if (BuildConfig.LITE) Color(0xFFFF8A8E) else Color(0xFFFF7377)
val StatusWarningText: Color get() = if (ThemeMode.isLight) Color(0xFF7F5200) else Color(0xFFFBBF24)

package com.predictengines.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.predictengines.app.BuildConfig

/*
 * Design tokens. Nothing here changes how an existing screen looks: these are names for values, so new and
 * updated components can share one scale. The colour getters in Color.kt stay the source of truth; the
 * names below are flavor-neutral aliases for them (Priwin is indigo and always dark, Priwin Picks is green
 * and can be light).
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

/** The brand colour for fills, buttons and indicators: indigo in Priwin, green in Priwin Picks. */
val BrandPrimary: Color get() = IndigoPrimary

/** The raised "second level" surface (chips, inset boxes). */
val SurfaceSecondary: Color get() = CardSurfaceAlt

/** Caution colour. Lighter in dark mode, darker in light mode so it stays readable. */
val WarningAmber: Color get() = DrawAmber

/**
 * The brand colour for SMALL TEXT. The light-mode green (BrandPrimary) is too pale to read as small text on
 * white, so Priwin Picks uses a deeper green there. Priwin and the dark mode are unchanged.
 */
val BrandPrimaryText: Color get() = if (BuildConfig.LITE && ThemeMode.isLight) IndigoPrimaryDim else IndigoPrimary

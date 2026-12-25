package com.predictengines.app.ui.lite

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density

/** True on a narrow phone or with large text, where things that sit side by side are better stacked. */
@Composable
internal fun tightLayout(): Boolean = LocalDensity.current.fontScale > 1.3f || LocalConfiguration.current.screenWidthDp < 340

/**
 * Text inside [content] grows only up to [max] times. For places with no room to grow, such as the bottom bar and chart
 * labels; anything that matters there must also be readable elsewhere or spoken by the screen reader.
 */
@Composable
internal fun CappedText(max: Float = 1.3f, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, minOf(d.fontScale, max)), content = content)
}

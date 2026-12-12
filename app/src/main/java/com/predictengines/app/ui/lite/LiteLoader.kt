package com.predictengines.app.ui.lite

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.predictengines.app.ui.theme.DeepSpace
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.TextPrimary
import kotlinx.coroutines.delay

/**
 * A full-screen circular loader shown when the app opens. It stays at least a moment (so it never flashes), leaves as soon
 * as the picks are ready, and never stays longer than a few seconds.
 */
@Composable
fun LiteLoader(ready: Boolean, title: String = "Priwin Picks", note: String = "", maxMs: Long = 6000) {
    // only on a true cold start: not again after tab switches, rebuilds or coming back to the app
    val first = remember { Played.first("loader") }
    var show by remember { mutableStateOf(first) }
    var minPassed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!first) return@LaunchedEffect
        delay(500); minPassed = true
        delay(maxMs); show = false
    }
    LaunchedEffect(ready, minPassed) { if (ready && minPassed) show = false }

    AnimatedVisibility(visible = show, exit = fadeOut(tween(350))) {
        Box(
            Modifier.fillMaxSize().background(DeepSpace).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                CircleLoader()
                Spacer(Modifier.height(20.dp))
                Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Spacer(Modifier.height(4.dp))
                Text("v${com.predictengines.app.BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall, color = com.predictengines.app.ui.theme.TextMuted)
                if (note.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(note, style = MaterialTheme.typography.labelMedium, color = com.predictengines.app.ui.theme.TextMuted)
                }
            }
        }
    }
}

/** A green arc that grows and shrinks while it turns around a faint ring. */
@Composable
private fun CircleLoader() {
    val t = rememberInfiniteTransition(label = "loader")
    val turn by t.animateFloat(0f, 360f, infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart), label = "turn")
    val sweep by t.animateFloat(40f, 250f, infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse), label = "sweep")
    Canvas(Modifier.size(64.dp)) {
        val w = 6.dp.toPx()
        val box = Size(size.width - w, size.height - w)
        val top = Offset(w / 2, w / 2)
        drawArc(OutlineSubtle, 0f, 360f, false, top, box, style = Stroke(w))
        drawArc(IndigoPrimary, turn - 90f, sweep, false, top, box, style = Stroke(w, cap = StrokeCap.Round))
    }
}

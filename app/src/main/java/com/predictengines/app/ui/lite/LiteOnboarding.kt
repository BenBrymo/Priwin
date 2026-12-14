package com.predictengines.app.ui.lite

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.predictengines.app.R
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.theme.DeepSpace
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextPrimary

private class IntroPage(val image: Int, val kicker: String, val title: String, val body: String)

private val INTRO = listOf(
    IntroPage(R.drawable.intro_1, "Welcome", "Priwin Picks", "Smart football picks. Simple slips."),
    IntroPage(R.drawable.intro_2, "Your lists", "Picks with a record", "Every pick comes from a list with its own record. You see the lists that are doing best."),
    IntroPage(R.drawable.intro_3, "Ready-made slips", "Slips, split smart", "Each week's picks are cut into slips of up to 30 games. A flex slip still wins when a few games lose."),
    IntroPage(R.drawable.intro_4, "Build a Slip", "Make it yours", "Mix picks from every list. Shuffle, lock the games you like, then add it to My Bets to follow the results."),
    IntroPage(R.drawable.intro_5, "Play it safe", "No pick is certain", "Only bet what you can afford to lose. You must be 18 or older."),
    IntroPage(R.drawable.intro_6, "You are set", "Ready to win?", "Your picks are waiting.")
)

private const val PAGE_MS = 6000

/** First-launch story: full-screen pages that move on by themselves; tap the right side for next, the left for back. [onDone] on close or the last button. */
@Composable
fun LiteOnboarding(onDone: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    val last = page == INTRO.lastIndex
    val progress = remember { Animatable(0f) }
    val intro = remember { Animatable(0f) }
    val introBody = remember { Animatable(0f) }

    LaunchedEffect(page) {
        progress.snapTo(0f); intro.snapTo(0f); introBody.snapTo(0f)
        // the zoom and the progress bar run for the page; the last page waits for the button
        progress.animateTo(1f, tween(PAGE_MS, easing = LinearEasing))
        if (page < INTRO.lastIndex) page++
    }
    LaunchedEffect(page) { intro.animateTo(1f, tween(650)) }
    LaunchedEffect(page) {
        kotlinx.coroutines.delay(250)
        introBody.animateTo(1f, tween(650))
    }

    val p = INTRO[page]
    Box(
        Modifier.fillMaxSize().background(DeepSpace).pointerInput(page) {
            detectTapGestures { o ->
                if (o.x < size.width / 3f) { if (page > 0) page-- }
                else if (page < INTRO.lastIndex) page++
            }
        }
    ) {
        Image(
            painter = painterResource(p.image), contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer { val s = 1f + 0.12f * progress.value; scaleX = s; scaleY = s }
        )
        // keeps the words readable on top and the button readable at the bottom
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color(0xCC000000), 0.35f to Color(0x33000000), 0.65f to Color(0x00000000), 1f to Color(0xB3000000)
                )
            )
        )
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
                INTRO.indices.forEach { i ->
                    Box(Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)).background(Color(0x55FFFFFF))) {
                        val f = if (i < page) 1f else if (i == page) progress.value else 0f
                        Box(Modifier.fillMaxWidth(f).height(3.dp).background(Color.White))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                TextButton(onClick = onDone) { Text("✕", color = Color.White, style = MaterialTheme.typography.titleLarge) }
            }
            Spacer(Modifier.height(28.dp))
            Text(
                p.kicker, style = MaterialTheme.typography.titleMedium, color = Color.White,
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = intro.value; translationY = (1f - intro.value) * 40f },
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                p.title, style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, color = TextPrimary,
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = intro.value; translationY = (1f - intro.value) * 60f },
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                p.body, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = Color.White,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).graphicsLayer { alpha = introBody.value; translationY = (1f - introBody.value) * 40f },
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.weight(1f))
            if (last) {
                PrimaryButton(text = "Let's Play", onClick = onDone, modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).graphicsLayer { alpha = introBody.value })
            } else {
                Text(
                    "Tap to continue", style = MaterialTheme.typography.labelMedium, color = Color(0xB3FFFFFF),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp), textAlign = TextAlign.Center
                )
            }
        }
    }
}

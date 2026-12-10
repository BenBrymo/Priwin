package com.predictengines.app.ui.lite

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.theme.DeepSpace
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.WinGreen
import kotlinx.coroutines.launch

private class IntroPage(val icon: ImageVector, val title: String, val body: String)

private val INTRO = listOf(
    IntroPage(Icons.Filled.SportsSoccer, "Welcome to Priwin Picks", "Football predictions and ready-made slips, kept simple. Every pick comes with a clear tag so you know what you are looking at."),
    IntroPage(Icons.Filled.ConfirmationNumber, "Ready-made slips", "This week's slips are groups of 8 games. The tag on each slip tells you how safe it is: Safer slip, Balanced or Long shot. Only lists with a good record are shown."),
    IntroPage(Icons.Filled.Shuffle, "Build a Slip", "Mix picks from every list into your own slip. Shuffle for a new mix, lock the games you like, swap the ones you don't, then add it to My Bets to follow the results."),
    IntroPage(Icons.Filled.Share, "Share and stay safe", "Share any slip as a picture with your friends. No pick is guaranteed to win, so only bet what you can afford to lose. You must be 18 or older.")
)

/** First-launch tour: four swipeable screens. [onDone] is called on Skip or Get started. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiteOnboarding(onDone: () -> Unit) {
    val pager = rememberPagerState(pageCount = { INTRO.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == INTRO.lastIndex
    Column(Modifier.fillMaxSize().background(DeepSpace).pointerInput(Unit) { detectTapGestures { } }.padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDone) { Text(if (last) "" else "Skip", color = TextMuted) }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { i ->
            val page = INTRO[i]
            Column(
                Modifier.fillMaxSize().padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Box(Modifier.size(112.dp).clip(CircleShape).background(OutlineSubtle), contentAlignment = Alignment.Center) {
                    Icon(page.icon, contentDescription = null, tint = WinGreen, modifier = Modifier.size(56.dp))
                }
                Spacer(Modifier.height(28.dp))
                Text(page.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = TextPrimary, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Text(page.body, style = MaterialTheme.typography.bodyLarge, color = TextSecondary, textAlign = TextAlign.Center)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalArrangement = Arrangement.Center) {
            repeat(INTRO.size) { i ->
                Box(
                    Modifier.padding(horizontal = 4.dp).size(if (i == pager.currentPage) 10.dp else 8.dp).clip(CircleShape)
                        .background(if (i == pager.currentPage) WinGreen else OutlineSubtle)
                )
            }
        }
        PrimaryButton(
            text = if (last) "Get started" else "Next",
            onClick = { if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

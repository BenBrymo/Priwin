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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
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

private class IntroPage(val art: Int, val title: String, val body: String)

private val INTRO = listOf(
    IntroPage(0, "Welcome to Priwin Picks", "Football predictions and ready-made slips, kept simple. Every pick comes with a clear tag so you know what you are looking at."),
    IntroPage(1, "Ready-made slips", "This week's slips are cut by the Flex plan: each slip holds up to 30 games and still wins when a few of them lose. The tag on each slip tells you how safe it is: Safer slip, Balanced or Long shot. Only lists with a good record are shown."),
    IntroPage(2, "Build a Slip", "Mix picks from every list into your own slip. Shuffle for a new mix, lock the games you like, swap the ones you don't, then add it to My Bets to follow the results."),
    IntroPage(3, "Share and stay safe", "Share any slip as a picture with your friends. No pick is guaranteed to win, so only bet what you can afford to lose. You must be 18 or older.")
)

/** First-launch tour: four swipeable screens. [onDone] is called on Skip or Get started. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiteOnboarding(onDone: () -> Unit) {
    val pager = rememberPagerState(pageCount = { INTRO.size })
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == INTRO.lastIndex
    Column(Modifier.fillMaxSize().background(DeepSpace).pointerInput(Unit) { detectTapGestures { } }.statusBarsPadding().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 40.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDone) { Text(if (last) "" else "Skip", color = TextMuted) }
        }
        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { i ->
            val page = INTRO[i]
            Column(
                Modifier.fillMaxSize().padding(horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                IntroArt(page.art)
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


private fun pentagon(c: Offset, r: Float, rot: Float = -90f): Path = Path().apply {
    for (i in 0 until 5) {
        val a = Math.toRadians((rot + 72.0 * i))
        val x = c.x + r * Math.cos(a).toFloat(); val y = c.y + r * Math.sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

/** A drawn football: white ball, black centre patch, seams and edge patches. */
private fun DrawScope.football(c: Offset, r: Float) {
    drawCircle(Color(0x55000000), r, c + Offset(0f, r * 0.12f))
    drawCircle(Color.White, r, c)
    val dark = Color(0xFF15171C)
    clipPath(Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }) {
        for (i in 0 until 5) {
            val a = Math.toRadians(-90.0 + 72.0 * i)
            val inner = Offset(c.x + r * 0.36f * Math.cos(a).toFloat(), c.y + r * 0.36f * Math.sin(a).toFloat())
            val outer = Offset(c.x + r * 0.72f * Math.cos(a).toFloat(), c.y + r * 0.72f * Math.sin(a).toFloat())
            drawLine(dark, inner, outer, strokeWidth = r * 0.05f)
            val edge = Offset(c.x + r * 0.98f * Math.cos(a + Math.toRadians(36.0)).toFloat(), c.y + r * 0.98f * Math.sin(a + Math.toRadians(36.0)).toFloat())
            drawPath(pentagon(edge, r * 0.26f, Math.toDegrees(a + Math.toRadians(36.0)).toFloat() + 180f), dark)
            val out2 = Offset(c.x + r * 0.72f * Math.cos(a).toFloat(), c.y + r * 0.72f * Math.sin(a).toFloat())
            drawLine(dark, out2, Offset(c.x + r * 0.84f * Math.cos(a + Math.toRadians(36.0)).toFloat(), c.y + r * 0.84f * Math.sin(a + Math.toRadians(36.0)).toFloat()), strokeWidth = r * 0.05f)
        }
        drawPath(pentagon(c, r * 0.36f), dark)
    }
    drawCircle(Color(0x33000000), r, c, style = Stroke(r * 0.03f))
}

@Composable
private fun IntroArt(kind: Int) {
    Box(Modifier.fillMaxWidth().height(210.dp), contentAlignment = Alignment.Center) {
        when (kind) {
            0 -> Canvas(Modifier.width(280.dp).height(200.dp)) {
                val w = size.width; val h = size.height
                drawRoundRect(Color(0xFF14532D), size = Size(w, h), cornerRadius = CornerRadius(28f))
                var x = 0f; var k = 0
                while (x < w) { if (k % 2 == 0) drawRect(Color(0x14FFFFFF), Offset(x, 0f), Size(minOf(w / 8, w - x), h)); x += w / 8; k++ }
                val line = Color(0x99FFFFFF); val st = Stroke(3f)
                drawRoundRect(line, Offset(12f, 12f), Size(w - 24f, h - 24f), CornerRadius(18f), st)
                drawLine(line, Offset(w / 2, 12f), Offset(w / 2, h - 12f), 3f)
                drawCircle(line, h * 0.2f, Offset(w / 2, h / 2), style = st)
                drawRect(line, Offset(12f, h * 0.3f), Size(w * 0.14f, h * 0.4f), style = st)
                drawRect(line, Offset(w - 12f - w * 0.14f, h * 0.3f), Size(w * 0.14f, h * 0.4f), style = st)
                football(Offset(w / 2, h / 2), h * 0.22f)
            }
            1 -> Column(
                Modifier.width(240.dp).clip(RoundedCornerShape(20.dp)).background(OutlineSubtle).padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                listOf(0.8f, 0.6f, 0.7f).forEach { f ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(26.dp).clip(CircleShape).background(WinGreen), contentAlignment = Alignment.Center) { Text("✓", color = Color.Black, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(12.dp))
                        Box(Modifier.fillMaxWidth(f).height(10.dp).clip(RoundedCornerShape(50)).background(TextMuted))
                    }
                }
                Box(Modifier.clip(RoundedCornerShape(50)).background(WinGreen.copy(alpha = 0.2f)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text("Safer slip", color = WinGreen, fontWeight = FontWeight.Bold)
                }
            }
            2 -> Box(contentAlignment = Alignment.Center) {
                listOf(-10f to (-46).dp, 0f to 0.dp, 10f to 46.dp).forEachIndexed { i, (rot, dx) ->
                    Box(
                        Modifier.graphicsLayer { rotationZ = rot; translationX = dx.toPx() }.size(width = 150.dp, height = 110.dp)
                            .clip(RoundedCornerShape(16.dp)).background(if (i == 1) Color(0xFF2A2E38) else OutlineSubtle)
                            .border(2.dp, if (i == 1) WinGreen else Color.Transparent, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (i == 1) Icon(Icons.Filled.Shuffle, contentDescription = null, tint = WinGreen, modifier = Modifier.size(44.dp))
                        else Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.width(80.dp).height(8.dp).clip(RoundedCornerShape(50)).background(TextMuted))
                            Box(Modifier.width(52.dp).height(8.dp).clip(RoundedCornerShape(50)).background(TextMuted))
                        }
                    }
                }
            }
            else -> Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier.size(width = 118.dp, height = 200.dp).clip(RoundedCornerShape(22.dp)).background(Color(0xFF14161C))
                        .border(3.dp, WinGreen, RoundedCornerShape(22.dp)).padding(14.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Canvas(Modifier.size(46.dp)) { football(Offset(size.width / 2, size.height / 2), size.width / 2 - 2f) }
                        repeat(3) { Box(Modifier.fillMaxWidth().height(22.dp).clip(RoundedCornerShape(8.dp)).background(OutlineSubtle)) }
                    }
                }
                Box(
                    Modifier.graphicsLayer { translationX = 72.dp.toPx(); translationY = 66.dp.toPx() }.size(58.dp).clip(CircleShape).background(WinGreen),
                    contentAlignment = Alignment.Center
                ) { Text("18+", color = Color.Black, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) }
            }
        }
    }
}

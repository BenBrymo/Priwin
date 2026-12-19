@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.predictengines.app.ui.lite

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.reminders.PackWatch

private val Night = Color(0xFF0B0F14)
private val Snow = Color.White
private val SnowDim = Color.White.copy(alpha = 0.75f)

@Composable
private fun Page(colors: List<Color>, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 80.dp), verticalArrangement = Arrangement.Center, content = content)
    }
}

/** Full-screen, swipe-through "your slips are ready" shown when a new pack lands while the app is open. */
@Composable
fun PackCelebration(c: PackWatch.Celebration, onClose: () -> Unit) {
    val thursday = c.part == 2 && c.premium
    val pager = rememberPagerState(pageCount = { 3 })
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            Box(Modifier.fillMaxSize()) {
                HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                    when (page) {
                        0 -> Page(listOf(IndigoPrimary, Night)) {
                            Text(if (thursday) "🔥" else "🍳", style = MaterialTheme.typography.displayLarge)
                            Spacer(Modifier.height(12.dp))
                            Text(if (thursday) "Thursday Specials are out!" else "Just finished cooking!", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black, color = Snow)
                            Text("Swipe →", style = MaterialTheme.typography.titleMedium, color = SnowDim, modifier = Modifier.padding(top = 16.dp))
                        }
                        1 -> Page(listOf(WinGreen, Night)) {
                            Text("Slips are ready", style = MaterialTheme.typography.displayMedium, fontWeight = FontWeight.Black, color = Snow)
                            Text(
                                when {
                                    thursday -> "Fresh updated slips just landed. They are the newest picks for this week."
                                    c.premium -> "Your early slips for this week are in."
                                    else -> "This week's slips just landed."
                                },
                                style = MaterialTheme.typography.titleMedium, color = SnowDim, modifier = Modifier.padding(top = 14.dp)
                            )
                        }
                        else -> Page(listOf(DrawAmber, Night)) {
                            Text("Fresh picks. Smart stakes.", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Black, color = Snow)
                            Text("Stick to your stake plan, the same amount on every slip. Bet responsibly.", style = MaterialTheme.typography.titleMedium, color = SnowDim, modifier = Modifier.padding(top = 14.dp))
                            Spacer(Modifier.height(28.dp))
                            PrimaryButton(text = "See slips", onClick = onClose, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
                Row(Modifier.align(Alignment.TopStart).padding(top = 36.dp, start = 28.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(3) { i -> Box(Modifier.size(width = if (i == pager.currentPage) 26.dp else 10.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == pager.currentPage) Snow else Snow.copy(alpha = 0.3f))) }
                }
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 8.dp)) { Text("Close", color = SnowDim) }
            }
        }
    }
}

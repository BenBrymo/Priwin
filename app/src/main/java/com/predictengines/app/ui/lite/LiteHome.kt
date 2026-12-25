package com.predictengines.app.ui.lite

import androidx.compose.ui.semantics.Role
import com.predictengines.app.ui.theme.ThemeMode
import com.predictengines.app.ui.theme.SurfaceSecondary
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import com.predictengines.app.ui.theme.BrandPrimaryText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import com.predictengines.app.data.ListPicksStore
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.LiteLabels
import com.predictengines.app.data.PerformanceReport
import com.predictengines.app.data.Slips
import com.predictengines.app.data.TopPick
import com.predictengines.app.data.Trends
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.screens.legChance
import com.predictengines.app.ui.theme.CardSurface
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.OnAccent
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.components.SectionHeader
import com.predictengines.app.ui.components.RowDivider
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import kotlinx.coroutines.delay
import androidx.compose.runtime.key
import com.predictengines.app.data.FixtureOverview
import com.predictengines.app.data.LiteLists
import com.predictengines.app.data.PremiumLite
import com.predictengines.app.ui.components.LocalNow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Fades and lifts its content in, a beat after the one before it. Remembered, so scrolling back does not replay it. */
@Composable
internal fun Appear(index: Int, content: @Composable () -> Unit) {
    val first = remember { Played.first("home.appear$index") }
    var shown by remember { mutableStateOf(!first) }
    LaunchedEffect(Unit) { if (first) { delay(index * 70L); shown = true } }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(380)) + slideInVertically(tween(380, easing = FastOutSlowInEasing)) { it / 12 }
    ) { content() }
}

private fun greeting(hour: Int): String = when (hour) {
    in 5..11 -> "Good morning"
    in 12..17 -> "Good afternoon"
    else -> "Good evening"
}

/** The header's round tonal buttons: a lavender tint on the white page, the surface colour on the dark one. */
@Composable
private fun roundButton(): Modifier = Modifier.size(48.dp).clip(CircleShape).background(if (ThemeMode.isLight) SurfaceSecondary else CardSurface)

/** A single pick as a big tile, tinted by how well that kind of pick has done. */
@Composable
private fun PickTile(p: TopPick, onClick: () -> Unit) {
    val g = LiteLabels.grade(p)
    val tint = gradeTint(g)
    AppCard(modifier = Modifier.width(260.dp), onClick = onClick) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.30f), Color.Transparent)))
                .padding(12.dp)
        ) {
            Column {
                Text(p.leagueName + " · " + DateUtils.kickoffLabelWithYear(p.date, p.time), style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(6.dp))
                Text("${p.homeDisplay} v ${p.awayDisplay}", style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(10.dp))
                Text(LiteLabels.pickName(p), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = WinGreen, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.clip(RoundedCornerShape(50)).background(tint.copy(alpha = 0.22f)).padding(horizontal = 10.dp, vertical = 3.dp)) {
                    Text(g.label, style = MaterialTheme.typography.labelLarge, color = tint)
                }
            }
        }
    }
}

/** One list in the slips panel: its picture, and its first slip if it has one this week. */
internal class SlipTileData(val label: String, val image: Int, val slip: Slips.Slip?)

/** "This week's slips" on the page itself: heading and "All", then two rows of picture tiles to swipe through together. */
@Composable
private fun SlipsPanel(tiles: List<SlipTileData>, onSlips: () -> Unit, onSoon: (SlipTileData) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader("This week's slips", action = "All", onAction = onSlips)
        // the order runs down each column, then across, so the lists with a slip stay at the start
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 16.dp)) {
            items(tiles.chunked(2), key = { it.first().label }) { column ->
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    column.forEach { t -> SlipTileSquare(t, if (t.slip != null) onSlips else ({ onSoon(t) })) }
                }
            }
        }
    }
}

/** A list's picture and name, marked "Soon" while it has no slip. */
@Composable
private fun SlipTileSquare(t: SlipTileData, onClick: () -> Unit) {
    val ready = t.slip != null
    Column(Modifier.width(132.dp).clickable(onClick = onClick)) {
        Box(Modifier.size(132.dp).clip(RoundedCornerShape(14.dp))) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(t.image), contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.fillMaxSize()
            )
            if (!ready) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)))
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp).clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.6f)).padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text("Soon", style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(t.label, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A list that isn't shown in Priwin Picks, or has no slip yet: its screen says it is still being prepared. */
@Composable
private fun GatheringDialog(t: SlipTileData, onClose: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = com.predictengines.app.ui.theme.DeepSpace) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Row(Modifier.fillMaxWidth().padding(top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(t.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text("Close", color = BrandPrimaryText) }
                }
                Spacer(Modifier.height(28.dp))
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(t.image), contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop, modifier = Modifier.size(220.dp).clip(RoundedCornerShape(20.dp))
                )
                Spacer(Modifier.height(24.dp))
                Text("Coming soon", style = MaterialTheme.typography.titleMedium, color = TextPrimary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}

/** A slip that landed: its games with a tick or cross each, popping in with a soft green shine moving across it. */
@Composable
private fun WonTile(w: Slips.WonSlip, marks: Map<String, com.predictengines.app.data.PredictionRecord>, index: Int) {
    val first = remember { Played.first("won.${w.source}|${w.week}|${w.number}") }
    var pop by remember { mutableStateOf(!first) }
    LaunchedEffect(Unit) { if (first) { delay(150L + index * 110L); pop = true } }
    val scale by animateFloatAsState(if (pop) 1f else 0.85f, spring(dampingRatio = 0.6f, stiffness = 260f), label = "wonScale")
    val alpha by animateFloatAsState(if (pop) 1f else 0f, tween(300), label = "wonAlpha")
    val label = if (w.right == w.size) "All ${w.size} landed" else "${w.right} of ${w.size} landed"
    // open layout on the page: a short green rule starts each slip, thin lines part its games
    Column(Modifier.width(280.dp).graphicsLayer { scaleX = scale; scaleY = scale; this.alpha = alpha }) {
        Box(Modifier.width(40.dp).height(3.dp).clip(RoundedCornerShape(50)).background(WinGreen))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("✓", style = MaterialTheme.typography.headlineMedium, color = WinGreen)
            Spacer(Modifier.width(8.dp))
            Column {
                Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text(
                    (if (w.source == Trends.SOURCE) "Best mix" else w.source) + " · Slip ${w.number} · week of ${w.week.dayOfMonth} " +
                        w.week.month.getDisplayName(java.time.format.TextStyle.SHORT, java.util.Locale.getDefault()),
                    style = MaterialTheme.typography.labelMedium, color = TextSecondary
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        val games = w.legs.take(3).filter { it.homeDisplay.ifBlank { it.home }.isNotBlank() || it.awayDisplay.ifBlank { it.away }.isNotBlank() }
        games.forEachIndexed { i, e ->
            if (i > 0) RowDivider()
            val home = e.homeDisplay.ifBlank { e.home }
            val away = e.awayDisplay.ifBlank { e.away }
            val ok = marks[e.id]?.correct
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("$home v $away", style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(com.predictengines.app.data.LiteLabels.clean(e.label.substringBefore(" · ")), style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.width(8.dp))
                Text(if (ok == true) "✓" else if (ok == false) "✗" else "–", style = MaterialTheme.typography.titleMedium, color = if (ok == true) WinGreen else if (ok == false) LossRed else TextMuted)
            }
        }
        if (w.legs.size > 3) Text("+ ${w.legs.size - 3} more", style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.padding(top = 2.dp))
    }
}

/** The last four weeks as one big number that counts up and a bar that fills. */
@Composable
private fun RecordStrip(insights: LiteInsights?) {
    val (right, all) = insights?.record ?: (0 to 0)
    Column(Modifier.fillMaxWidth()) {
        if (all == 0) {
            Text("Our record", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(if (insights == null) "Loading…" else "No results yet", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            return@Column
        }
        val pct = (100.0 * right / all).toFloat()
        val firstPlay = remember { Played.first("record") }
        var go by remember { mutableStateOf(!firstPlay) }
        LaunchedEffect(pct) { go = true }
        val shown by animateFloatAsState(if (go) pct else 0f, tween(1000, easing = FastOutSlowInEasing), label = "recordPct")
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${Math.round(shown)}%", style = MaterialTheme.typography.headlineLarge, color = if (pct >= 65) WinGreen else if (pct < 50) LossRed else TextPrimary)
            Spacer(Modifier.width(10.dp))
            Text("right · last 4 weeks", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(bottom = 6.dp))
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { shown / 100f },
            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
            color = IndigoPrimary, trackColor = OutlineSubtle
        )
        Spacer(Modifier.height(6.dp))
        Text("$right of $all picks", style = MaterialTheme.typography.labelMedium, color = TextMuted)
    }
}

/** Priwin Picks home: today's singles, this week's slips, and the track record, in that order. */
@Composable
internal fun LiteHomeScreen(
    state: AppUiState, insights: LiteInsights?, onOpenPick: (TopPick) -> Unit,
    onSlips: () -> Unit, onSingles: () -> Unit, onAbout: () -> Unit, onBuild: () -> Unit = {},
    cache: HomeCache
) {
    // the app's minute clock: reading it keeps the date, the lock and the finished games current while Home stays open
    val now = LocalNow.current
    val today = now.toLocalDate()
    val qualified = insights?.qualified ?: emptyMap()
    // every input of the slips below; they are built again only when one of these changes
    val lists = listOf(
        state.trendPicks, state.topPicks, state.handicapPicks, state.over15Picks, state.over25Picks, state.under25Picks, state.winDrawPicks,
        state.lokiPicks, state.cornerPicks, state.kornerPicks, state.cardPicks, state.bookingPicks, state.ggPicks, state.totalCornerPicks,
        state.h1u25Picks, state.teamGoalPicks, PremiumLite.tops
    )
    // a finished game can move a list on to its next week, so the number finished is an input too
    val finished = remember(lists, now) { lists.sumOf { list -> list.count { DateUtils.isPlayed(it.date, it.time, now) } } }
    val slipsKey = listOf(lists, state.listRates, state.liteListModes, qualified, PublishedTop.map.toMap(), PremiumLite.useEarly(), finished, today, cache.generation)
    fun slipsOf(source: String) = cache.slips(slipsKey, source) {
        Slips.build(weekRanked(LiteLists.picksOf(state, source), source)) { legChance(state, source, it) }
    }
    val busy = state.homeBusy
    val locked = PremiumLite.locked()
    val todayPicks = remember(slipsKey, locked, busy, insights == null) {
        if (locked || busy || insights == null) null else todayRows(state, qualified, today, ::slipsOf)
    }
    // read the fixtures once per data set; this sits outside the list, so scrolling does not restart it
    val fixturesKey = listOf(cache.generation, state.leagues, state.packAt)
    LaunchedEffect(fixturesKey, busy) {
        if (!busy && cache.games(fixturesKey) == null) {
            val load = cache.beginLoad()
            val read = withContext(Dispatchers.IO) { FixtureOverview.readUpcoming(state.leagues) }
            cache.storeGames(load, fixturesKey, read)
        }
    }
    val games = if (busy) null else cache.games(fixturesKey)
    // this week's slips from every list that qualifies, the same ones as the Slips tab
    val tiles = remember(slipsKey) {
        val img = mapOf(
            ListPicksStore.OVER15 to com.predictengines.app.R.drawable.tile_goals, ListPicksStore.OVER25 to com.predictengines.app.R.drawable.tile_goals, ListPicksStore.TEAM13 to com.predictengines.app.R.drawable.tile_goals,
            ListPicksStore.HANDICAP to com.predictengines.app.R.drawable.tile_clash, ListPicksStore.WINDRAW to com.predictengines.app.R.drawable.tile_clash,
            ListPicksStore.UNDER25 to com.predictengines.app.R.drawable.tile_keeper, ListPicksStore.H1U25 to com.predictengines.app.R.drawable.tile_keeper,
            ListPicksStore.CARDS to com.predictengines.app.R.drawable.tile_cards, ListPicksStore.BOOKINGS to com.predictengines.app.R.drawable.tile_cards,
            ListPicksStore.GG to com.predictengines.app.R.drawable.tile_gg,
            ListPicksStore.KORNERS to com.predictengines.app.R.drawable.tile_corners, ListPicksStore.UNDER35 to com.predictengines.app.R.drawable.tile_corners
        )
        // only lists that have a picture get a tile; a list with a slip comes first, the others open the "being gathered" screen
        LiteLists.ALL.mapNotNull { (label, source) ->
            val pic = img[source] ?: return@mapNotNull null
            val slip = if (source in qualified) slipsOf(source).firstOrNull() else null
            SlipTileData(label, pic, slip)
        }.sortedBy { it.slip == null }
    }
    var gathering by remember { mutableStateOf<SlipTileData?>(null) }
    gathering?.let { GatheringDialog(it) { gathering = null } }
    val won = insights?.won.orEmpty()
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        // sections are set apart by space alone, with no lines between them
        verticalArrangement = Arrangement.spacedBy(28.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // the large greeting, stepping down on narrow screens or with large text so it isn't cut off
                        val hello = greeting(now.hour)
                        val sizes = listOf(MaterialTheme.typography.headlineLarge, MaterialTheme.typography.headlineMedium, MaterialTheme.typography.titleLarge)
                        var step by remember(hello) { mutableStateOf(0) }
                        Text(
                            hello, style = sizes[step], color = TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            onTextLayout = { if (step < sizes.lastIndex && (it.isLineEllipsized(0) || it.hasVisualOverflow)) step++ },
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        ProBadge()
                    }
                    Text(
                        today.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", java.util.Locale.getDefault())) + " · 18+ · Bet responsibly",
                        style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
                var searching by remember { mutableStateOf(false) }
                IconButton(onClick = { searching = true }, modifier = roundButton()) { Icon(Icons.Outlined.Search, contentDescription = "Find a team", tint = TextSecondary) }
                if (searching) com.predictengines.app.ui.screens.TeamSearchDialog(state, onOpenPick, qualified.keys) { searching = false }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = onAbout, modifier = roundButton()) { Icon(Icons.Outlined.Settings, contentDescription = "About and settings", tint = TextSecondary) }
            }
        }
        item { TodayPredictionsSection(locked, todayPicks, onOpenPick, onSlips) }
        item { HomeBudgetCard(state) }
        if (won.isNotEmpty()) {
            item {
                Appear(1) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionHeader("Slips that landed")
                        val ls = rememberLazyListState()
                        val dragged by ls.interactionSource.collectIsDraggedAsState()
                        // drifts along smoothly without stopping; pauses while the user swipes, then carries on
                        val speed = with(androidx.compose.ui.platform.LocalDensity.current) { 36.dp.toPx() }
                        LaunchedEffect(won.size, dragged) {
                            if (dragged || won.size < 2) return@LaunchedEffect
                            var last = androidx.compose.runtime.withFrameNanos { it }
                            while (true) {
                                val now = androidx.compose.runtime.withFrameNanos { it }
                                val dt = (now - last) / 1_000_000_000f
                                last = now
                                if (ls.canScrollForward) ls.scrollBy(speed * dt)
                                else { delay(1500); ls.scrollToItem(0); last = androidx.compose.runtime.withFrameNanos { it } }
                            }
                        }
                        LazyRow(state = ls, horizontalArrangement = Arrangement.spacedBy(24.dp), contentPadding = PaddingValues(end = 16.dp)) {
                            itemsIndexed(won, key = { _, w -> "${w.source}|${w.week}|${w.number}" }) { i, w -> WonTile(w, state.marks, i) }
                        }
                    }
                }
            }
        }
        item {
            Appear(4) {
                // keyed, so the gate is drawn again as soon as the lock opens or closes (for example at midnight)
                key(locked) {
                    LockedGate(Modifier.fillMaxWidth(), compact = true) {
                        SlipsPanel(tiles, onSlips) { gathering = it }
                    }
                }
            }
        }
        item {
            Appear(6) {
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onBuild), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Build a Slip")
                    PrimaryButton(text = "Start", onClick = onBuild, modifier = Modifier.semantics { contentDescription = "Start building a slip" })
                }
            }
        }
        item { UpcomingFixturesSection(games) }
        item {
            Appear(8) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader("Track record")
                    RecordStrip(insights)
                }
            }
        }
        // one item, so a hidden survey or tip link leaves no empty gap behind
        item {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                com.predictengines.app.ui.screens.SurveyCard()
                IndomieHomeLink(onOpen = { com.predictengines.app.data.Support.openPage = true; onAbout() })
                Text(
                    "No pick is guaranteed to win. Only bet what you can afford to lose.",
                    style = MaterialTheme.typography.labelMedium, color = TextMuted
                )
            }
        }
    }
}

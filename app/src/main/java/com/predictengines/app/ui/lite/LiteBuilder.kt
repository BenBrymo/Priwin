package com.predictengines.app.ui.lite

import com.predictengines.app.ui.theme.BrandPrimaryText
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import com.predictengines.app.ui.theme.OutlineSubtle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.Bet
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.data.SlipShare
import com.predictengines.app.data.Slips
import com.predictengines.app.data.TopPick
import com.predictengines.app.data.Trends
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.screens.LocalBetActions
import com.predictengines.app.ui.screens.legChance
import com.predictengines.app.ui.screens.shareImages
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import kotlin.random.Random

/** The most picks a built slip can hold. */
private const val MAX_PICKS = 50

/** One pick in the mix, with the list it came from. */
class MixPick(val source: String, val listLabel: String, val tp: TopPick) {
    val game: String get() = "${tp.leagueId}|${tp.date}|${tp.home}|${tp.away}"
    val id: String get() = "$source|$game|${tp.pick.key}"
}

/** What the Build a Slip screen is holding; lives in LiteRoot so the mix survives switching tabs. */
class MixerState {
    var size by mutableStateOf(5)
    var items by mutableStateOf<List<MixPick>>(emptyList())
    var locked by mutableStateOf(setOf<String>())
    var poolKey by mutableStateOf<Any?>(null)
}


/** This week's picks from every list Priwin Picks shows, one pick per game. */
internal fun mixPool(state: AppUiState, qualified: Map<String, Set<Int>>, skip: Set<String> = emptySet()): List<MixPick> {
    val seen = HashSet<String>()
    val out = ArrayList<MixPick>()
    val today = java.time.LocalDate.now()
    val last = today.plusDays(6) // the next 7 days, so the mix does not run dry late in the week
    for ((label, source) in com.predictengines.app.data.LiteLists.ALL) {
        if (source !in qualified) continue // every list Priwin Picks shows is in the mix, proven or not
        val picks = com.predictengines.app.data.LiteLists.picksOf(state, source)
        picks.filter { !com.predictengines.app.data.DateUtils.isPlayed(it.date, it.time) && com.predictengines.app.data.DateUtils.parse(it.date)?.let { d -> !d.isBefore(today) && !d.isAfter(last) } == true }
            .forEach { tp -> val m = MixPick(source, label, tp); if (seen.add(m.game)) out += m }
    }
    return out
}

/** Fills [size] places: kept picks stay, the rest are drawn at random, taking turns between the lists, one pick per game. */
internal fun mixDraw(pool: List<MixPick>, size: Int, keep: List<MixPick>, avoid: Set<String> = emptySet(), rnd: Random = Random.Default): List<MixPick> {
    val used = HashSet<String>(keep.map { it.game }); used += avoid
    val byList = pool.groupBy { it.source }.mapValues { e -> e.value.shuffled(rnd).toMutableList() }
    val order = byList.keys.shuffled(rnd)
    val fresh = ArrayList<MixPick>()
    var moved = true
    while (keep.size + fresh.size < size && moved) {
        moved = false
        for (s in order) {
            if (keep.size + fresh.size >= size) break
            val l = byList[s] ?: continue
            while (l.isNotEmpty() && l.first().game in used) l.removeAt(0)
            if (l.isNotEmpty()) { val m = l.removeAt(0); used += m.game; fresh += m; moved = true }
        }
    }
    return fresh
}

private fun MixerState.shuffle(pool: List<MixPick>) {
    val kept = items.filter { it.id in locked }
    val fresh = mixDraw(pool, size, kept).toMutableList()
    val next = ArrayList<MixPick>()
    items.forEach { if (it.id in locked) next += it else if (fresh.isNotEmpty()) next += fresh.removeAt(0) }
    next += fresh
    items = next.take(size)
}

private fun MixerState.swap(pool: List<MixPick>, index: Int) {
    val old = items.getOrNull(index) ?: return
    val others = items.filterIndexed { i, _ -> i != index }
    val repl = mixDraw(pool, others.size + 1, others, avoid = setOf(old.game)).firstOrNull() ?: return
    items = items.toMutableList().also { it[index] = repl }
    locked = locked - old.id
}

private fun asBet(items: List<MixPick>): Bet {
    val legs = items.map { m ->
        val tp = m.tp
        Bet.Leg(tp.leagueId, tp.leagueName, tp.date, tp.time, tp.home, tp.away, tp.homeDisplay, tp.awayDisplay, tp.pick.key, com.predictengines.app.data.LiteLabels.clean(tp.pick.label.substringBefore(" · ")), m.source)
    }
    return Bet(
        id = "mix#" + items.joinToString(",") { it.id }.hashCode(), title = "Build a Slip · ${items.size} picks",
        source = "Combined", addedAt = System.currentTimeMillis(), legs = legs
    )
}

/** Build a Slip: your own slip from this week's picks of every list. Shuffle, lock what you like, swap what you don't. */
@Composable
fun LiteBuilderScreen(state: AppUiState, insights: LiteInsights?, mixer: MixerState, onOpenPick: (TopPick) -> Unit) {
    val qualified = insights?.qualified ?: emptyMap()
    val pool = remember(state.trendPicks, state.handicapPicks, state.cornerPicks, state.listRates, qualified, state.liteListModes, state.topPicks, state.over15Picks, state.kornerPicks, state.cardPicks, state.bookingPicks, state.over25Picks, state.under25Picks, state.ggPicks, state.winDrawPicks, state.totalCornerPicks) { mixPool(state, qualified, insights?.unproven ?: emptySet()) }
    // a new week or a data update gives a new pool: start over; otherwise keep what the user built
    LaunchedEffect(pool) {
        val key = pool.map { it.id }
        if (mixer.poolKey != key) {
            mixer.poolKey = key
            mixer.locked = emptySet()
            mixer.items = mixDraw(pool, mixer.size, emptyList())
        }
    }
    val ctx = LocalContext.current
    val bets = LocalBetActions.current
    val cur = mixer.items
    val bet = remember(cur) { if (cur.isEmpty()) null else asBet(cur) }
    val added = bet != null && bets?.added?.contains(bet.id) == true

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Text("Build a Slip", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text("Your own mix of this week's picks, taken from every list.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        item {
            val most = pool.size.coerceAtMost(MAX_PICKS)
            if (most >= 3) {
                val n = mixer.size.coerceIn(2, most)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Picks in your slip", style = MaterialTheme.typography.titleSmall, color = TextSecondary, modifier = Modifier.weight(1f))
                    Text("$n", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = WinGreen)
                }
                androidx.compose.material3.Slider(
                    value = n.toFloat(), valueRange = 2f..most.toFloat(), steps = if (most <= 20) (most - 3).coerceAtLeast(0) else 0,
                    onValueChange = { v ->
                        val k = Math.round(v)
                        if (k != mixer.size) {
                            mixer.size = k
                            if (cur.size > k) {
                                // cut from the end, keeping locked picks first
                                val ids = (cur.filter { it.id in mixer.locked } + cur.filter { it.id !in mixer.locked }).take(k).map { it.id }.toSet()
                                mixer.items = cur.filter { it.id in ids }
                            } else mixer.items = cur + mixDraw(pool, k, cur)
                        }
                    },
                    colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = WinGreen, activeTrackColor = WinGreen)
                )
            }
        }
        if (pool.isEmpty()) {
            item {
                AppCard(
                    title = if (state.topPicksLoading || insights == null) "Getting the picks ready..." else "No picks to mix yet",
                    subtitle = if (state.topPicksLoading || insights == null) "One moment..." else "This week's picks will show here once the lists have slips that meet our standard.",
                    accentColor = IndigoPrimary
                ) {}
            }
            return@LazyColumn
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PrimaryButton(text = "Re-mix", onClick = { mixer.shuffle(pool) }, modifier = Modifier.weight(1f))
                Spacer(Modifier.padding(4.dp))
                if (mixer.locked.isNotEmpty()) TextButton(onClick = { mixer.locked = emptySet() }) { Text("Unlock all", color = BrandPrimaryText) }
            }
            if (cur.size < mixer.size) Text(
                "Only ${cur.size} games are available this week.", style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.padding(top = 6.dp)
            )
        }
        item {
            var topIdx by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
            val n = mixer.items.size
            val idx = if (n == 0) 0 else topIdx.coerceIn(0, n - 1)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(250.dp), contentAlignment = Alignment.TopCenter) {
                    for (depth in minOf(2, n - 1) downTo 0) {
                        val i = (idx + depth) % n
                        val pick = mixer.items[i]
                        androidx.compose.runtime.key(pick.id) {
                            StackCard(
                                pick = pick, depth = depth, locked = pick.id in mixer.locked,
                                onOpen = { onOpenPick(pick.tp) },
                                onLock = { mixer.locked = if (pick.id in mixer.locked) mixer.locked - pick.id else mixer.locked + pick.id },
                                onSwap = { mixer.swap(pool, i) },
                                onGone = { topIdx = (idx + 1) % n }
                            )
                        }
                    }
                }
                Text(
                    "Pick ${idx + 1} of $n · swipe the top card to see the next",
                    style = MaterialTheme.typography.labelMedium, color = TextMuted
                )
            }
        }
        if (bet != null) item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (bets != null) {
                    if (added) OutlinedButton(onClick = { bets.toggle(bet) }) { Text("Added ✓", color = BrandPrimaryText) }
                    else PrimaryButton(text = "Add to bet", onClick = { bets.toggle(bet) })
                }
                TextButton(onClick = {
                    fun result(m: MixPick) = state.marks[PredictionRecord.idOf(m.tp.leagueId, m.tp.date, m.tp.home, m.tp.away, m.source, m.tp.pick.key)]?.correct
                    val legs = cur.mapIndexed { i, m ->
                        SlipShare.LegLine(
                            i + 1, "${m.tp.homeDisplay} v ${m.tp.awayDisplay}", com.predictengines.app.data.LiteLabels.clean(m.tp.pick.label.substringBefore(" · ")),
                            m.listLabel + " · " + m.tp.leagueName + " · " + DateUtils.kickoffLabelWithYear(m.tp.date, m.tp.time), result(m)
                        )
                    }
                    shareImages(ctx, "Build a Slip", "", listOf(SlipShare.Block("My slip · ${cur.size} picks", "Mixed from this week's lists", legs)))
                }) { Text("Bookmark slip", color = BrandPrimaryText) }
            }
            Text(
                "Tip: lock the games you like, then Re-mix to change the rest.",
                style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}


/** One card of the deck. Only the top card (depth 0) can be dragged; a swipe sends it to the back of the deck. */
@Composable
private fun StackCard(pick: MixPick, depth: Int, locked: Boolean, onOpen: () -> Unit, onLock: () -> Unit, onSwap: () -> Unit, onGone: () -> Unit) {
    val tp = pick.tp
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val offset = remember { androidx.compose.animation.core.Animatable(0f) }
    val d by androidx.compose.animation.core.animateFloatAsState(depth.toFloat(), androidx.compose.animation.core.tween(260), label = "deck")
    val gone = LocalDensity.current.run { 110.dp.toPx() }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(214.dp)
            .graphicsLayer {
                translationX = if (depth == 0) offset.value else 0f
                translationY = d * 16.dp.toPx()
                val sc = 1f - 0.06f * d; scaleX = sc; scaleY = sc
                alpha = 1f - 0.25f * d
                rotationZ = if (depth == 0) offset.value / 40f else 0f
            }
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.verticalGradient(listOf(Color(0xFF1F3B2C), Color(0xFF16181F))))
            .border(if (locked) 2.dp else 1.dp, if (locked) WinGreen else OutlineSubtle, RoundedCornerShape(24.dp))
            .then(
                if (depth != 0) Modifier else Modifier
                    .clickable { onOpen() }
                    .pointerInput(pick.id) {
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                scope.launch {
                                    if (Math.abs(offset.value) > gone) {
                                        offset.animateTo(if (offset.value > 0) 1400f else -1400f, androidx.compose.animation.core.tween(180))
                                        onGone()
                                        offset.snapTo(0f)
                                    } else offset.animateTo(0f, androidx.compose.animation.core.spring())
                                }
                            },
                            onDragCancel = { scope.launch { offset.animateTo(0f) } },
                            onHorizontalDrag = { change, amount -> change.consume(); scope.launch { offset.snapTo(offset.value + amount) } }
                        )
                    }
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(pick.listLabel, style = MaterialTheme.typography.labelMedium, color = WinGreen, modifier = Modifier.weight(1f))
            if (depth == 0) {
                IconButton(onClick = onLock) {
                    Icon(if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen, contentDescription = if (locked) "Unlock this pick" else "Lock this pick", tint = if (locked) WinGreen else TextMuted)
                }
                IconButton(onClick = onSwap) { Icon(Icons.Filled.Refresh, contentDescription = "Swap this pick", tint = TextSecondary) }
            }
        }
        Column {
            Text("${tp.homeDisplay} v ${tp.awayDisplay}", style = MaterialTheme.typography.titleLarge, color = TextPrimary, maxLines = 2)
            Spacer(Modifier.height(6.dp))
            Text(com.predictengines.app.data.LiteLabels.clean(tp.pick.label.substringBefore(" · ")), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = WinGreen)
        }
        Text(tp.leagueName + " · " + DateUtils.kickoffLabelWithYear(tp.date, tp.time), style = MaterialTheme.typography.labelMedium, color = TextMuted)
    }
}

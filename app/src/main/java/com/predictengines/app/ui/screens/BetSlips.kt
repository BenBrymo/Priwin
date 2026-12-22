@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
package com.predictengines.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.background
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.relocation.bringIntoViewRequester
import kotlinx.coroutines.launch
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.predictengines.app.data.Bet
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.predictengines.app.data.ReportBuilder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.PerformanceReport
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.data.Slips
import com.predictengines.app.data.TopPick
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.util.Locale

/** Lets a slip card add itself to My Bets (Priwin Picks only; null elsewhere). [added] holds the ids already in My Bets. */
class BetActions(val added: Set<String>, val toggle: (Bet) -> Unit)

val LocalBetActions = compositionLocalOf<BetActions?> { null }

private fun sourceName(source: String) = if (com.predictengines.app.data.CustomLists.isCopy(source)) (com.predictengines.app.data.CustomLists.byId(source)?.name ?: "Copy") else if (source == com.predictengines.app.data.Trends.SOURCE) "Best mix" else com.predictengines.app.data.ListPicksStore.label(source)

/** The slip as a trackable bet, with an id that stays the same for the same games and picks. */
private fun slipBet(slip: Slips.Slip, source: String): Bet {
    // games that have already started cannot be bet on, so they are left out of the bet (the id still comes from the whole slip)
    val open = slip.legs.filter { !DateUtils.hasStarted(it.pick.date, it.pick.time) }
    val ids = slip.legs.map { it.pick.let { tp -> PredictionRecord.idOf(tp.leagueId, tp.date, tp.home, tp.away, source, tp.pick.key) } }
    val week = com.predictengines.app.data.ReportBuilder.weekStartOf(slip.legs.first().pick.date)
    val weekText = week?.let { " · week of ${it.dayOfMonth} ${it.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())}" } ?: ""
    return Bet(
        id = "$source#${ids.joinToString(",").hashCode()}",
        title = "${sourceName(source)} · Slip ${slip.number}$weekText",
        source = source, addedAt = System.currentTimeMillis(),
        legs = open.map { l ->
            val tp = l.pick
            Bet.Leg(tp.leagueId, tp.leagueName, tp.date, tp.time, tp.home, tp.away, tp.homeDisplay, tp.awayDisplay, tp.pick.key, com.predictengines.app.data.LiteLabels.clean(tp.pick.label.substringBefore(" · ")))
        }
    )
}

private fun pct(v: Double): String = if (v < 1.0) "under 1%" else "${Math.round(v)}%"

/** How often a pick of this kind has landed: the pick's own Trend record, else its list's Report row for the market, else all lists'. */
internal fun legChance(state: AppUiState, list: String, tp: TopPick): Pair<Double, Double>? {
    if (tp.pick.hit > 0) return tp.pick.hit to tp.pick.hitSafe
    val name = PerformanceReport.keyName(tp.pick.key)
    for (l in listOf(list, PerformanceReport.ALL_LISTS)) {
        val t = state.listRates[l]?.get(name)
        if (t != null && t.total >= PerformanceReport.MIN_MARKET) return t.rate to t.adjusted
    }
    return null
}

/** Slips built once and reused while the picks and the hit rates stay the same, so a list redrawing does not rebuild them. */
private object SlipCache {
    private val store = HashMap<String, Triple<Any, List<Pair<Int, TopPick>>, List<Slips.Slip>>>()

    fun slips(key: String, ranked: List<Pair<Int, TopPick>>, rates: Any, build: () -> List<Slips.Slip>): List<Slips.Slip> {
        store[key]?.let { if (it.first === rates && it.second == ranked) return it.third }
        val built = build()
        if (store.size > 300) store.clear()
        store[key] = Triple(rates, ranked, built)
        return built
    }
}

private val histCache = HashMap<String, Triple<Any, Any, com.predictengines.app.data.FlexPlan.History>>()

/** The flex record of a list, worked out again only when the picks or the marks change. */
internal fun flexHistoryCached(state: AppUiState, source: String): com.predictengines.app.data.FlexPlan.History {
    histCache[source]?.let { (e, m, h) -> if (e === state.listEntries && m === state.marks) return h }
    val h = com.predictengines.app.data.FlexPlan.history(state, source)
    histCache[source] = Triple(state.listEntries, state.marks, h)
    return h
}

/** One slip card per Flex-plan slip of a week's list (one pick per game). */
/** The list the slips sit in, and the key of the list item holding the slip being drawn (so "Hide slip" can scroll to the right place). */
internal val LocalSlipList = androidx.compose.runtime.staticCompositionLocalOf<androidx.compose.foundation.lazy.LazyListState?> { null }
internal val LocalSlipKey = androidx.compose.runtime.staticCompositionLocalOf<String?> { null }

internal fun LazyListScope.slipItems(
    keyBase: String, ranked: List<Pair<Int, TopPick>>, listName: String, source: String,
    state: AppUiState, onOpen: (TopPick) -> Unit, weekTitle: String = "", only: Set<Int>? = null
) {
    val slips = SlipCache.slips(keyBase, ranked, state.listRates) { Slips.build(ranked) { legChance(state, listName, it) } }.filter { only == null || it.number in only }
    if (slips.isNotEmpty() && !com.predictengines.app.BuildConfig.LITE) item(key = "share_${keyBase}") {
        val shareTitle = if (source == listName || listName == PerformanceReport.ALL_LISTS) source else listName
        SlipShareRow(if (com.predictengines.app.BuildConfig.LITE) sourceName(shareTitle) else shareTitle, weekTitle, slips, source, state, withText = !com.predictengines.app.BuildConfig.LITE)
    }
    slips.forEach { s ->
        item(key = "slip_${keyBase}_${s.number}") {
            androidx.compose.runtime.CompositionLocalProvider(LocalSlipKey provides "slip_${keyBase}_${s.number}") { BetSlipCard(s, source, state, onOpen, listName) }
        }
    }
}

/**
 * Flex plan (Priwin Picks): the week's games cut into slips of about 25 to 30, each with the flex suggested by the list's record,
 * then every game on one big slip as the riskier option.
 */
internal fun LazyListScope.flexItems(
    keyBase: String, ranked: List<Pair<Int, TopPick>>, listName: String, source: String,
    state: AppUiState, history: com.predictengines.app.data.FlexPlan.History, onOpen: (TopPick) -> Unit
) {
    val seen = HashSet<String>()
    val legs = ranked.filter { (_, tp) -> seen.add("${tp.leagueId}|${tp.date}|${tp.home}|${tp.away}") }
        .map { (rank, tp) -> legChance(state, listName, tp).let { c -> Slips.Leg(rank, tp, c?.first, c?.second) } }
    if (legs.isEmpty()) return
    val suggested = history.suggested()
    val mine = com.predictengines.app.data.FlexPlan.manual[source]
    val rate = com.predictengines.app.data.FlexPlan.hitRate(state, source)
    val sizes = com.predictengines.app.data.FlexPlan.sizes(legs.size)
    // the automatic cut, and the arrangement made by hand in Priwin (this week only), if there is one
    val week = ReportBuilder.weekStartOf(legs.first().pick.date)?.toString() ?: ""
    var f0 = 0
    val autoParts = sizes.map { n -> legs.subList(f0, f0 + n).also { f0 += n } }
    val layout = com.predictengines.app.data.SlipLayout.current(source, week)
    val (arranged, outLegs) = if (layout != null) com.predictengines.app.data.SlipLayout.arrange(layout, legs) else (autoParts to emptyList<Slips.Leg>())
    // Priwin Picks: when Priwin switched some slips off, only the shared slips are shown, each with its original number
    val sharedPub = if (com.predictengines.app.BuildConfig.LITE) com.predictengines.app.data.SlipSharing.current(source, week) else null
    val byKeyAll = legs.associateBy { com.predictengines.app.data.SlipLayout.keyOf(it.pick) }
    val parts = if (sharedPub != null) sharedPub.slips.map { (_, ks) -> ks.mapNotNull { byKeyAll[it] } } else arranged
    // the number Priwin gave each slip (flex numbers set by hand follow it)
    val origNumbers = if (sharedPub != null) sharedPub.slips.map { it.first } else parts.indices.map { it + 1 }
    // Priwin Picks counts the slips it shows from 1, whatever number they had in Priwin
    val numbers = if (com.predictengines.app.BuildConfig.LITE) parts.indices.map { it + 1 } else origNumbers
    val totalSlips = sharedPub?.total ?: parts.size
    val editing = !com.predictengines.app.BuildConfig.LITE && com.predictengines.app.data.SlipLayout.editing[source] == true
    fun baseLayout() = layout ?: com.predictengines.app.data.SlipLayout.Layout(week, autoParts.map { p -> p.map { com.predictengines.app.data.SlipLayout.keyOf(it.pick) } }, emptyList())
    fun change(l: com.predictengines.app.data.SlipLayout.Layout) = com.predictengines.app.data.SlipLayout.put(source, l)
    // a longer slip gets a bigger flex: worked out from the list's own hit rate (your own number, when set, wins)
    fun listFlexOf(n: Int): Int? = mine ?: com.predictengines.app.data.FlexPlan.flexFor(n, rate) ?: suggested ?: (if (com.predictengines.app.BuildConfig.LITE) null else 3)
    // a number set on one slip wins over the list's number (set in Priwin; Priwin Picks gets them with the data pack)
    fun slipKey(i: Int) = "$source#$i"
    fun slipMine(i: Int): Int? = com.predictengines.app.data.FlexPlan.manual[slipKey(i)]
    fun flexOf(n: Int, i: Int = 0): Int? = slipMine(i) ?: listFlexOf(n)
    val flex = listFlexOf(parts.firstOrNull()?.size ?: legs.size)
    val shownLegs = parts.flatten()
    item(key = "flexhead_$keyBase") {
        val foldCtx2 = androidx.compose.ui.platform.LocalContext.current
        val foldKeys = numbers.map { SlipFold.key(source, it, false) } + (if (parts.size > 1) listOf(SlipFold.key(source, 1, true)) else emptyList())
        val allHidden = foldKeys.all { SlipFold.isHidden(foldCtx2, it) }
        if (!com.predictengines.app.BuildConfig.LITE) {
            if (state.listsRefreshing) {
                androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
                Text(state.loadStep.ifBlank { "Refreshing all weeks…" }, style = MaterialTheme.typography.labelMedium, color = TextMuted)
            }
            TextButton(enabled = !state.listsRefreshing, onClick = { com.predictengines.app.data.ListRefresh.run?.invoke() }) { Text(if (state.listsRefreshing) "Refreshing…" else "Refresh all weeks ⟳", color = TextMuted) }
        }
        TextButton(onClick = { foldKeys.forEach { SlipFold.set(foldCtx2, it, !allHidden) } }) { Text(if (allHidden) "Show all slips ▼" else "Hide all slips ▲", color = TextMuted) }
        if (!com.predictengines.app.BuildConfig.LITE) {
            // games of this list that are played but have no result: the list's record is not final until they are added
            val needing = shownLegs.map { it.pick }.filter { tp ->
                DateUtils.isPlayed(tp.date, tp.time) && PredictionRecord.markOf(state.marks, tp.leagueId, tp.date, tp.home, tp.away, source, tp.pick.key)?.correct == null
            }.distinctBy { "${it.leagueId}|${it.date}|${it.home}|${it.away}" }
            if (needing.isNotEmpty()) {
                var showNeeding by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
                com.predictengines.app.ui.components.AppCard(accentColor = DrawAmber) {
                    Text("Results needed: ${needing.size} ${if (needing.size == 1) "game" else "games"}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = DrawAmber)
                    Text("These games were played but have no result yet. This list's record is not final until you add them.", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                    TextButton(onClick = { com.predictengines.app.data.ListRefresh.check?.invoke(needing) }) { Text("Check all results", color = WinGreen) }
                    TextButton(onClick = { showNeeding = !showNeeding }) { Text(if (showNeeding) "Hide the games ▲" else "Show the games ▼", color = TextMuted) }
                    if (showNeeding) {
                        needing.forEach { tp -> Text("${tp.leagueName} · ${tp.home} v ${tp.away} · ${tp.date}", style = MaterialTheme.typography.bodySmall, color = TextPrimary) }
                        needing.groupBy { it.leagueId }.forEach { (id, games) ->
                            TextButton(onClick = { com.predictengines.app.data.ResultsNeeded.open?.invoke(id) }) { Text("Add results · ${games.first().leagueName} (${games.size})", color = com.predictengines.app.ui.theme.WinGreen) }
                        }
                    }
                }
            }
        }
        if (!com.predictengines.app.BuildConfig.LITE && com.predictengines.app.data.ListChoices.paused(source) && com.predictengines.app.data.ListChoices.pending.isNotEmpty()) {
            com.predictengines.app.ui.components.PrimaryButton(text = "Finished picks edit (${com.predictengines.app.data.ListChoices.pending.size} edited)", onClick = { com.predictengines.app.data.ListChoices.onFinish?.invoke() })
        }
        if (!com.predictengines.app.BuildConfig.LITE && !com.predictengines.app.data.CustomLists.isCopy(source)) {
            val keysNow = arranged.map { p -> p.map { com.predictengines.app.data.SlipLayout.keyOf(it.pick) } }
            androidx.compose.runtime.SideEffect { com.predictengines.app.data.SlipSharing.sync(source, week, keysNow) }
        }
        AppCard(
            title = "Flex plan",
            subtitle = when {
                com.predictengines.app.BuildConfig.LITE -> "A flex lets a slip still win when a few of its games lose. Each slip shows its own flex number."
                flex == null -> "Not enough record yet to suggest a flex for this list. Set one below."
                mine != null -> "Your flex $mine on every slip: a slip still wins when $mine or fewer of its games lose" + (if (suggested != null) " (suggested $suggested)" else "")
                rate != null -> "The flex grows with the slip size, from this list's ${Math.round(rate * 100)}% hit rate: " +
                    (parts.map { it.size }.distinct() + listOf(shownLegs.size)).distinct().sorted().joinToString(", ") { n -> "$n games: flex ${com.predictengines.app.data.FlexPlan.flexFor(n, rate)}" } +
                    ". A bigger flex wins more often but pays less."
                else -> "Suggested flex $flex: a slip still wins when $flex or fewer of its games lose"
            },
            accentColor = DrawAmber
        ) {
            if (!com.predictengines.app.BuildConfig.LITE) {
                FlexStepper(source, flex ?: 3, suggested, isMine = mine != null, resetLabel = "Use suggested")
                Text("This number is for every slip of the list. Use the − and + under a slip to change just that slip.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)) {
                    if (editing) {
                        TextButton(onClick = { change(com.predictengines.app.data.SlipLayout.addSlip(baseLayout())) }) { Text("Add slip") }
                        SplitButton(shownLegs.size) { counts ->
                            val keys = shownLegs.map { com.predictengines.app.data.SlipLayout.keyOf(it.pick) }
                            change(baseLayout().copy(slips = com.predictengines.app.data.SlipLayout.cut(keys, counts)))
                        }
                        TextButton(onClick = { com.predictengines.app.data.SlipLayout.editing[source] = false }) { Text("Done", color = WinGreen) }
                    } else TextButton(onClick = { change(baseLayout()); com.predictengines.app.data.SlipLayout.editing[source] = true }) { Text("Edit slips") }
                    if (!editing && !com.predictengines.app.data.CustomLists.isCopy(source)) CopyButton { name ->
                        val CL = com.predictengines.app.data.CustomLists
                        val SL = com.predictengines.app.data.SlipLayout
                        val FP = com.predictengines.app.data.FlexPlan
                        val c = CL.create(name, source, week, shownLegs.map { SL.keyOf(it.pick) to it.pick.pick.key })
                        val cs = CL.sourceOf(c.id)
                        // the copy starts with the same slips and flex numbers as the list (a number is always set, so Priwin Picks can show it)
                        SL.put(cs, com.predictengines.app.data.SlipLayout.Layout(week, parts.map { p -> p.map { SL.keyOf(it.pick) } }, emptyList()))
                        FP.setManual(cs, mine ?: flex ?: 3)
                        for (i in 0..parts.size) FP.manual["$source#$i"]?.let { FP.setManual("$cs#$i", it) }
                    }
                    if (layout != null) TextButton(onClick = { com.predictengines.app.data.SlipLayout.reset(source); com.predictengines.app.data.SlipLayout.editing[source] = false }) { Text("Back to automatic", color = TextMuted) }
                }
                if (layout != null) Text("Arranged by hand for this week. Priwin Picks shows the same slips after you publish the data pack.", style = MaterialTheme.typography.labelSmall, color = WinGreen)
            }
        }
    }
    if (flex == null) return
    parts.forEachIndexed { i, part ->
        if (part.isEmpty() && !editing) return@forEachIndexed
        val n = part.size
        val no = numbers[i]
        val proNo = origNumbers[i]
        item(key = "flex_${keyBase}_$i") {
            androidx.compose.runtime.CompositionLocalProvider(LocalSlipKey provides "flex_${keyBase}_$i") {
            Column {
                if (part.isNotEmpty()) BetSlipCard(Slips.Slip(no, part, n), source, state, onOpen, listName, flex = flexOf(n, proNo), titleOverride = if (com.predictengines.app.BuildConfig.LITE) "Slip $no · $n picks" else "Part $no of $totalSlips · $n picks")
                else Text("Part $no of $totalSlips · empty", style = MaterialTheme.typography.titleSmall, color = TextMuted)
                if (!com.predictengines.app.BuildConfig.LITE && n > 0) FlexStepper(slipKey(no), flexOf(n, no) ?: 3, listFlexOf(n), isMine = slipMine(no) != null, resetLabel = "Use list flex")
                if (!com.predictengines.app.BuildConfig.LITE && n > 0 && !com.predictengines.app.data.CustomLists.isCopy(source)) {
                    val SS = com.predictengines.app.data.SlipSharing
                    val on = !SS.isOff(source, week, no)
                    androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                        androidx.compose.material3.Switch(checked = on, onCheckedChange = { SS.setOff(source, week, no, !it) })
                        Text(if (on) "Shared with Priwin Picks" else "Not shared (left out of Priwin Picks and the early pack)", style = MaterialTheme.typography.labelMedium, color = if (on) WinGreen else DrawAmber, modifier = Modifier.padding(start = 8.dp))
                    }
                }
                if (editing) SlipEditor(part, i, parts.size, onChange = { f -> change(f(baseLayout())) })
            }
            }
        }
    }
    if (!com.predictengines.app.BuildConfig.LITE && outLegs.isNotEmpty()) item(key = "flexout_$keyBase") {
        AppCard(title = "Removed (${outLegs.size})", subtitle = "These games are removed from this list. Undo brings one back.", accentColor = TextMuted) {
            outLegs.forEach { lg ->
                androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${lg.pick.homeDisplay} v ${lg.pick.awayDisplay}", style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                    TextButton(onClick = { change(com.predictengines.app.data.SlipLayout.moveTo(baseLayout(), com.predictengines.app.data.SlipLayout.keyOf(lg.pick), parts.lastIndex)) }) { Text("Undo", color = WinGreen) }
                }
            }
        }
    }
    if (parts.size > 1) item(key = "flexall_$keyBase") {
        val all = Slips.Slip(1, shownLegs, shownLegs.size)
        // Sportybet gives a big slip a flex of 3, so the all-games slip uses 3 (a number set by hand wins)
        val allFlex = slipMine(0) ?: 3
        androidx.compose.runtime.CompositionLocalProvider(LocalSlipKey provides "flexall_$keyBase") {
        Column {
            BetSlipCard(all, source, state, onOpen, listName, flex = allFlex, titleOverride = "All games on one slip · ${shownLegs.size} picks · riskier, bigger payout", splitExport = true)
            if (!com.predictengines.app.BuildConfig.LITE) FlexStepper(slipKey(0), allFlex, 3, isMine = slipMine(0) != null, resetLabel = "Use Sportybet's")
        }
        }
    }
}

/** Priwin: type how many games go in each slip, e.g. "30, 20". It only saves when the numbers add up to the games of the list. */
@Composable
private fun SplitButton(total: Int, onSplit: (List<Int>) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    TextButton(onClick = { open = true }) { Text("Split by numbers") }
    if (!open) return
    val counts = text.split(',', ' ', ';').mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }
    val sum = counts.sum()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Split into slips") },
        text = {
            Column {
                Text("This list has $total games. Type how many games go in each slip, separated by commas. Example: 30, 20")
                androidx.compose.material3.OutlinedTextField(text, { text = it.filter { c -> c.isDigit() || c == ',' || c == ' ' }.take(60) }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                Text(
                    when {
                        counts.isEmpty() -> ""
                        sum == total -> "${counts.size} slips · all $total games used"
                        sum < total -> "${total - sum} games left to place"
                        else -> "${sum - total} too many"
                    },
                    style = MaterialTheme.typography.labelMedium, color = if (sum == total) WinGreen else DrawAmber, modifier = Modifier.padding(top = 6.dp)
                )
            }
        },
        confirmButton = { TextButton(enabled = counts.isNotEmpty() && sum == total, onClick = { open = false; onSplit(counts) }) { Text("Split", color = WinGreen) } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
    )
}

/** Priwin: arrows and a move menu for every game of one slip. [onChange] receives a function that edits the arrangement. */
@Composable
private fun SlipEditor(part: List<Slips.Leg>, slip: Int, slips: Int, onChange: ((com.predictengines.app.data.SlipLayout.Layout) -> com.predictengines.app.data.SlipLayout.Layout) -> Unit) {
    val L = com.predictengines.app.data.SlipLayout
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        part.forEach { lg ->
            val key = L.keyOf(lg.pick)
            var menu by remember { mutableStateOf(false) }
            var confirm by remember { mutableStateOf(false) }
            if (confirm) androidx.compose.material3.AlertDialog(
                onDismissRequest = { confirm = false },
                title = { Text("Remove this game?") },
                text = { Text("${lg.pick.homeDisplay} v ${lg.pick.awayDisplay} leaves this list, its slips and the 50 shared with Priwin Picks. The list fills up with the next game. You can undo it under Removed.") },
                confirmButton = { TextButton(onClick = { confirm = false; onChange { L.moveTo(it, key, -1) } }) { Text("Remove", color = LossRed) } },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${lg.pick.homeDisplay} v ${lg.pick.awayDisplay}", style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.weight(1f), maxLines = 1)
                TextButton(onClick = { onChange { L.shift(it, slip, key, -1) } }) { Text("▲") }
                TextButton(onClick = { onChange { L.shift(it, slip, key, 1) } }) { Text("▼") }
                Box {
                    TextButton(onClick = { menu = true }) { Text("Move") }
                    androidx.compose.material3.DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        for (t in 0 until slips) if (t != slip) androidx.compose.material3.DropdownMenuItem(text = { Text("To slip ${t + 1}") }, onClick = { menu = false; onChange { L.moveTo(it, key, t) } })
                        androidx.compose.material3.DropdownMenuItem(text = { Text("Remove from list", color = LossRed) }, onClick = { menu = false; confirm = true })
                    }
                }
            }
        }
    }
}

/** Lets the flex of a list's slips be set by hand; "Use suggested" goes back to the flex worked out from the list's record. */
@Composable
private fun FlexStepper(source: String, value: Int, suggested: Int?, isMine: Boolean, resetLabel: String = "Use suggested") {
    androidx.compose.foundation.layout.Row(
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(4.dp)
    ) {
        Text("Flex", style = MaterialTheme.typography.labelLarge, color = TextMuted)
        androidx.compose.material3.TextButton(
            onClick = { com.predictengines.app.data.FlexPlan.setManual(source, value - 1) }, enabled = value > 0
        ) { Text("−", style = MaterialTheme.typography.titleLarge) }
        Text("$value", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = if (isMine) WinGreen else TextPrimary)
        androidx.compose.material3.TextButton(
            onClick = { com.predictengines.app.data.FlexPlan.setManual(source, value + 1) }, enabled = value < com.predictengines.app.data.FlexPlan.MAX_MANUAL
        ) { Text("+", style = MaterialTheme.typography.titleLarge) }
        if (isMine && suggested != null) androidx.compose.material3.TextButton(onClick = { com.predictengines.app.data.FlexPlan.setManual(source, null) }) {
            Text("$resetLabel ($suggested)", color = WinGreen)
        } else if (isMine) androidx.compose.material3.TextButton(onClick = { com.predictengines.app.data.FlexPlan.setManual(source, null) }) {
            Text("Clear", color = TextMuted)
        }
    }
}

@Composable
private fun BetSlipCard(slip: Slips.Slip, source: String, state: AppUiState, onOpen: (TopPick) -> Unit, listName: String = source, flex: Int? = null, titleOverride: String? = null, splitExport: Boolean = false) {
    val strongHere = state.strongLeagues[listName].orEmpty()
    val twice: Map<String, String> = if (com.predictengines.app.BuildConfig.LITE) emptyMap() else com.predictengines.app.data.PlaysTwice.warned(state, listName)
    fun correct(tp: TopPick) = PredictionRecord.markOf(state.marks, tp.leagueId, tp.date, tp.home, tp.away, source, tp.pick.key)?.correct
    val played = slip.legs.map { DateUtils.isPlayed(it.pick.date, it.pick.time) }
    val allPlayed = played.all { it }
    val right = slip.legs.count { correct(it.pick) == true }
    val wrong = slip.legs.count { correct(it.pick) == false }
    val subtitle = when {
        flex != null && allPlayed && right + wrong > 0 -> "$wrong of ${right + wrong} settled picks lost · flex $flex " + if (wrong <= flex) "· slip landed" else "· slip lost"
        flex != null && wrong > flex -> "$wrong lost so far · flex $flex · slip lost"
        flex != null && com.predictengines.app.BuildConfig.LITE -> if (wrong > 0) "$wrong lost so far" else ""
        flex != null -> "Flex $flex: wins if $flex or fewer of these ${slip.legs.size} lose" + if (wrong > 0) " · $wrong lost so far" else ""
        wrong >= Slips.BAD_LOSSES && !allPlayed -> if (com.predictengines.app.BuildConfig.LITE) "$right right, $wrong lost so far · slip lost" else "$right right, $wrong lost so far · slip lost (${Slips.BAD_LOSSES}+ legs lost)"
        allPlayed && right + wrong > 0 -> "$right of ${right + wrong} settled picks right" + if (wrong == 0 && right == slip.legs.size) " · slip landed" else if (wrong > 0) " · slip lost ($wrong ${if (wrong == 1) "leg" else "legs"} lost)" else ""
        com.predictengines.app.BuildConfig.LITE -> com.predictengines.app.data.LiteLabels.slipTag(slip.chance)
        slip.chance != null -> "All ${slip.legs.size} land: about ${pct(slip.chance!!)}"
        else -> "No record yet for these picks, so no chance can be worked out"
    }
    val bets = LocalBetActions.current
    val haptic = LocalHapticFeedback.current
    val oddsKey = remember(slip, source) { com.predictengines.app.data.SlipOdds.keyOf(source, slip.legs.map { it.pick }) }
    val sportyOdds = com.predictengines.app.data.SlipOdds.odds[oddsKey]
    // the slip's flex and Sportybet odds travel with the bet; a flex win is paid like a normal win
    val endedCount = slip.legs.count { DateUtils.hasStarted(it.pick.date, it.pick.time) }
    val bet = remember(slip, source, flex, sportyOdds, endedCount) {
        val b = slipBet(slip, source)
        // the Sportybet odds are for the whole slip; with games left out they would be too high, so they are not filled in
        b.copy(flex = (flex ?: 0).coerceAtMost((b.legs.size - 1).coerceAtLeast(0)), odds = if (endedCount == 0) sportyOdds else null)
    }
    val added = bets?.added?.contains(bet.id) == true
    val foldCtx = androidx.compose.ui.platform.LocalContext.current
    val foldKey = SlipFold.key(source, slip.number, splitExport)
    val hidden = SlipFold.isHidden(foldCtx, foldKey)
    var query by remember(foldKey) { mutableStateOf("") }
    val legsShown = if (hidden) emptyList() else slip.legs.filter { l -> query.isBlank() || l.pick.homeDisplay.contains(query.trim(), true) || l.pick.awayDisplay.contains(query.trim(), true) }
    val foldScope = androidx.compose.runtime.rememberCoroutineScope()
    val topRequester = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    val slipList = LocalSlipList.current
    val slipKey = LocalSlipKey.current
    Box(
        (if (bets == null) Modifier else Modifier.pointerInput(bet.id) {
            detectTapGestures(onLongPress = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); bets.toggle(bet) })
        }).bringIntoViewRequester(topRequester)
    ) {
    if (com.predictengines.app.BuildConfig.LITE && flex != null) FlexTag(flex, Modifier.align(Alignment.TopEnd).offset(x = (-10).dp, y = (-8).dp).zIndex(1f))
    AppCard(
        title = titleOverride ?: ("Slip ${slip.number} · ${slip.legs.size} ${if (slip.legs.size == 1) "pick" else "picks"}" + if (slip.isShort) " (short slip)" else ""),
        subtitle = subtitle.ifBlank { null },
        accentColor = if (flex != null) (if (wrong > flex) LossRed else WinGreen) else if (wrong > 0) LossRed else WinGreen
    ) {
        // the hide / show button stays at the top of the slip in both states, so the slip does not jump away when it folds
        TextButton(onClick = { SlipFold.set(foldCtx, foldKey, !hidden) }) { Text(if (hidden) "Show slip ▼" else "Hide slip ▲", color = TextMuted) }
        if (!hidden && slip.legs.size >= 6) androidx.compose.material3.OutlinedTextField(
            value = query, onValueChange = { query = it.take(30) }, singleLine = true,
            label = { Text("Search a game in this slip") }, modifier = Modifier.fillMaxWidth(),
            trailingIcon = { if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Clear") } }
        )
        if (!hidden && query.isNotBlank() && legsShown.isEmpty()) Text("No game here matches \"${query.trim()}\".", style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
        legsShown.forEach { leg ->
            val tp = leg.pick
            val c = correct(tp)
            val gid = com.predictengines.app.data.ListChoices.id(source, tp)
            val edited = !com.predictengines.app.BuildConfig.LITE && gid in com.predictengines.app.data.ListChoices.pending
            val shownLabel = if (edited) state.listChoices[gid]?.let { k -> com.predictengines.app.data.ListChoices.apply(source, tp, k)?.pick?.label } ?: tp.pick.label else tp.pick.label
            Row(
                Modifier.fillMaxWidth().clickable { onOpen(tp) }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#${leg.rank}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextMuted, modifier = Modifier.width(40.dp))
                Column(Modifier.weight(1f)) {
                    Text("${tp.homeDisplay} v ${tp.awayDisplay}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                    Text(com.predictengines.app.data.LiteLabels.clean(shownLabel.substringBefore(" · ")), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = WinGreen)
                    EditTimeButton(tp.leagueId, tp.date, tp.homeDisplay, tp.awayDisplay, tp.time, small = true, mHome = tp.home, mAway = tp.away)
                    if (edited) Text("edited · list re-ranks when you press Finished picks edit", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = DrawAmber)
                    // Korners: the record behind the pick (e.g. 7/10), so it can be checked against the team's past games
                    if (!com.predictengines.app.BuildConfig.LITE && (source == com.predictengines.app.data.ListPicksStore.KORNERS || source == com.predictengines.app.data.ListPicksStore.CARDS || source == com.predictengines.app.data.ListPicksStore.BOOKINGS)) {
                        tp.pick.label.substringAfter(" · ", "").split("; ").filter { it.isNotBlank() }.forEach { why ->
                            Text("\uD83D\uDCCA $why", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = DrawAmber)
                        }
                        KornerOptions(tp, source, state.listChoices, state.listChoiceNotes)
                    }
                    Text(tp.leagueName + " · " + DateUtils.kickoffLabelWithYear(tp.date, tp.time), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    if (!com.predictengines.app.BuildConfig.LITE && com.predictengines.app.data.SlipLayout.keyOf(tp) in twice) Text("⚠ " + com.predictengines.app.data.PlaysTwice.message(twice[com.predictengines.app.data.SlipLayout.keyOf(tp)].orEmpty()), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = DrawAmber)
                    if (!com.predictengines.app.BuildConfig.LITE && tp.leagueId in strongHere) Text("Top league", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = WinGreen)
                    else if (!com.predictengines.app.BuildConfig.LITE && listName in com.predictengines.app.data.ListPicksStore.GROUPS) Text("Not proven yet · league doesn't meet the rule", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = DrawAmber)
                }
                when {
                    c == true || c == false -> {
                        val rctx = androidx.compose.ui.platform.LocalContext.current
                        val rt = com.predictengines.app.data.ResultText.text(rctx, state.extras, tp.leagueId, tp.date, tp.home, tp.away, tp.pick.key)
                        Column(horizontalAlignment = Alignment.End) {
                            Text(if (c == true) "✓" else "✗", style = MaterialTheme.typography.titleLarge, color = if (c == true) WinGreen else LossRed)
                            if (rt != null) Text(rt, style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                    DateUtils.hasStarted(tp.date, tp.time) && !DateUtils.isPlayed(tp.date, tp.time) && com.predictengines.app.BuildConfig.LITE -> Text("Not available", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = TextMuted)
                    DateUtils.isPlayed(tp.date, tp.time) -> Text("awaiting", style = MaterialTheme.typography.labelSmall, color = DrawAmber)
                    leg.hit != null && !com.predictengines.app.BuildConfig.LITE -> Text("${Math.round(leg.hit)}%", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                }
            }
            if (!com.predictengines.app.BuildConfig.LITE && c == null && DateUtils.isPlayed(tp.date, tp.time)) {
                val note = state.resultChecks["${tp.leagueId}|${tp.date}|${tp.home}|${tp.away}"]
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { com.predictengines.app.data.ListRefresh.check?.invoke(listOf(tp)) }) { Text("Check result", color = WinGreen) }
                    if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = DrawAmber, modifier = Modifier.weight(1f))
                }
            }
        }
        if (!hidden && !allPlayed && slip.chance != null && !com.predictengines.app.BuildConfig.LITE) {
            Spacer(Modifier.height(6.dp))
            Text(
                "All ${slip.legs.size} land: about ${pct(slip.chance!!)} (a cautious ${pct(slip.cautious ?: 0.0)}). Expect about ${"%.1f".format(Locale.US, slip.expected)} of ${slip.legs.size} to land." +
                    if (slip.withRecord < slip.legs.size) " ${slip.legs.size - slip.withRecord} picks have no record yet and are left out of that figure." else "",
                style = MaterialTheme.typography.labelMedium, color = TextPrimary
            )
            Text(
                (if (com.predictengines.app.BuildConfig.LITE) "Each % is how often that kind of pick has landed in our record; they are multiplied as if the games do not affect each other. One pick per game. Tap a pick for its analysis."
                else "Each % is how often that kind of pick has landed in your Report; they are multiplied as if the games do not affect each other. One pick per game. Tap a pick for its analysis."),
                style = MaterialTheme.typography.labelSmall, color = TextMuted
            )
        }
        if (!hidden) SlipOddsRow(oddsKey, sportyOdds, endedCount)
        if (!hidden) SlipCodeRow(oddsKey, com.predictengines.app.data.SlipCodes.codes[oddsKey], endedCount)
        if (!hidden && bets != null && endedCount < slip.legs.size) {
            Spacer(Modifier.height(6.dp))
            val ctx = androidx.compose.ui.platform.LocalContext.current
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (added) OutlinedButton(onClick = { bets.toggle(bet) }) { Text("Added ✓", color = WinGreen) }
                else com.predictengines.app.ui.components.PrimaryButton(text = "Add to bet", onClick = { bets.toggle(bet) })
                TextButton(onClick = {
                    if (splitExport && slip.legs.size > 30) {
                        // a very long slip is easier to read as two pictures
                        val first = (slip.legs.size + 1) / 2
                        val halves = listOf(slip.legs.take(first), slip.legs.drop(first))
                        val blocks = com.predictengines.app.data.SlipShare.blocks(halves.mapIndexed { i, l -> Slips.Slip(i + 1, l, l.size) }, ::correct)
                            .mapIndexed { i, b ->
                                val offset = if (i == 0) 0 else first
                                b.copy(title = "All games · part ${i + 1} of 2 · ${b.legs.size} picks", legs = b.legs.map { it.copy(n = it.n + offset) })
                            }
                        shareImages(ctx, sourceName(source), "", blocks)
                    } else shareImages(ctx, sourceName(source), "", com.predictengines.app.data.SlipShare.blocks(listOf(slip), ::correct))
                }) { Text("Bookmark slip", color = WinGreen) }
            }
        }
        if (!hidden) TextButton(onClick = {
            SlipFold.set(foldCtx, foldKey, true)
            // the slip folds up, so bring its top back into view instead of leaving the screen far below it
            val at = if (slipList != null && slipKey != null) slipList.layoutInfo.visibleItemsInfo.firstOrNull { it.key == slipKey }?.index else null
            foldScope.launch {
                kotlinx.coroutines.delay(80)
                // in a list: go to this slip's own place in the list, not wherever the shorter list now leaves the screen
                if (slipList != null && at != null) slipList.animateScrollToItem(at) else topRequester.bringIntoView()
            }
        }) { Text("Hide slip ▲", color = TextMuted) }
        if (!com.predictengines.app.BuildConfig.LITE && !hidden) {
            var saved by remember(foldKey) { mutableStateOf(false) }
            TextButton(onClick = { com.predictengines.app.data.SlipSnapshots.saveSlip(source, slip.number, slip.legs.map { it.pick }); saved = true }) { Text(if (saved) "Saved ✓" else "Save this slip", color = WinGreen) }
        }
    }
    }
}

/** Which slips are folded (hidden) by the user. Remembered between visits. */
internal object SlipFold {
    private val hidden = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    private var loaded = false
    private fun prefs(ctx: android.content.Context) = ctx.applicationContext.getSharedPreferences("slip_fold", android.content.Context.MODE_PRIVATE)
    fun key(source: String, number: Int, all: Boolean) = "$source|$number|" + if (all) "all" else "p"
    private fun load(ctx: android.content.Context) {
        if (loaded) return
        loaded = true
        try { prefs(ctx).getStringSet("hidden", emptySet()).orEmpty().forEach { hidden[it] = true } } catch (e: Throwable) { }
    }
    fun isHidden(ctx: android.content.Context, key: String): Boolean { load(ctx); return hidden[key] == true }
    fun set(ctx: android.content.Context, key: String, value: Boolean) {
        load(ctx)
        if (value) hidden[key] = true else hidden.remove(key)
        try { prefs(ctx).edit().putStringSet("hidden", hidden.keys.toSet()).apply() } catch (e: Throwable) { }
    }
}


/** A week card's flex check: the week's games cut into slips of about 25 to 30, how many games of each slip were wrong, and which flex would have landed. */
@Composable
internal fun FlexWeekLine(state: AppUiState, source: String, picks: List<TopPick>) {
    val lines = remember(picks, state.marks, state.listEntries, state.leagues, source) {
        val seen = HashSet<String>()
        val legs = picks.filter { seen.add("${it.leagueId}|${it.date}|${it.home}|${it.away}") }
        if (legs.size < 2) return@remember emptyList<String>()
        val sizes = com.predictengines.app.data.FlexPlan.sizes(legs.size)
        var from = 0
        val wrong = ArrayList<Int>()
        val done = ArrayList<Int>()
        for (n in sizes) {
            val chunk = legs.subList(from, from + n); from += n
            var w = 0; var d = 0
            for (p in chunk) {
                val m = PredictionRecord.markOf(state.marks, p.leagueId, p.date, p.home, p.away, source, p.pick.key)
                if (m != null) { d++; if (!m.correct) w++ }
            }
            wrong += w; done += d
        }
        val settled = done.sum()
        val out = ArrayList<String>()
        out += "Flex check: ${legs.size} games" + if (sizes.size == 1) ", one slip" else ", cut into ${sizes.size} slips"
        sizes.forEachIndexed { i, n ->
            out += "Slip ${i + 1} ($n games): " + if (done[i] == n) "${wrong[i]} wrong" else "${wrong[i]} wrong so far, ${done[i]} of $n finished"
        }
        if (settled == legs.size) {
            for (f in 1..3) {
                val bad = sizes.indices.filter { wrong[it] > f }
                out += "Flex $f: " + when {
                    bad.isEmpty() -> if (sizes.size == 1) "would have won" else "would have won all ${sizes.size} slips"
                    else -> "would have lost (" + bad.joinToString(" and ") { "slip ${it + 1} had ${wrong[it]} wrong" } + ")"
                }
            }
        } else {
            val hist = com.predictengines.app.data.FlexPlan.history(state, source)
            val sug = com.predictengines.app.data.FlexPlan.manual[source] ?: hist.suggested()
            if (sug != null && hist.weekCount > 0) out += "Suggested flex $sug (${hist.line(sug)})"
            else if (sug != null) out += "Suggested flex $sug"
        }
        out
    }
    lines.forEachIndexed { i, t ->
        Text(
            t, style = MaterialTheme.typography.labelSmall,
            fontWeight = if (i == 0 || t.startsWith("Flex") || t.startsWith("Suggested")) FontWeight.Bold else FontWeight.Normal,
            color = if (t.contains("would have lost")) LossRed else if (i == 0 || t.startsWith("Flex") || t.startsWith("Suggested")) WinGreen else TextMuted
        )
    }
}


/** Priwin: type the slip's Sportybet booking code. Priwin Picks: shows it with a Copy button when Priwin shared it. */
@Composable
private fun SlipCodeRow(key: String, value: String?, ended: Int = 0) {
    if (!com.predictengines.app.BuildConfig.LITE) {
        var text by remember(key) { mutableStateOf(value.orEmpty()) }
        androidx.compose.material3.OutlinedTextField(
            value = text,
            onValueChange = { t -> text = t.filter { c -> c.isLetterOrDigit() }.take(20).uppercase(); com.predictengines.app.data.SlipCodes.set(key, text) },
            label = { Text("Sportybet code (shared with Priwin Picks)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
        )
    } else if (!value.isNullOrBlank()) {
        val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
        var copied by remember(key) { mutableStateOf(false) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Column(Modifier.weight(1f)) {
                Text("$value · Sportybet code", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary)
                if (ended > 0 && !com.predictengines.app.BuildConfig.LITE) Text("$ended ${if (ended == 1) "game has" else "games have"} already started. Sportybet leaves started games out of the code.", style = MaterialTheme.typography.labelSmall, color = DrawAmber)
            }
            TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(value)); copied = true }) { Text(if (copied) "Copied" else "Copy", color = WinGreen) }
        }
    }
}

/** Priwin: type the slip's total odds from Sportybet. Priwin Picks: shows them when Priwin shared them. */
@Composable
private fun SlipOddsRow(key: String, value: Double?, ended: Int = 0) {
    fun fmt(v: Double) = if (v == Math.floor(v)) v.toLong().toString() else v.toString()
    if (!com.predictengines.app.BuildConfig.LITE) {
        var text by remember(key) { mutableStateOf(value?.let { fmt(it) } ?: "") }
        androidx.compose.material3.OutlinedTextField(
            value = text,
            onValueChange = { t -> text = t.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(8); com.predictengines.app.data.SlipOdds.set(key, text.replace(',', '.').toDoubleOrNull()?.takeIf { it > 1.0 }) },
            label = { Text("Odds from Sportybet (shared with Priwin Picks)") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal)
        )
    } else if (value != null) {
        Text("Odds from Sportybet: ${fmt(value)} · your own odds may differ", style = MaterialTheme.typography.labelMedium, color = DrawAmber, modifier = Modifier.padding(top = 6.dp))
    }
}


/** Priwin Picks: the slip's flex as a price tag in the corner of the card, so it is easy to see. */
@Composable
private fun FlexTag(flex: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .shadow(4.dp, androidx.compose.foundation.shape.RoundedCornerShape(topStart = 6.dp, topEnd = 14.dp, bottomEnd = 6.dp, bottomStart = 18.dp))
            .background(
                androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(com.predictengines.app.ui.theme.IndigoPrimary, androidx.compose.ui.graphics.Color(0xFF14A3B8))),
                androidx.compose.foundation.shape.RoundedCornerShape(topStart = 6.dp, topEnd = 14.dp, bottomEnd = 6.dp, bottomStart = 18.dp)
            )
            .padding(start = 16.dp, end = 12.dp, top = 5.dp, bottom = 5.dp)
    ) {
        Text("Flex by $flex", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = androidx.compose.ui.graphics.Color.White)
    }
}

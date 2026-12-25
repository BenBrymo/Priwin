package com.predictengines.app.ui.lite

import com.predictengines.app.ui.components.CardTone
import com.predictengines.app.ui.theme.OutlineSubtle
import androidx.compose.material3.HorizontalDivider
import com.predictengines.app.ui.screens.legChance
import com.predictengines.app.ui.screens.flexItems
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.predictengines.app.BuildConfig
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.LiteLabels
import com.predictengines.app.data.PerformanceReport
import com.predictengines.app.data.ReportBuilder
import com.predictengines.app.data.Slips
import com.predictengines.app.data.TopPick
import com.predictengines.app.data.Trends
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.screens.slipItems
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

private const val STALE_DAYS = 7

private fun gradeColor(g: LiteLabels.Grade) = when (g) {
    LiteLabels.Grade.STRONG -> WinGreen
    LiteLabels.Grade.GOOD -> IndigoPrimary
    LiteLabels.Grade.RISKY -> DrawAmber
}

private fun packDate(ms: Long): String = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(ms))

/** The slip numbers each list may show: only those whose record has earned a place (see SlipQuality). */
internal fun qualifiedSlips(state: AppUiState): Map<String, Set<Int>> {
    val visible = state.leagues.map { it.id }.toSet()
    val sources = com.predictengines.app.data.LiteLists.candidates(state)
    val earned = com.predictengines.app.data.SlipQuality.analyse(
        state.listEntries.filter { it.leagueId in visible }, state.marks.filterValues { it.leagueId in visible }, sources
    ).mapValues { it.value.qualified }.filterValues { it.isNotEmpty() }
    // a list set to Always show appears even when no slip has earned a place yet: all its slips, marked "Small stake only"
    val out = LinkedHashMap<String, Set<Int>>()
    for (s in sources) {
        val q = earned[s]
        if (q != null) out[s] = q
        else if (com.predictengines.app.data.LiteLists.mode(state, s) == com.predictengines.app.data.LiteLists.Mode.ALWAYS) out[s] = (1..ALL_SLIPS).toSet()
    }
    return out
}

private const val ALL_SLIPS = 60

/** Lists shared from Priwin (copies with changed markets): they always show, for this week and the coming ones. Name to source. */
internal fun sharedCopyLists(): List<Pair<String, String>> {
    val thisMonday = ReportBuilder.weekStartOf(LocalDate.now().toString())?.toString().orEmpty()
    return com.predictengines.app.data.CustomLists.copies.values.filter { it.shared && it.week >= thisMonday }.sortedBy { it.id }
        .map { it.name to com.predictengines.app.data.CustomLists.sourceOf(it.id) }
}

/** The source of every list Priwin Picks shows now: the lists on the Slips tab. */
internal fun displayedSources(state: AppUiState): Set<String> =
    qualifiedSlips(state).keys + sharedCopyLists().map { it.second }

/** Lists shown only because they were set to Always show, with no slip that has earned a place yet. */
internal fun unprovenLists(state: AppUiState, qualified: Map<String, Set<Int>>): Set<String> =
    qualified.filterValues { it.size == ALL_SLIPS }.keys.filter {
        com.predictengines.app.data.LiteLists.mode(state, it) == com.predictengines.app.data.LiteLists.Mode.ALWAYS
    }.toSet()

/** This week's picks of a list, strongest first for the Best mix, each with its place in the list. */
const val MAX_GAMES = 50

internal fun weekRanked(picks: List<TopPick>, source: String): List<Pair<Int, TopPick>> {
    val coming = picks.filter { !DateUtils.isPlayed(it.date, it.time) }
    val week = coming.mapNotNull { ReportBuilder.weekStartOf(it.date) }.minOrNull()
    // games already played stay in the list (so places and slips do not shift); the slip shows them as Ended
    val inWeek = picks.filter { ReportBuilder.weekStartOf(it.date) == week }
    // Priwin decides the (at most 50) games of each list and shares them in the data pack; Priwin Picks shows exactly those
    if (com.predictengines.app.BuildConfig.LITE && week != null && !(source == com.predictengines.app.data.ListPicksStore.HANDICAP && com.predictengines.app.data.PremiumLite.useEarly())) {
        val pub = PublishedTop.current(source, week.toString())
        if (pub != null) {
            val byKey = inWeek.associateBy { com.predictengines.app.data.SlipLayout.keyOf(it) }
            return pub.keys.mapNotNull { byKey[it] }.mapIndexed { i, p -> (i + 1) to p }
        }
    }
    // until a pack with that list arrives (and in Priwin): Priwin's order, first 50
    return (if (source == Trends.SOURCE) inWeek.sortedByDescending { it.pick.strength } else inWeek).take(MAX_GAMES).mapIndexed { i, p -> (i + 1) to p }
}

/** The strongest single picks for today and tomorrow (Trend picks first, topped up from the Top 20 list). */
internal fun singlesFor(trend: List<TopPick>, top: List<TopPick>, today: LocalDate): List<TopPick> {
    val days = setOf(today, today.plusDays(1))
    fun comingSoon(list: List<TopPick>) = list.filter { !DateUtils.isPlayed(it.date, it.time) && DateUtils.parse(it.date)?.let { d -> d in days } == true }
    val first = comingSoon(trend).sortedByDescending { it.pick.strength }
    val seen = HashSet(first.map { "${it.leagueId}|${it.date}|${it.home}|${it.away}" })
    val more = if (first.size >= 6) emptyList() else comingSoon(top).filter { seen.add("${it.leagueId}|${it.date}|${it.home}|${it.away}") }
    return (first + more).take(12)
}

/**
 * Settled picks right and total over a window, counting only what Priwin Picks shows: the picks in slips 1 to N of each
 * qualifying list (the same slips as the Slips tab).
 */
internal fun overallRecord(state: AppUiState, window: PerformanceReport.Window, qualified: Map<String, Set<Int>> = qualifiedSlips(state)): Pair<Int, Int> {
    if (qualified.isEmpty()) return 0 to 0
    val visible = state.leagues.map { it.id }.toSet()
    val from = PerformanceReport.cutoff(window, LocalDate.now())
    var right = 0; var all = 0
    for ((source, numbers) in qualified) {
        val top = numbers.maxOrNull() ?: continue
        for ((week, wk) in state.listEntries.filter { it.source == source && it.leagueId in visible }.groupBy { ReportBuilder.weekStartOf(it.date) }) {
            if (week == null) continue
            val seen = HashSet<String>()
            wk.sortedWith(compareByDescending<com.predictengines.app.data.ListPicksStore.Entry> { it.strength }.thenBy { it.date })
                .filter { seen.add("${it.leagueId}|${it.date}|${it.home}|${it.away}") }
                .chunked(com.predictengines.app.data.Slips.SIZE).take(top)
                .flatten().forEach { e ->
                    val d = DateUtils.parse(e.date)
                    val rec = state.marks[e.id]?.correct
                    if (rec != null && (from == null || (d != null && !d.isBefore(from)))) { all++; if (rec) right++ }
                }
        }
    }
    return right to all
}

/** What Home and Slips need that is heavy to work out; worked out once, off the main thread, so scrolling never stalls. */
class LiteInsights(val qualified: Map<String, Set<Int>>, val record: Pair<Int, Int>, val won: List<Slips.WonSlip>, val unproven: Set<String> = emptySet())

private fun computeInsights(state: AppUiState): LiteInsights {
    val q = qualifiedSlips(state)
    return LiteInsights(
        q, overallRecord(state, PerformanceReport.Window.WEEKS4, q),
        Slips.won(state.listEntries, state.marks, com.predictengines.app.data.LiteLists.candidates(state)).take(12),
        unprovenLists(state, q)
    )
}

/** Null until the first result is ready; it is kept while a newer one is worked out. */
@Composable
internal fun rememberLiteInsights(state: AppUiState): LiteInsights? {
    // the four-week record moves with the date
    val today = rememberToday()
    val result by androidx.compose.runtime.produceState<LiteInsights?>(null, state.listEntries, state.marks, state.leagues, state.liteListModes, today) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { computeInsights(state) }
    }
    return result
}

internal fun gradeTint(g: LiteLabels.Grade) = gradeColor(g)

internal fun packStale(state: AppUiState): Int? {
    if (state.packAt <= 0L) return null
    val days = ((System.currentTimeMillis() - state.packAt) / (24L * 60 * 60 * 1000)).toInt()
    return if (days >= STALE_DAYS) days else null
}

/** This week's ready-made slips (split by the Flex plan), by list. */
@Composable
fun LiteSlipsScreen(state: AppUiState, insights: LiteInsights?, onOpenPick: (TopPick) -> Unit) {
    val qualified = insights?.qualified ?: emptyMap()
    val sharedCopies = sharedCopyLists()
    val lists = com.predictengines.app.data.LiteLists.ALL.filter { it.second in qualified } + sharedCopies
    var sel by rememberSaveable { mutableIntStateOf(0) }
    val source = lists.getOrNull(sel.coerceIn(0, (lists.size - 1).coerceAtLeast(0)))?.second ?: Trends.SOURCE
    val picks = com.predictengines.app.data.LiteLists.picksOf(state, source)
    val unproven = source in (insights?.unproven ?: emptySet())
    val ranked = remember(picks, source) { weekRanked(picks, source) }
    val flexHistory = remember(source, state.listEntries, state.marks, state.leagues) { com.predictengines.app.data.FlexPlan.history(state, source) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("This week's slips", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        }
        if (source == com.predictengines.app.data.ListPicksStore.HANDICAP && com.predictengines.app.data.PremiumLite.useEarly()) item {
            AppCard(
                title = "Early picks · Part 1",
                subtitle = "${ranked.size} games · first game per team · full list Thursday",
                accentColor = WinGreen,
                tone = CardTone.Raised
            ) {}
        }
        if (lists.size > 1) item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(lists) { i, l -> PillChip(text = l.first, selected = i == sel.coerceIn(0, lists.lastIndex), onClick = { sel = i }) }
                }
                HorizontalDivider(color = OutlineSubtle)
            }
        }
        if (lists.isEmpty()) {
            item {
                if (state.topPicksLoading || insights == null) LiteSlipsMessage("Getting the picks ready...", "One moment...")
                else LiteSlipsMessage("No slips right now", "Check back after the next update.")
            }
        } else if (ranked.isEmpty()) {
            item {
                if (state.topPicksLoading) LiteSlipsMessage("Getting the picks ready...", "One moment...")
                else LiteSlipsMessage("No slip is ready yet", "Try another list.")
            }
        } else {
            if (unproven) item { LiteSlipsWarning(com.predictengines.app.data.LiteLists.TAG) }
            flexItems("lite_flex_$source", ranked, source, source, state, flexHistory, onOpenPick)
        }
    }
}

/** The strongest single picks for today and tomorrow. */
@Composable
fun LiteTodayScreen(state: AppUiState, onOpenPick: (TopPick) -> Unit) {
    val today = LocalDate.now()
    val picks = remember(state.trendPicks, state.topPicks, today) { singlesFor(state.trendPicks, state.topPicks, today) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text("Singles for today and tomorrow", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        }
        if (picks.isEmpty()) {
            item {
                AppCard(
                    title = if (state.topPicksLoading) "Getting the picks ready..." else "No picks for today or tomorrow",
                    subtitle = if (state.topPicksLoading) "One moment..." else "Have a look at this week's slips.",
                    accentColor = IndigoPrimary
                ) {}
            }
        }
        itemsIndexed(picks, key = { _, p -> "${p.leagueId}|${p.date}|${p.home}|${p.away}|${p.pick.key}" }) { _, p ->
            val g = LiteLabels.grade(p)
            AppCard(onClick = { onOpenPick(p) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${p.homeDisplay} v ${p.awayDisplay}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(LiteLabels.pickName(p), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = WinGreen)
                        Text(p.leagueName + " · " + DateUtils.kickoffLabelWithYear(p.date, p.time), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                    Text(g.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = gradeColor(g))
                }
            }
        }
    }
}

/** Plain proof: how each list's settled picks have done, wins and losses. */
@Composable
fun LiteRecordScreen(state: AppUiState) {
    val visible = remember(state.leagues) { state.leagues.map { it.id }.toSet() }
    val lists = PerformanceReport.LISTS.filter { it != Trends.SOURCE }
    val reports = remember(state.marks, visible) {
        val records = state.marks.values.filter { !it.source.endsWith(PerformanceReport.HIDDEN_SUFFIX) }
        fun at(w: PerformanceReport.Window) =
            PerformanceReport.build(records, emptyMap(), visible, w, LocalDate.now(), lists).associate { it.source to it.total }
        at(PerformanceReport.Window.WEEKS4) to at(PerformanceReport.Window.ALL)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Our record", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Text(
            "Every finished pick is counted, wins and losses.",
            style = MaterialTheme.typography.bodyMedium, color = TextSecondary
        )
        for ((title, data) in listOf("Last 4 weeks" to reports.first, "All time" to reports.second)) {
            AppCard(title = title, accentColor = IndigoPrimary) {
                var right = 0; var all = 0
                lists.forEach { name ->
                    val t = data[name] ?: PerformanceReport.Tally()
                    right += t.correct; all += t.total
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                        if (t.total == 0) Text("no picks yet", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                        else Text(
                            "${t.correct} of ${t.total} right · ${Math.round(t.rate)}%", style = MaterialTheme.typography.titleSmall,
                            color = if (t.rate >= 65) WinGreen else if (t.rate < 50) LossRed else TextPrimary
                        )
                    }
                }
                if (all > 0) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Together: $right of $all right (${Math.round(100.0 * right / all)}%)",
                        style = MaterialTheme.typography.titleSmall, color = TextPrimary
                    )
                }
            }
        }
        Text(
            "Even good picks lose sometimes. Past results are no promise.",
            style = MaterialTheme.typography.labelMedium, color = TextMuted
        )
    }
}

/** Data freshness, updates, and the responsible-gambling notes. */
@Composable
fun LiteAboutScreen(state: AppUiState, onCheck: () -> Unit, onReplayIntro: () -> Unit = {}) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        com.predictengines.app.ui.screens.ReleaseNotesCard()
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(color = OutlineSubtle)
            Text("Picks", style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.padding(top = 8.dp))
            Text(if (state.packAt > 0L) "Updated ${packDate(state.packAt)}" else "Using the picks that came with the app", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Text(
                if (BuildConfig.PACK_URL.isBlank()) "Updates are not available in this version." else "New picks load when you open the app.",
                style = MaterialTheme.typography.bodyMedium, color = TextSecondary
            )
            if (BuildConfig.PACK_URL.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                PrimaryButton(text = if (state.packChecking) "Checking..." else "Check for updates", onClick = onCheck, enabled = !state.packChecking)
                if (state.packChecking) {
                    Spacer(Modifier.height(10.dp))
                    androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = IndigoPrimary)
                    Text("Checking for the latest picks…", style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

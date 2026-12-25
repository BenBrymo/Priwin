package com.predictengines.app.ui.lite

import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.LiteLabels
import com.predictengines.app.data.ListPicksStore
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.RowDivider
import com.predictengines.app.ui.theme.BrandPrimary
import com.predictengines.app.ui.theme.BrandPrimaryText
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.StatusDangerText
import com.predictengines.app.ui.theme.StatusSuccessText
import com.predictengines.app.ui.theme.SurfaceSecondary
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.viewmodel.AppUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The mid violet of the palette, for the chart bars that are not chosen. */
private val BarViolet = Color(0xFF8973C9)

private const val HISTORY_FIRST = 10
private const val HISTORY_MORE = 20

private fun gameId(leagueId: String, date: String, home: String, away: String, key: String) = "$leagueId|$date|$home|$away|$key"

/**
 * The saved results and the played games still waiting, only of the lists Priwin Picks shows now (see [displayedSources])
 * and of leagues that are not hidden. A result whose list cannot be told is left out.
 */
internal fun gather(state: AppUiState, sources: Set<String> = displayedSources(state)): Pair<List<TrackResult>, List<TrackWaiting>> {
    val visible = state.leagues.map { it.id }.toSet()
    val entries = state.listEntries.filter { it.source in sources && it.leagueId in visible }
    val names = HashMap<String, Pair<String, String>>()
    for (e in entries) if (e.homeDisplay.isNotBlank() && e.awayDisplay.isNotBlank()) names[gameId(e.leagueId, e.date, e.home, e.away, e.key)] = e.homeDisplay to e.awayDisplay
    // a Goals mix pick can be marked under the goals list it came from, so also take the marks its games resolve to
    val borrowed = entries.filter { it.source == ListPicksStore.GOALSMIX }
        .mapNotNull { PredictionRecord.markOf(state.marks, it.leagueId, it.date, it.home, it.away, it.source, it.key) }
    val own = state.marks.values.filter { it.source in sources && it.leagueId in visible }
    val results = (own + borrowed).map { r ->
        val id = gameId(r.leagueId, r.date, r.home, r.away, r.key)
        val shown = names[id]
        TrackResult(
            id, DateUtils.parse(r.date), r.correct, r.group, shown?.first ?: r.home, shown?.second ?: r.away,
            LiteLabels.clean(r.label.substringBefore(" · ")), r.leagueName, r.markedAtMillis
        )
    }
    val waiting = entries.filter {
        DateUtils.isPlayed(it.date, it.time) && PredictionRecord.markOf(state.marks, it.leagueId, it.date, it.home, it.away, it.source, it.key) == null
    }.map { TrackWaiting(gameId(it.leagueId, it.date, it.home, it.away, it.key), DateUtils.parse(it.date)) }
    return results to waiting
}

/** Stats: how the predictions have done, over a period the user chooses. */
@Composable
internal fun TrackRecordScreen(state: AppUiState) {
    var periodIndex by rememberSaveable { mutableIntStateOf(TrackPeriod.MONTH.ordinal) }
    val period = TrackPeriod.entries[periodIndex]
    val today = rememberToday()
    val data by produceState<Pair<List<TrackResult>, List<TrackWaiting>>?>(null, state.listEntries, state.marks, state.leagues, state.liteListModes, today) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { gather(state) }
    }
    val summary = remember(data, period, today) { data?.let { TrackRecord.summarize(it.first, it.second, period, today) } }
    var shown by rememberSaveable(periodIndex) { mutableIntStateOf(HISTORY_FIRST) }
    val loading = data == null || (data?.first?.isEmpty() == true && state.topPicksLoading)

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()) {
        item { Text("Track Record", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, modifier = Modifier.semantics { heading() }) }
        if (loading || summary == null) {
            item { Message("Loading results…", null) }
            return@LazyColumn
        }
        if (data?.first?.isEmpty() == true) {
            item { Message("No results yet", "Figures appear once predicted games finish.") }
            return@LazyColumn
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TrackPeriod.entries.toList()) { p -> PillChip(text = p.label, selected = p == period, onClick = { periodIndex = p.ordinal }) }
            }
        }
        if (summary.tally.total == 0) {
            item { Message("No results in this period", if (summary.waiting > 0) "${summary.waiting} awaiting a result." else "Try a longer one.") }
        } else {
            item { Overview(summary, period) }
            item { SectionTitle("Trend") }
            item { CappedText { Trend(summary.buckets, periodIndex) } }
            item { HorizontalDivider(color = OutlineSubtle) }
            item { SectionTitle("By pick type") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    summary.types.forEach { (name, t) -> TypeRow(name, t) }
                }
            }
            item { HorizontalDivider(color = OutlineSubtle) }
            item { SectionTitle("Results") }
            item {
                Column(Modifier.fillMaxWidth()) {
                    summary.recent.take(shown).forEachIndexed { i, r ->
                        if (i > 0) RowDivider()
                        ResultRow(r, today)
                    }
                    if (summary.recent.size > shown) TextButton(onClick = { shown += HISTORY_MORE }, modifier = Modifier.fillMaxWidth()) {
                        Text("Show more", color = BrandPrimaryText)
                    }
                }
            }
        }
        item {
            Text(
                "Each pick counted once across lists. Past results are no promise.",
                style = MaterialTheme.typography.labelMedium, color = TextSecondary
            )
        }
    }
}

@Composable
private fun Message(title: String, text: String?) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        if (text != null) Text(text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.semantics { heading() })
}

/** The one tinted block: the accuracy ring, with won, lost and total beside it. */
@Composable
private fun Overview(s: TrackSummary, period: TrackPeriod) {
    val accuracy = s.tally.accuracy ?: 0
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceSecondary).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val figures: @Composable (Modifier) -> Unit = { m ->
            Column(m, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Figure("Won", s.tally.won, StatusSuccessText)
                Figure("Lost", s.tally.lost, StatusDangerText)
                Figure("Total", s.tally.total, TextPrimary)
            }
        }
        // the figures move under the ring when there is no room beside it
        if (tightLayout()) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CappedText { Ring(accuracy) } }
            figures(Modifier.fillMaxWidth())
        } else Row(verticalAlignment = Alignment.CenterVertically) {
            CappedText { Ring(accuracy) }
            figures(Modifier.weight(1f).padding(start = 20.dp))
        }
        val before = s.previous?.accuracy
        if (before != null) {
            val change = accuracy - before
            Text(
                when {
                    change > 0 -> "▲ $change points on the ${period.previousLabel}"
                    change < 0 -> "▼ ${-change} points on the ${period.previousLabel}"
                    else -> "Same as the ${period.previousLabel}"
                },
                style = MaterialTheme.typography.labelLarge,
                color = if (change > 0) StatusSuccessText else if (change < 0) StatusDangerText else TextSecondary
            )
        }
        if (s.waiting > 0) Text("${s.waiting} awaiting a result, not counted", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
}

@Composable
private fun Ring(percent: Int) {
    val track = OutlineSubtle
    val fill = BrandPrimary
    Box(Modifier.size(128.dp).clearAndSetSemantics { contentDescription = "Accuracy $percent percent" }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val w = 12.dp.toPx()
            val arc = Size(size.width - w, size.height - w)
            val at = Offset(w / 2, w / 2)
            drawArc(track, -90f, 360f, false, at, arc, style = Stroke(w))
            if (percent > 0) drawArc(fill, -90f, 3.6f * percent, false, at, arc, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$percent%", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold, color = TextPrimary)
            Text("accuracy", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        }
    }
}

@Composable
private fun Figure(label: String, value: Int, color: Color) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
        Text("$value", style = MaterialTheme.typography.titleLarge, color = color)
    }
}

/** Accuracy bars on a 0 to 100 scale. A bar with no results stays empty; tapping one shows its figures. */
@Composable
private fun Trend(buckets: List<TrackBucket>, periodIndex: Int) {
    val filled = buckets.indices.filter { buckets[it].tally.total > 0 }
    if (filled.size < 2) {
        Text("Not enough results for a trend yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        return
    }
    var chosen by rememberSaveable(periodIndex) { mutableIntStateOf(-1) }
    val on = if (chosen in filled) chosen else filled.last()
    val chart = 140.dp
    val valueRow = 22.dp
    // with a year of bars only the chosen one has room for its figure
    val crowded = buckets.size > 7
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth()) {
            // the scale: 100 at the top of the bars, 0 at their foot
            Column(Modifier.width(40.dp).padding(top = valueRow - 8.dp).height(chart + 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
                listOf("100%", "50%", "0%").forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, softWrap = false) }
            }
            Box(Modifier.weight(1f)) {
                Column(Modifier.fillMaxWidth().padding(top = valueRow).height(chart), verticalArrangement = Arrangement.SpaceBetween) {
                    repeat(3) { HorizontalDivider(color = OutlineSubtle) }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    buckets.forEachIndexed { i, b ->
                        val value = b.tally.accuracy
                        val spoken = if (value == null) "${b.detail}: no results" else "${b.detail}: $value percent, ${b.tally.won} of ${b.tally.total} won"
                        Column(
                            Modifier.weight(1f)
                                .clickable(enabled = value != null, role = Role.Button) { chosen = i }
                                .clearAndSetSemantics { contentDescription = spoken; selected = i == on },
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Column(Modifier.height(valueRow + chart), verticalArrangement = Arrangement.Bottom, horizontalAlignment = Alignment.CenterHorizontally) {
                                if (!crowded || i == on) Text(
                                    value?.toString() ?: "–", style = MaterialTheme.typography.labelSmall, color = if (i == on) TextPrimary else TextSecondary,
                                    maxLines = 1, softWrap = false, modifier = Modifier.wrapContentWidth(unbounded = true)
                                )
                                if (value != null) Box(
                                    Modifier.width(if (buckets.size > 7) 14.dp else 24.dp)
                                        .height(chart * (value / 100f).coerceAtLeast(0.02f))
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(if (i == on) BrandPrimary else BarViolet)
                                )
                            }
                            // with many bars only every other name fits
                            Text(
                                if (buckets.size <= 7 || (buckets.size - 1 - i) % 2 == 0) b.label else "",
                                style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1, softWrap = false,
                                textAlign = TextAlign.Center, modifier = Modifier.padding(top = 4.dp).wrapContentWidth(unbounded = true)
                            )
                        }
                    }
                }
            }
        }
        val b = buckets[on]
        Text("${b.detail} · ${b.tally.won} of ${b.tally.total} won", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
    }
}

/** One kind of pick: how many won, and a bar of the share. */
@Composable
private fun TypeRow(name: String, t: TrackTally) {
    val percent = t.accuracy ?: 0
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(name, style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
            Text("${t.won} of ${t.total}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Text("$percent%", style = MaterialTheme.typography.titleSmall, color = TextPrimary, textAlign = TextAlign.End, maxLines = 1, softWrap = false, modifier = Modifier.widthIn(min = 52.dp).padding(start = 8.dp))
        }
        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)).background(OutlineSubtle)) {
            Box(Modifier.fillMaxWidth(percent / 100f).fillMaxHeight().background(BrandPrimary))
        }
    }
}

@Composable
private fun ResultRow(r: TrackResult, today: LocalDate) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp).semantics(mergeDescendants = true) { }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("${r.home} v ${r.away}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(r.pick, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = BrandPrimaryText)
            val day = r.date?.let { it.format(DateTimeFormatter.ofPattern(if (it.year == today.year) "d MMM" else "d MMM yyyy", Locale.getDefault())) }
            Text(listOfNotNull(r.league, day).joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Spacer(Modifier.width(8.dp))
        Text(
            if (r.won) "Won" else "Lost", style = MaterialTheme.typography.labelLarge,
            color = if (r.won) StatusSuccessText else StatusDangerText
        )
    }
}

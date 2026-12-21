package com.predictengines.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.predictengines.app.BuildConfig
import com.predictengines.app.data.ListPicksStore
import com.predictengines.app.data.LiteLists
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.data.ReportBuilder
import com.predictengines.app.data.SlipLayout
import com.predictengines.app.data.TopPick
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.theme.DeepSpace
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.text.Normalizer

/** Finds every game of a team across all the lists (Priwin and Priwin Picks). */
object TeamSearch {
    class Hit(val tp: TopPick, val mark: Boolean?)
    /** One game of one list, with its text already cleaned for matching. */
    class Entry(val label: String, val source: String, val tp: TopPick, val hay: String)

    private fun norm(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()

    /** Built once in the background; typing then only filters it. [lists] limits Priwin Picks to the lists it shows. */
    fun buildIndex(state: AppUiState, lists: Set<String>? = null): List<Entry> {
        val sources = if (BuildConfig.LITE) LiteLists.ALL.filter { LiteLists.mode(state, it.second) != LiteLists.Mode.NEVER && (lists == null || it.second in lists || (it.second == ListPicksStore.HANDICAP && com.predictengines.app.data.PremiumLite.useEarly())) }
        else ListPicksStore.SOURCES.map { LiteLists.label(it) to it }
        val out = ArrayList<Entry>()
        for ((label, source) in sources) {
            for (tp in LiteLists.picksOf(state, source)) {
                if (BuildConfig.LITE && !(source == ListPicksStore.HANDICAP && com.predictengines.app.data.PremiumLite.useEarly())) {
                    // Priwin Picks only shows the games Priwin shared
                    val week = ReportBuilder.weekStartOf(tp.date)?.toString() ?: continue
                    if (com.predictengines.app.ui.lite.PublishedTop.current(source, week)?.keys?.contains(SlipLayout.keyOf(tp)) != true) continue
                }
                out += Entry(label, source, tp, norm("${tp.homeDisplay} ${tp.awayDisplay} ${tp.home} ${tp.away}"))
            }
        }
        return out
    }

    /** (list name, games of that list with the team), lists with no match left out. */
    fun search(index: List<Entry>, state: AppUiState, query: String): List<Pair<String, List<Hit>>> {
        val words = norm(query).split(' ', '-').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val out = LinkedHashMap<String, ArrayList<Entry>>()
        for (e in index) if (words.all { it in e.hay }) out.getOrPut(e.label) { ArrayList() } += e
        return out.map { (label, es) ->
            label to es.sortedWith(compareBy({ it.tp.date }, { it.tp.time })).take(60).map { e ->
                val tp = e.tp
                Hit(tp, state.marks[PredictionRecord.idOf(tp.leagueId, tp.date, tp.home, tp.away, e.source, tp.pick.key)]?.correct)
            }
        }
    }
}

@Composable
fun TeamSearchDialog(state: AppUiState, onOpen: (TopPick) -> Unit, lists: Set<String>? = null, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    var index by remember { mutableStateOf<List<TeamSearch.Entry>?>(null) }
    androidx.compose.runtime.LaunchedEffect(state.topPicks, state.handicapPicks, state.over15Picks, state.trendPicks, state.lokiPicks, state.cornerPicks, state.ggPicks, state.liteListModes, lists) {
        index = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { TeamSearch.buildIndex(state, lists) }
    }
    var result by remember { mutableStateOf<Pair<String, List<Pair<String, List<TeamSearch.Hit>>>>?>(null) }
    androidx.compose.runtime.LaunchedEffect(q, index, state.marks) {
        val ix = index
        if (ix == null || q.trim().length < 2) { result = null; return@LaunchedEffect }
        kotlinx.coroutines.delay(200)
        val query = q.trim()
        result = query to kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { TeamSearch.search(ix, state, query) }
    }
    val groups = result?.second ?: emptyList()
    val ready = result?.first == q.trim()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = DeepSpace) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Find a team", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text("Close", color = IndigoPrimary) }
                }
                OutlinedTextField(
                    value = q, onValueChange = { q = it.take(40) }, singleLine = true,
                    label = { Text("Team name, e.g. Dortmund") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
                )
                when {
                    q.trim().length < 2 -> Text("Type at least 2 letters. It searches every list.", style = MaterialTheme.typography.bodyMedium, color = TextMuted, modifier = Modifier.padding(16.dp))
                    index == null || !ready -> Text("Searching…", style = MaterialTheme.typography.bodyMedium, color = TextMuted, modifier = Modifier.padding(16.dp))
                    groups.isEmpty() -> Text("No games found for \"${q.trim()}\" in any list.", style = MaterialTheme.typography.bodyMedium, color = TextMuted, modifier = Modifier.padding(16.dp))
                    else -> LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        groups.forEach { (label, hits) ->
                            item(key = label) {
                                AppCard(title = label, subtitle = "${hits.size} ${if (hits.size == 1) "game" else "games"}", accentColor = WinGreen) {
                                    hits.forEach { h ->
                                        Row(Modifier.fillMaxWidth().clickable { onOpen(h.tp); onClose() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Column(Modifier.weight(1f)) {
                                                Text("${h.tp.homeDisplay} v ${h.tp.awayDisplay}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                                Text(h.tp.pick.label.substringBefore(" · ") + " · ${h.tp.leagueName} · ${h.tp.date}", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                                            }
                                            when (h.mark) {
                                                true -> Text("✓", style = MaterialTheme.typography.titleMedium, color = WinGreen)
                                                false -> Text("✗", style = MaterialTheme.typography.titleMedium, color = LossRed)
                                                null -> {}
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A small card (Priwin home) or icon button (Priwin Picks home) that opens the team search. */
@Composable
fun TeamSearchCard(state: AppUiState, onOpenPick: (TopPick) -> Unit) {
    var open by remember { mutableStateOf(false) }
    AppCard(title = "Find a team", subtitle = "Every game of a team, across all the lists", accentColor = IndigoPrimary, onClick = { open = true }) {}
    if (open) TeamSearchDialog(state, onOpenPick) { open = false }
}

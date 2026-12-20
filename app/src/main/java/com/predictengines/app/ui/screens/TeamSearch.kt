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

    private fun norm(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}+"), "").lowercase().trim()

    /** (list name, games of that list with the team), lists with no match left out. */
    fun find(state: AppUiState, query: String): List<Pair<String, List<Hit>>> {
        val words = norm(query).split(' ', '-').filter { it.isNotBlank() }
        if (words.isEmpty()) return emptyList()
        val sources = if (BuildConfig.LITE) LiteLists.ALL.filter { LiteLists.mode(state, it.second) != LiteLists.Mode.NEVER }
        else ListPicksStore.SOURCES.map { LiteLists.label(it) to it }
        val out = ArrayList<Pair<String, List<Hit>>>()
        for ((label, source) in sources) {
            val hits = LiteLists.picksOf(state, source).filter { tp ->
                val hay = norm("${tp.homeDisplay} ${tp.awayDisplay} ${tp.home} ${tp.away}")
                if (!words.all { it in hay }) return@filter false
                if (!BuildConfig.LITE) return@filter true
                // Priwin Picks only shows the games Priwin shared
                if (source == ListPicksStore.HANDICAP && com.predictengines.app.data.PremiumLite.useEarly()) return@filter true
                val week = ReportBuilder.weekStartOf(tp.date)?.toString() ?: return@filter false
                com.predictengines.app.ui.lite.PublishedTop.current(source, week)?.keys?.contains(SlipLayout.keyOf(tp)) == true
            }.sortedWith(compareBy({ it.date }, { it.time })).take(60)
                .map { tp -> Hit(tp, state.marks[PredictionRecord.idOf(tp.leagueId, tp.date, tp.home, tp.away, source, tp.pick.key)]?.correct) }
            if (hits.isNotEmpty()) out += label to hits
        }
        return out
    }
}

@Composable
fun TeamSearchDialog(state: AppUiState, onOpen: (TopPick) -> Unit, onClose: () -> Unit) {
    var q by remember { mutableStateOf("") }
    val groups = remember(q, state.marks, state.topPicks, state.handicapPicks, state.over15Picks, state.trendPicks, state.liteListModes) {
        if (q.trim().length < 2) emptyList() else TeamSearch.find(state, q)
    }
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

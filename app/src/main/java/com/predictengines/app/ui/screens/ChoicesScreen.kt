package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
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
import com.predictengines.app.data.ListChoices
import com.predictengines.app.data.ListPicksStore
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState

/** One game where the user picked another line than the model's first pick, with both picks and their results. */
private class ChoiceRow(
    val source: String, val league: String, val date: String, val game: String,
    val yours: ListPicksStore.Entry?, val yoursKey: String, val model: ListPicksStore.Entry?,
    val yoursResult: Boolean?, val modelResult: Boolean?, val id: String = ""
)

/** "Your choices" against the model's picks: every game where you picked a line, with both picks, their reasons and results. */
@Composable
internal fun ChoicesDialog(state: AppUiState, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            ChoicesContent(state, onDismiss)
        }
    }
}

@Composable
private fun ChoicesContent(state: AppUiState, onClose: () -> Unit) {
    var filter by remember { mutableStateOf<String?>(null) }
    val rows = remember(state.listChoices, state.listEntries, state.marks, state.listChoiceNotes) {
        val byId = state.listEntries.associateBy { it.id }
        val models = state.listEntries.filter { it.source.endsWith(ListChoices.MODEL) }
            .groupBy { "${it.source.removeSuffix(ListChoices.MODEL)}|${it.leagueId}|${it.date}|${it.home}|${it.away}" }
        state.listChoices.mapNotNull { (id, key) ->
            val p = id.split("|")
            if (p.size < 5 || p[0] !in ListChoices.SOURCES) return@mapNotNull null
            val yours = byId[PredictionRecord.idOf(p[1], p[2], p[3], p[4], p[0], key)]
            val model = models[id]?.firstOrNull()
            val gameName = (yours ?: model)?.let { it.homeDisplay.ifBlank { it.home } + " v " + it.awayDisplay.ifBlank { it.away } } ?: "${p[3]} v ${p[4]}"
            ChoiceRow(
                p[0], (yours ?: model)?.leagueName.orEmpty(), p[2], gameName, yours, key, model,
                yours?.let { state.marks[it.id]?.correct }, model?.let { state.marks[it.id]?.correct }, id
            )
        }.sortedByDescending { it.date }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Your choices", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close", color = IndigoPrimary) }
        }
        Text(
            "Games where your bet app did not offer the model's pick and you chose another line. Each game shows your choice and the model's pick with the reasons behind them and how each ended.",
            style = MaterialTheme.typography.bodySmall, color = TextMuted, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )
        androidx.compose.foundation.lazy.LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { PillChip(text = "All", selected = filter == null, onClick = { filter = null }) }
            items(ListChoices.SOURCES.toList()) { s -> PillChip(text = s, selected = filter == s, onClick = { filter = s }) }
        }
        val shown = rows.filter { filter == null || it.source == filter }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
            item {
                AppCard(title = "Totals", accentColor = IndigoPrimary) {
                    for (s in ListChoices.SOURCES.filter { filter == null || it == filter }) {
                        val r = ListChoices.record(s, state.listChoices, state.listEntries, state.marks)
                        if (state.listChoices.keys.none { it.startsWith("$s|") }) continue
                        Text(
                            "$s: your choices ${r.first.first} of ${r.first.second} right · the model's picks in those games ${r.second.first} of ${r.second.second}",
                            style = MaterialTheme.typography.labelMedium, color = TextPrimary, fontWeight = FontWeight.Bold
                        )
                    }
                    val rr = ListChoices.reasonRecord(state.listChoices, state.listChoiceNotes, state.marks)
                    if (rr.isNotEmpty()) {
                        Text("Your reasons", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
                        rr.entries.sortedByDescending { it.value.second }.forEach { (reason, v) ->
                            Text("$reason: ${v.first} of ${v.second} right", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                        }
                    }
                    if (shown.isEmpty()) Text(
                        "No choices yet. Open a game's \"Options for this game\" in Korners, Cards or Booking points and tap \"Use this pick\".",
                        style = MaterialTheme.typography.labelMedium, color = TextMuted
                    )
                }
            }
            items(shown) { r ->
                AppCard(title = r.game, subtitle = listOf(r.source, r.league, r.date).filter { it.isNotBlank() }.joinToString(" · "), accentColor = IndigoPrimary) {
                    PickBlock("Your choice", r.yours?.label, r.yours == null, r.yoursResult)
                    val why = state.listChoiceNotes[r.id].orEmpty()
                    if (why.isNotEmpty()) Text("Why: " + why.joinToString(", "), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = IndigoPrimary)
                    ChoiceReasons(r.id, why)
                    PickBlock("The model's pick", r.model?.label, r.model == null, r.modelResult)
                }
            }
        }
    }
}

@Composable
private fun PickBlock(heading: String, label: String?, missing: Boolean, result: Boolean?) {
    Column(Modifier.padding(top = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(heading, style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.weight(1f))
            val (txt, col) = when (result) { true -> "Right" to WinGreen; false -> "Wrong" to LossRed; null -> "Waiting" to TextMuted }
            if (!missing) Text(txt, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = col)
        }
        if (missing || label == null) {
            Text("Not recorded", style = MaterialTheme.typography.bodySmall, color = TextMuted)
        } else {
            Text(label.substringBefore(" · "), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
            label.substringAfter(" · ", "").split("; ").filter { it.isNotBlank() }.forEach {
                Text("📊 $it", style = MaterialTheme.typography.labelSmall, color = DrawAmber)
            }
        }
    }
}

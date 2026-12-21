package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.predictengines.app.data.DateCheck
import com.predictengines.app.data.ResultsNeeded
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.theme.DeepSpace
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState

/** Priwin: a card on the Data screen that opens the Date check. */
@Composable
fun DateCheckCard(state: AppUiState) {
    if (com.predictengines.app.BuildConfig.LITE) return
    var open by remember { mutableStateOf(false) }
    val n = state.dateMismatches.size
    AppCard(title = "Date check", subtitle = if (n == 0) "No mismatches found" else "$n ${if (n == 1) "game" else "games"} to look at", accentColor = if (n == 0) WinGreen else DrawAmber) {
        Text("Compares every league's fixtures file with its matches file, so wrong dates are fixed early.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { open = true }) { Text(if (n > 0) "Open ($n)" else "Open", color = IndigoPrimary) }
            TextButton(enabled = !state.dateCheckBusy, onClick = { DateCheck.scanNow?.invoke() }) { Text(if (state.dateCheckBusy) "Scanning…" else "Scan all leagues", color = TextMuted) }
        }
        if (state.dateCheckBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.dateCheckNote.isNotBlank()) Text(state.dateCheckNote, style = MaterialTheme.typography.labelMedium, color = if (state.dateCheckBusy) IndigoPrimary else WinGreen, modifier = Modifier.padding(top = 4.dp))
    }
    if (open) DateCheckScreen(state, onClose = { open = false })
}

private fun kindText(i: DateCheck.Item) = when (i.kind) {
    DateCheck.DATE -> "Fixtures file: ${i.shownDate} · Matches file: ${i.fileDate}"
    DateCheck.NO_RESULT -> "${i.shownDate} has passed, but the matches file has no result"
    DateCheck.TIME -> "${i.shownDate} · no kick-off time in the fixtures file"
    else -> "Appears more than once in the fixtures file (${i.shownDate})"
}

@Composable
private fun DateCheckScreen(state: AppUiState, onClose: () -> Unit) {
    val items = state.dateMismatches
    val ticked = remember { mutableStateListOf<String>() }
    var league by remember { mutableStateOf<String?>(null) }
    var timeFor by remember { mutableStateOf<String?>(null) }
    var timeText by remember { mutableStateOf("") }
    val byLeague = items.groupBy { it.leagueId }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = DeepSpace) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 24.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (league == null) "Date check" else byLeague[league]?.firstOrNull()?.leagueName ?: "Date check", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.weight(1f))
                    if (league != null) TextButton(onClick = { league = null }) { Text("Leagues", color = TextMuted) }
                    TextButton(onClick = onClose) { Text("Close", color = IndigoPrimary) }
                }
                if (state.dateCheckBusy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(horizontal = 16.dp))
                if (state.dateCheckNote.isNotBlank()) Text(state.dateCheckNote, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = if (state.dateCheckBusy) IndigoPrimary else WinGreen, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                if (items.isEmpty()) Text("No mismatches. The fixtures and matches files agree.", style = MaterialTheme.typography.bodyMedium, color = TextMuted, modifier = Modifier.padding(16.dp))
                LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (league == null) {
                        byLeague.entries.sortedBy { it.value.first().leagueName }.forEach { (id, list) ->
                            item(key = id) {
                                AppCard(title = list.first().leagueName, subtitle = "${list.size} to look at", accentColor = DrawAmber, onClick = { league = id }) {
                                    val d = list.count { it.kind == DateCheck.DATE }; val r = list.count { it.kind == DateCheck.NO_RESULT }; val x = list.count { it.kind == DateCheck.DOUBLE }; val tm = list.count { it.kind == DateCheck.TIME }
                                    Text(listOfNotNull(if (d > 0) "$d date differs" else null, if (r > 0) "$r no result" else null, if (x > 0) "$x doubles" else null, if (tm > 0) "$tm no time" else null).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = TextMuted)
                                }
                            }
                        }
                    } else {
                        val mine = byLeague[league].orEmpty()
                        mine.groupBy { it.week }.toSortedMap().forEach { (week, list) ->
                            item(key = "w$week") {
                                AppCard(title = "Week of $week", subtitle = "${list.size} to look at", accentColor = IndigoPrimary) {
                                    val fixable = list.filter { it.kind == DateCheck.DATE }
                                    if (fixable.isNotEmpty()) TextButton(onClick = { DateCheck.fix?.invoke(fixable); ticked.removeAll(fixable.map { it.id }) }) { Text("Use matches file dates for this week (${fixable.size})", color = WinGreen) }
                                    list.forEach { i ->
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            if (i.kind == DateCheck.DATE) Checkbox(checked = i.id in ticked, onCheckedChange = { if (it) ticked += i.id else ticked.remove(i.id) })
                                            Column(Modifier.weight(1f)) {
                                                Text("${i.home} v ${i.away}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                                                Text(kindText(i), style = MaterialTheme.typography.labelMedium, color = if (i.kind == DateCheck.DATE) DrawAmber else TextMuted)
                                            }
                                        }
                                        Row {
                                            when (i.kind) {
                                                DateCheck.DATE -> {
                                                    TextButton(onClick = { DateCheck.fix?.invoke(listOf(i)); ticked.remove(i.id) }) { Text("Use matches file date", color = WinGreen) }
                                                    TextButton(onClick = { DateCheck.keep(listOf(i)); DateCheck.scanNow?.invoke() }) { Text("Keep fixtures file", color = TextMuted) }
                                                }
                                                DateCheck.NO_RESULT -> {
                                                    TextButton(onClick = { onClose(); ResultsNeeded.open?.invoke(i.leagueId) }) { Text("Add result", color = WinGreen) }
                                                    TextButton(onClick = { DateCheck.keep(listOf(i)); DateCheck.scanNow?.invoke() }) { Text("Keep as is", color = TextMuted) }
                                                }
                                                DateCheck.TIME -> {
                                                    if (timeFor == i.id) {
                                                        OutlinedTextField(value = timeText, onValueChange = { timeText = it.take(5) }, singleLine = true, label = { Text("Time, e.g. 20:45") }, modifier = Modifier.width(150.dp))
                                                        TextButton(enabled = com.predictengines.app.data.FixtureTimes.valid(timeText), onClick = { DateCheck.setTime?.invoke(i, timeText); timeFor = null; timeText = "" }) { Text("Save", color = WinGreen) }
                                                    } else {
                                                        TextButton(onClick = { timeFor = i.id; timeText = "" }) { Text("Set time", color = WinGreen) }
                                                        TextButton(onClick = { DateCheck.keep(listOf(i)); DateCheck.scanNow?.invoke() }) { Text("Keep as is", color = TextMuted) }
                                                    }
                                                }
                                                else -> {
                                                    TextButton(onClick = { DateCheck.drop?.invoke(i) }) { Text("Remove this copy", color = LossRed) }
                                                    TextButton(onClick = { DateCheck.keep(listOf(i)); DateCheck.scanNow?.invoke() }) { Text("This is right", color = TextMuted) }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                val picked = items.filter { it.id in ticked }
                if (picked.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { DateCheck.fix?.invoke(picked); ticked.clear() }) { Text("Use matches file dates (${picked.size})", color = WinGreen) }
                        TextButton(onClick = { DateCheck.keep(picked); ticked.clear(); DateCheck.scanNow?.invoke() }) { Text("Keep fixtures file", color = TextMuted) }
                        TextButton(onClick = { ticked.clear() }) { Text("Clear", color = LossRed) }
                    }
                }
            }
        }
    }
}

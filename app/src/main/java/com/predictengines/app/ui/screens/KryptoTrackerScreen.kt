package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.predictengines.app.data.KryptoMode
import com.predictengines.app.data.KryptoTracker
import com.predictengines.app.data.KryptoTracker.Game
import com.predictengines.app.data.Kryptonites
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.time.LocalDate

private const val MIN_GAMES = 5

private sealed class Level {
    object Top : Level()
    class League(val id: String, val name: String) : Level()
    class Team(val leagueId: String, val leagueName: String, val team: String) : Level()
}

/** Kryptonite tracker: flagged games by league and team, with the model's pick and how each game ended. */
@Composable
internal fun KryptoTrackerDialog(state: AppUiState, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            TrackerContent(state, onDismiss)
        }
    }
}

private fun tone(right: Int, settled: Int): Color =
    if (settled < MIN_GAMES) TextMuted else if (right * 100 >= settled * 60) WinGreen else if (right * 100 < settled * 45) LossRed else TextPrimary

@Composable
private fun TrackerContent(state: AppUiState, onClose: () -> Unit) {
    var level by remember { mutableStateOf<Level>(Level.Top) }
    var rule by remember { mutableStateOf<String?>(null) }
    var window by remember { mutableStateOf(2) }
    val all = remember(state.listEntries, state.marks, state.leagues) { KryptoTracker.build(state.listEntries, state.marks) }
    val cutoff = when (window) { 0 -> LocalDate.now().minusDays(7).toString(); 1 -> LocalDate.now().minusDays(30).toString(); else -> "" }
    val inWindow = all.filter { it.date >= cutoff }
    val flagged = inWindow.filter { it.rules.isNotEmpty() && (rule == null || rule in it.rules) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            val l = level
            if (l !is Level.Top) TextButton(onClick = { level = if (l is Level.Team) Level.League(l.leagueId, l.leagueName) else Level.Top }) { Text("‹ Back", color = IndigoPrimary) }
            Text(
                when (l) { is Level.Top -> "Kryptonite tracker"; is Level.League -> l.name; is Level.Team -> l.team },
                style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.weight(1f).padding(start = 8.dp)
            )
            TextButton(onClick = onClose) { Text("Close", color = IndigoPrimary) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { PillChip(text = "All rules", selected = rule == null, onClick = { rule = null }) }
            items(Kryptonites.RULES) { r -> PillChip(text = r.name, selected = rule == r.id, onClick = { rule = r.id }) }
        }
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { PillChip(text = "This week", selected = window == 0, onClick = { window = 0 }) }
            item { PillChip(text = "30 days", selected = window == 1, onClick = { window = 1 }) }
            item { PillChip(text = "All time", selected = window == 2, onClick = { window = 2 }) }
        }
        when (val l = level) {
            is Level.Top -> TopLevel(state, flagged) { level = it }
            is Level.League -> LeagueLevel(state, l, flagged, rule) { level = it }
            is Level.Team -> TeamLevel(state, l, inWindow, rule)
        }
    }
}

@Composable
private fun TopLevel(state: AppUiState, flagged: List<Game>, open: (Level) -> Unit) {
    val rec = KryptoTracker.record(flagged)
    val byLeague = flagged.groupBy { it.leagueId }.map { (id, g) -> Triple(id, g.first().leagueName, g) }
        .sortedWith(compareBy({ val r = KryptoTracker.record(it.third); if (r.second == 0) 2.0 else r.first.toDouble() / r.second }, { -it.third.size }))
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            AppCard(title = "Overall", accentColor = IndigoPrimary) {
                Text("${flagged.size} flagged ${if (flagged.size == 1) "game" else "games"}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text(
                    "The model's picks in them: ${rec.first} of ${rec.second} right (${KryptoTracker.percent(rec)})",
                    style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = tone(rec.first, rec.second)
                )
                if (rec.second < MIN_GAMES) Text("Too few games to judge yet.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
        if (flagged.isEmpty()) item {
            Text(
                "No flagged games recorded in this view yet. Picks are written down with their flags as lists are built, so this fills up over the coming weeks.",
                style = MaterialTheme.typography.bodySmall, color = TextMuted
            )
        }
        items(byLeague) { (id, name, g) ->
            val r = KryptoTracker.record(g)
            AppCard(title = name, onClick = { open(Level.League(id, name)) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${g.size} flagged", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                    Text("${r.first} of ${r.second} right · ${KryptoTracker.percent(r)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = tone(r.first, r.second))
                }
            }
        }
        val muted = state.kryptoConfig.muted.sorted()
        if (muted.isNotEmpty()) item {
            AppCard(title = "Removed tags", subtitle = "Teams whose tag you removed", accentColor = DrawAmber) {
                muted.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${m.substringAfter('|')} · ${KryptoTracker.ruleName(m.substringBefore('|'))}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                        TextButton(onClick = { KryptoTracker.mute?.invoke(m.substringBefore('|'), m.substringAfter('|'), false) }) { Text("Bring back", color = IndigoPrimary) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LeagueLevel(state: AppUiState, l: Level.League, flagged: List<Game>, rule: String?, open: (Level) -> Unit) {
    var teamsView by remember { mutableStateOf(true) }
    val games = flagged.filter { it.leagueId == l.id }
    val rules = (games.flatMap { it.rules } + Kryptonites.RULES.map { it.id }.filter { Kryptonites.modeOf(it, state.kryptoModes, l.id) == KryptoMode.OFF && state.kryptoModes.containsKey("$it@${l.id}") }).distinct()
    val teams = games.flatMap { g -> g.teams.orEmpty().map { it.substringAfter('|') }.distinct().map { it to g } }.groupBy({ it.first }, { it.second })
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        items(rules) { id ->
            val g = games.filter { id in it.rules }
            val r = KryptoTracker.record(g)
            val off = state.kryptoModes["$id@${l.id}"] == KryptoMode.OFF
            AppCard(title = KryptoTracker.ruleName(id), accentColor = if (off) TextMuted else LossRed) {
                Text("${g.size} games flagged · picks right ${r.first} of ${r.second} (${KryptoTracker.percent(r)})", style = MaterialTheme.typography.bodyMedium, color = tone(r.first, r.second))
                if (r.second < MIN_GAMES) Text("Too few games to judge.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                TextButton(onClick = { KryptoTracker.leagueRule?.invoke(id, l.id, off) }) {
                    Text(if (off) "Turn on in this league" else "Turn off in this league", color = if (off) IndigoPrimary else LossRed)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PillChip(text = "Teams", selected = teamsView, onClick = { teamsView = true })
                PillChip(text = "Games", selected = !teamsView, onClick = { teamsView = false })
            }
        }
        if (teamsView) {
            if (teams.isEmpty()) item { Text("Team details fill in for games recorded from this version on.", style = MaterialTheme.typography.bodySmall, color = TextMuted) }
            items(teams.entries.sortedByDescending { it.value.size }) { (team, g) ->
                val r = KryptoTracker.record(g)
                AppCard(title = team, onClick = { open(Level.Team(l.id, l.name, team)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${g.size} flagged", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                        Text("${r.first} of ${r.second} right · ${KryptoTracker.percent(r)}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = tone(r.first, r.second))
                    }
                }
            }
        } else {
            items(games) { g -> GameCard(g, null) }
        }
    }
}

@Composable
private fun TeamLevel(state: AppUiState, l: Level.Team, inWindow: List<Game>, rule: String?) {
    var confirm by remember { mutableStateOf(false) }
    val mine = inWindow.filter { it.involves(l.team) && it.leagueId == l.leagueId }
    val flaggedG = mine.filter { it.flaggedTeam(l.team) && (rule == null || rule in it.rulesOf(l.team)) }
    val cleanG = mine.filter { !it.flaggedTeam(l.team) && (it.rules.isEmpty() || it.teams != null) }
    val ruleIds = flaggedG.flatMap { it.rulesOf(l.team) }.distinct()
    val removed = state.kryptoConfig.muted.filter { it.substringAfter('|') == l.team }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Remove tag from ${l.team}?") },
        text = { Text("${l.team} will no longer be flagged by ${ruleIds.joinToString { KryptoTracker.ruleName(it) }}. You can bring it back below.") },
        confirmButton = { TextButton(onClick = { ruleIds.forEach { KryptoTracker.mute?.invoke(it, l.team, true) }; confirm = false }) { Text("Remove", color = LossRed) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep it") } }
    )
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()) {
        item {
            AppCard(title = "Tagged by", accentColor = LossRed) {
                if (ruleIds.isEmpty()) Text("No tag on this team in this view.", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
                ruleIds.forEach { Text(KryptoTracker.ruleName(it), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TextPrimary) }
                if (ruleIds.isNotEmpty()) TextButton(onClick = { confirm = true }) { Text("Remove tag from this team", color = LossRed) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) { SideCard("When flagged", flaggedG, l.team, LossRed) }
                Column(Modifier.weight(1f)) { SideCard("When not flagged", cleanG, l.team, WinGreen) }
            }
        }
        item { Text("Flagged games", style = MaterialTheme.typography.titleSmall, color = TextPrimary) }
        if (flaggedG.isEmpty()) item { Text("None yet.", style = MaterialTheme.typography.bodySmall, color = TextMuted) }
        items(flaggedG) { g -> GameCard(g, l.team) }
        if (removed.isNotEmpty()) item {
            AppCard(title = "Removed tags", accentColor = DrawAmber) {
                removed.forEach { m ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(KryptoTracker.ruleName(m.substringBefore('|')), style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                        TextButton(onClick = { KryptoTracker.mute?.invoke(m.substringBefore('|'), l.team, false) }) { Text("Bring back", color = IndigoPrimary) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SideCard(title: String, games: List<Game>, team: String, accent: Color) {
    val r = KryptoTracker.record(games)
    val res = games.mapNotNull { it.resultOf(team) }
    AppCard(title = title, accentColor = accent) {
        Text("${games.size} games", style = MaterialTheme.typography.labelMedium, color = TextMuted)
        Text("Picks right ${r.first} of ${r.second} (${KryptoTracker.percent(r)})", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = tone(r.first, r.second))
        Text("Team: ${res.count { it == "W" }}W ${res.count { it == "D" }}D ${res.count { it == "L" }}L", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        if (games.size < MIN_GAMES) Text("Too few games to judge.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

@Composable
private fun GameCard(g: Game, team: String?) {
    val score = if (g.homeGoals != null && g.awayGoals != null) "${g.homeGoals}–${g.awayGoals}" else "not played yet"
    AppCard(title = "${g.homeShown} v ${g.awayShown}", subtitle = "${g.date} · ${g.leagueName}") {
        Text(
            (if (team != null) g.rulesOf(team) else g.rules).joinToString(" · ") { KryptoTracker.ruleName(it) }.ifBlank { "Flagged" },
            style = MaterialTheme.typography.labelMedium, color = LossRed
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
            Text("Model's pick: ${g.pick}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
            val (txt, col) = when (g.right) { true -> "Right" to WinGreen; false -> "Wrong" to LossRed; null -> "Waiting" to TextMuted }
            Text(txt, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = col)
        }
        Text("Result: $score", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    }
}

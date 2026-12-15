package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.FixtureOverview
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.viewmodel.AppUiState
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private fun dayName(d: LocalDate, today: LocalDate): String = when {
    d == today -> "Today"
    d == today.plusDays(1) -> "Tomorrow"
    else -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + d.dayOfMonth + " " + d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
}

@Composable
private fun upcomingGames(state: AppUiState): List<FixtureOverview.Game>? {
    // Not while the app is busy working out the lists (memory is tight then); read each league once.
    val busy = state.topPicksLoading || state.importBusy
    val games by produceState<List<FixtureOverview.Game>?>(null, state.leagues, busy) {
        if (!busy) value = withContext(Dispatchers.IO) { FixtureOverview.upcoming(state.leagues) }
    }
    return games
}

/** The first game still to be played in every league (top of the Fixtures screen). */
@Composable
internal fun FirstKickoffs(state: AppUiState) {
    val games = upcomingGames(state) ?: return
    val firsts = remember(games) { FixtureOverview.firstPerLeague(games) }
    if (firsts.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    val today = LocalDate.now()
    val top = firsts.first()
    val sameTime = firsts.filter { it.sortKey == top.sortKey }
    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
        AppCard(
            title = "First game: ${dayName(top.day, today)} ${top.clock}".trim(),
            subtitle = sameTime.joinToString(" · ") { "${it.league}: ${it.home} v ${it.away}" } + if (open) "" else "  ▼ all leagues",
            accentColor = IndigoPrimary,
            onClick = { open = !open }
        ) {
            if (open) firsts.forEach { g ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(g.league, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text("${g.home} v ${g.away}", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                    }
                    Text("${dayName(g.day, today)} ${g.clock}".trim(), style = MaterialTheme.typography.labelMedium, color = IndigoPrimary)
                }
            }
        }
    }
}

/** Data tab: which leagues play Monday to Thursday, so you know which secondary files to add. */
@Composable
internal fun WeekGamesCard(state: AppUiState) {
    val games = upcomingGames(state)
    val today = LocalDate.now()
    val (from, to) = remember(today) { FixtureOverview.weekWindow(today) }
    var open by remember { mutableStateOf(false) }
    val inWindow = games?.filter { !it.day.isBefore(from) && !it.day.isAfter(to) }.orEmpty()
    val byLeague = inWindow.groupBy { it.league }.toList().sortedBy { it.first }
    val skip = state.leagues.map { it.name }.filter { n -> byLeague.none { it.first == n } }.sorted()
    val fmt = java.time.format.DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
    AppCard(
        title = "Games Monday to Thursday",
        subtitle = if (games == null) "Reading the fixtures..."
        else "${from.format(fmt)} to ${to.format(fmt)}: ${inWindow.size} ${if (inWindow.size == 1) "game" else "games"} in ${byLeague.size} ${if (byLeague.size == 1) "league" else "leagues"}. Add secondary data only for these leagues.",
        accentColor = DrawAmber,
        onClick = { open = !open }
    ) {
        byLeague.forEach { (name, g) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 1.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.weight(1f))
                Text("${g.size}", style = MaterialTheme.typography.titleSmall, color = IndigoPrimary)
            }
            if (open) g.sortedBy { it.sortKey }.forEach {
                Text("${dayName(it.day, today)} ${it.clock} · ${it.home} v ${it.away}".replace("  ", " "), style = MaterialTheme.typography.labelMedium, color = TextMuted)
            }
        }
        if (games != null && byLeague.isNotEmpty()) Text(if (open) "Tap to hide the games" else "Tap to see the games", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        if (games != null && skip.isNotEmpty()) Text("No games, skip: " + skip.joinToString(", "), style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
    }
}

/** Data tab: typed-in scores that copy a game the matches file already has (the one-day-late copies). */
@Composable
internal fun TidyScoresCard(state: AppUiState) {
    val league = state.selected ?: return
    var rev by remember { mutableStateOf(0) }
    var confirm by remember { mutableStateOf(false) }
    var done by remember(league.id) { mutableStateOf<Int?>(null) }
    val count by produceState(0, league.id, rev, state.scores.size, state.isLoading) {
        if (!state.isLoading) value = withContext(Dispatchers.IO) { com.predictengines.app.data.NearDates.duplicateCount(league) }
    }
    if (count == 0 && done == null) return
    AppCard(
        title = "Tidy duplicate scores",
        subtitle = if (count > 0) "${league.name}: $count of the scores you typed in are also in the matches file, under a date one or two days different. They are the same games. Removing the typed-in copies leaves each game once. A backup is saved first and the matches file is not touched."
        else "${league.name}: no duplicate scores left.",
        accentColor = DrawAmber
    ) {
        done?.let { Text("Removed $it.", style = MaterialTheme.typography.labelMedium, color = TextMuted) }
        if (count > 0) com.predictengines.app.ui.components.SecondaryButton("Remove $count duplicate scores", onClick = { confirm = true })
    }
    if (confirm) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Remove $count duplicate scores?") },
        text = { Text("Only the scores you typed in for ${league.name} that the matches file already has. A backup is saved first.") },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                confirm = false
                done = com.predictengines.app.data.NearDates.removeDuplicates(league)
                rev++
            }) { Text("Remove") }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}

/** A thin progress bar with the current step, shown while the app works out the picks again (settling, recalculating). */
@Composable
internal fun BusyBar(state: AppUiState, label: String) {
    val busy = state.isLoading || state.topPicksLoading || state.importBusy
    if (!busy) return
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = IndigoPrimary)
        Text(
            state.loadStep.ifBlank { label },
            style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.padding(top = 4.dp)
        )
    }
}

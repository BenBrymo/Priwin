package com.predictengines.app.ui.screens

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import com.predictengines.app.data.EarlyPack
import com.predictengines.app.data.GameRef
import com.predictengines.app.data.ListPicksStore
import com.predictengines.app.data.ListRefresh
import com.predictengines.app.data.PackStamp
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.data.DateUtils
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.time.DayOfWeek
import java.time.LocalDate

/** Played games in the lists that still have no result (one per list and game). */
internal fun awaitingResults(state: AppUiState): List<com.predictengines.app.data.ListPicksStore.Entry> =
    state.listEntries.filter { e ->
        e.source in ListPicksStore.SOURCES && DateUtils.isPlayed(e.date, e.time) &&
            com.predictengines.app.data.fixtureKey(e.leagueId, e.date, e.home, e.away) !in state.postponed &&
            state.marks[PredictionRecord.idOf(e.leagueId, e.date, e.home, e.away, e.source, e.key)]?.correct == null
    }

/**
 * Runs before anything is published. [kind] is "pack" or "early". Checks, in order: the Thursday pack is not already out (early only, a hard stop),
 * it is Monday (early only, can be overridden), and every played game of the lists has its result (can be overridden). Then calls [onGo].
 */
@Composable
internal fun PublishGuard(state: AppUiState, kind: String, onGo: () -> Unit, onDone: () -> Unit) {
    var dayOk by remember { mutableStateOf(false) }
    var resultsOk by remember { mutableStateOf(false) }
    val today = remember { LocalDate.now() }
    val thisWeek = remember { EarlyPack.weekId(today) }
    val thursdayOut = kind == "early" && (PackStamp.thursdayOn(today) || (PackStamp.week == thisWeek && PackStamp.part == 2))
    val awaiting = awaitingResults(state)
    when {
        thursdayOut -> AlertDialog(
            onDismissRequest = onDone,
            title = { Text("Thursday pack is already published") },
            text = { Text("This week's Thursday pack is out. Publishing the early pack now would put Monday's slips over it. If you really need to, switch Thursday pack off first.") },
            confirmButton = { TextButton(onClick = onDone) { Text("OK") } }
        )
        kind == "early" && today.dayOfWeek != DayOfWeek.MONDAY && !dayOk -> AlertDialog(
            onDismissRequest = onDone,
            title = { Text("Early pack is for Monday") },
            text = { Text("Today is ${today.dayOfWeek.getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.ENGLISH)}. Publish the early pack anyway?") },
            confirmButton = { TextButton(onClick = { dayOk = true }) { Text("Publish anyway", color = LossRed) } },
            dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
        )
        awaiting.isNotEmpty() && !resultsOk -> {
            val byList = awaiting.groupBy { it.source }
            AlertDialog(
                onDismissRequest = onDone,
                title = { Text("${awaiting.map { it.leagueId + it.date + it.home + it.away }.distinct().size} games still have no result") },
                text = {
                    Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                        Text("The lists are not accurate until these results are in.", style = MaterialTheme.typography.bodyMedium)
                        byList.forEach { (src, list) ->
                            Text("${ListPicksStore.label(src)} (${list.size})", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
                            list.take(6).forEach { Text("${it.homeDisplay.ifBlank { it.home }} v ${it.awayDisplay.ifBlank { it.away }} · ${it.date}", style = MaterialTheme.typography.bodySmall, color = TextMuted) }
                            if (list.size > 6) Text("and ${list.size - 6} more", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                        }
                    }
                },
                confirmButton = {
                    Column {
                        TextButton(onClick = { ListRefresh.checkRefs?.invoke(awaiting.map { GameRef(it.leagueId, it.date, it.home, it.away) }.distinctBy { it.leagueId + it.date + it.home + it.away }) }) { Text("Check all results now", color = WinGreen) }
                        TextButton(onClick = { resultsOk = true }) { Text("Publish anyway", color = LossRed) }
                        TextButton(onClick = onDone) { Text("Cancel") }
                    }
                }
            )
        }
        else -> LaunchedEffect(Unit) { onGo(); onDone() }
    }
}

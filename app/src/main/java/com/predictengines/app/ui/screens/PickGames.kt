package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.FixtureTimes
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary

/** Priwin only: tick some games of one league (played or coming) and give them one date and time in one go. */
object PickGames {
    var on by mutableStateOf(false)
    var leagueId by mutableStateOf("")
    val chosen = mutableStateMapOf<String, FixtureTimes.Game>()

    fun key(date: String, home: String, away: String) = "$date|$home|$away"

    fun stop() { on = false; chosen.clear() }
}

@Composable
internal fun PickBar(leagueId: String) {
    if (com.predictengines.app.BuildConfig.LITE || leagueId.isBlank()) return
    var dialog by remember { mutableStateOf(false) }
    // the ticks belong to one league; changing league starts again
    if (PickGames.on && PickGames.leagueId != leagueId) PickGames.stop()
    AppCard(accentColor = IndigoPrimary) {
        if (!PickGames.on) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Fix several games at once", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = { PickGames.leagueId = leagueId; PickGames.chosen.clear(); PickGames.on = true }) { Text("Select games", color = IndigoPrimary) }
            }
        } else {
            Text("${PickGames.chosen.size} selected. Tick the games on the cards.", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(enabled = PickGames.chosen.isNotEmpty(), onClick = { dialog = true }) { Text("Set date and time", color = IndigoPrimary) }
                TextButton(onClick = { PickGames.stop() }) { Text("Cancel", color = TextMuted) }
            }
        }
    }
    if (dialog) {
        var dateText by remember { mutableStateOf("") }
        var timeText by remember { mutableStateOf("") }
        var overwrite by remember { mutableStateOf(false) }
        val dateOk = dateText.isBlank() || FixtureTimes.parseDate(dateText) != null
        val timeOk = timeText.isBlank() || FixtureTimes.valid(timeText)
        val ok = dateOk && timeOk && (dateText.isNotBlank() || timeText.isNotBlank())
        AlertDialog(
            onDismissRequest = { dialog = false },
            title = { Text("Date and time for ${PickGames.chosen.size} games") },
            text = {
                Column {
                    OutlinedTextField(
                        value = dateText, onValueChange = { dateText = it.filter { c -> c.isDigit() || c == '-' || c == '/' || c == '.' }.take(10) },
                        label = { Text("Date, like 2026-12-13 or 13/12/2026") }, singleLine = true, isError = !dateOk, modifier = Modifier.padding(top = 8.dp)
                    )
                    OutlinedTextField(
                        value = timeText, onValueChange = { timeText = it.filter { c -> c.isDigit() || c == ':' }.take(5) },
                        label = { Text("Time, like 19:00") }, singleLine = true, isError = !timeOk, modifier = Modifier.padding(top = 8.dp)
                    )
                    Text("Leave the date empty to keep each game's own date. Leave the time empty to keep each game's own time.", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                        Checkbox(checked = overwrite, onCheckedChange = { overwrite = it })
                        Text("Also change the time of games that already have one", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    }
                    Text("The picks, ticks and choices of the games move with them.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
            },
            confirmButton = {
                TextButton(enabled = ok, onClick = {
                    FixtureTimes.setMany(PickGames.leagueId, PickGames.chosen.values.toList(), FixtureTimes.parseDate(dateText).orEmpty(), timeText, onlyUnknownTime = !overwrite)
                    dialog = false; PickGames.stop()
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { dialog = false }) { Text("Cancel", color = LossRed) } }
        )
    }
}

@Composable
internal fun PickBox(leagueId: String, date: String, home: String, away: String, time: String, mHome: String? = null, mAway: String? = null) {
    if (com.predictengines.app.BuildConfig.LITE || !PickGames.on || PickGames.leagueId != leagueId) return
    val k = PickGames.key(date, home, away)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = k in PickGames.chosen, onCheckedChange = {
            if (it) PickGames.chosen[k] = FixtureTimes.Game(date, home, away, mHome ?: home, mAway ?: away, time) else PickGames.chosen.remove(k)
        })
        Text("Select this game", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
    }
}

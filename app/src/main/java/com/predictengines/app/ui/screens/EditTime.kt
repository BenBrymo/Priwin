package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.FixtureTimes
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.TextMuted

/**
 * Priwin only: sets the real date and kick-off time of a game (played, past or coming). What is typed is the final answer for
 * that game. Its picks, ticks and choices move with it. [mHome]/[mAway] are the names as the matches file spells them.
 */
@Composable
internal fun EditTimeButton(
    leagueId: String, date: String, home: String, away: String, time: String,
    small: Boolean = false, mHome: String? = null, mAway: String? = null
) {
    if (com.predictengines.app.BuildConfig.LITE || leagueId.isBlank()) return
    var open by remember { mutableStateOf(false) }
    val mh = mHome ?: home
    val ma = mAway ?: away
    val edited = FixtureTimes.isEdited(leagueId, date, home, away)
    TextButton(onClick = { open = true }) {
        Text(
            if (edited) "Date/time edited · change" else if (FixtureTimes.unknown(time)) "Set date and time" else "Edit date and time",
            color = if (edited) DrawAmber else IndigoPrimary,
            style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge
        )
    }
    if (open) {
        var dateText by remember { mutableStateOf(date) }
        var timeText by remember { mutableStateOf(if (FixtureTimes.unknown(time)) "" else time.trim().take(5)) }
        val dateOk = FixtureTimes.parseDate(dateText) != null
        val timeOk = timeText.isBlank() || FixtureTimes.valid(timeText)
        val ok = dateOk && timeOk
        val canWhole = FixtureTimes.selectedLeagueId() == leagueId
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Date and kick-off time") },
            text = {
                Column {
                    Text("$home v $away", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    OutlinedTextField(
                        value = dateText, onValueChange = { dateText = it.filter { c -> c.isDigit() || c == '-' || c == '/' || c == '.' }.take(10) },
                        label = { Text("Date, like 2026-12-13 or 13/12/2026") }, singleLine = true,
                        isError = !dateOk, modifier = Modifier.padding(top = 8.dp)
                    )
                    OutlinedTextField(
                        value = timeText, onValueChange = { timeText = it.filter { c -> c.isDigit() || c == ':' }.take(5) },
                        label = { Text("Time, like 19:00 (your phone's time)") }, singleLine = true,
                        isError = !timeOk, modifier = Modifier.padding(top = 8.dp)
                    )
                    Text("What you type here is final for this game. Its results are looked for within 3 days of this date.", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
                    if (canWhole) TextButton(enabled = ok, onClick = {
                        FixtureTimes.moveWhole?.invoke(leagueId, date, FixtureTimes.parseDate(dateText).orEmpty(), timeText); open = false
                    }) {
                        Text("Use for every game of this league on $date (the time only for games that have none)", style = MaterialTheme.typography.labelMedium)
                    }
                    if (edited) TextButton(onClick = { FixtureTimes.reset(leagueId, date, home, away, mh, ma); open = false }) { Text("Reset to the file's date and time", color = DrawAmber) }
                }
            },
            confirmButton = {
                TextButton(enabled = ok, onClick = {
                    FixtureTimes.set(leagueId, date, home, away, mh, ma, FixtureTimes.parseDate(dateText).orEmpty(), timeText); open = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        )
    }
}

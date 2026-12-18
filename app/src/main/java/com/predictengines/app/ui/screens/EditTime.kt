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

/** Priwin only: sets the real kick-off time of a game (the file says 00:00 or the wrong time). Only the time changes. */
@Composable
internal fun EditTimeButton(leagueId: String, date: String, home: String, away: String, time: String, small: Boolean = false) {
    if (com.predictengines.app.BuildConfig.LITE || leagueId.isBlank()) return
    var open by remember { mutableStateOf(false) }
    val edited = FixtureTimes.isEdited(leagueId, date, home, away)
    TextButton(onClick = { open = true }) {
        Text(
            if (edited) "Time edited · change" else if (FixtureTimes.unknown(time)) "Set kick-off time" else "Edit time",
            color = if (edited) DrawAmber else IndigoPrimary,
            style = if (small) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge
        )
    }
    if (open) {
        var text by remember { mutableStateOf(if (FixtureTimes.unknown(time)) "" else time.trim().take(5)) }
        val ok = FixtureTimes.valid(text)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Kick-off time") },
            text = {
                Column {
                    Text("$home v $away · $date", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    OutlinedTextField(
                        value = text, onValueChange = { text = it.filter { c -> c.isDigit() || c == ':' }.take(5) },
                        label = { Text("Time, like 19:00 (your phone's time)") }, singleLine = true,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    if (FixtureTimes.unknown(time) && !edited) Text("The file gives no real time for this game.", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
                    TextButton(enabled = ok, onClick = { FixtureTimes.set(leagueId, date, home, away, text, true); open = false }) {
                        Text("Use for every game of this league on this date that has no time", style = MaterialTheme.typography.labelMedium)
                    }
                    if (edited) TextButton(onClick = { FixtureTimes.reset(leagueId, date, home, away); open = false }) { Text("Reset to the file's time", color = DrawAmber) }
                }
            },
            confirmButton = { TextButton(enabled = ok, onClick = { FixtureTimes.set(leagueId, date, home, away, text, false); open = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
        )
    }
}

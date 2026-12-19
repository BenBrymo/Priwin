package com.predictengines.app.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.ReleaseNotes
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen

/** On the first open after an update: what changed and what was fixed. */
@Composable
fun ReleaseNotesPrompt() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.applicationContext.getSharedPreferences("release_notes", Context.MODE_PRIVATE) }
    val cur = remember { ReleaseNotes.current() }
    val notes = remember {
        val seen = prefs.getString("seen", null)
        if (seen == cur) emptyList() else ReleaseNotes.since(seen)
    }
    var show by remember { mutableStateOf(notes.isNotEmpty()) }
    // nothing to say for this app, or a fresh install: just remember the version
    androidx.compose.runtime.LaunchedEffect(Unit) { if (notes.isEmpty()) prefs.edit().putString("seen", cur).apply() }
    if (!show) return
    fun close() { prefs.edit().putString("seen", cur).apply(); show = false }
    AlertDialog(
        onDismissRequest = { close() },
        title = { Text("What's new") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                notes.forEach { n ->
                    Text("Version ${n.version}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = WinGreen, modifier = Modifier.padding(top = 6.dp))
                    ReleaseNotes.lines(n).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.padding(top = 3.dp)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { close() }) { Text("Got it", color = IndigoPrimary) } }
    )
}

/** The notes of the latest versions, kept in settings. */
@Composable
fun ReleaseNotesCard() {
    val shown = remember { ReleaseNotes.ALL.filter { ReleaseNotes.lines(it).isNotEmpty() }.take(8) }
    AppCard(title = "What's new", subtitle = "Version ${ReleaseNotes.current()}", accentColor = WinGreen) {
        shown.forEach { n ->
            Text("Version ${n.version}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.padding(top = 8.dp))
            ReleaseNotes.lines(n).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = TextMuted, modifier = Modifier.fillMaxWidth().padding(top = 2.dp)) }
        }
    }
}

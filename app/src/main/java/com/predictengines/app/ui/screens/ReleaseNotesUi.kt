package com.predictengines.app.ui.screens

import com.predictengines.app.ui.theme.BrandPrimaryText
import com.predictengines.app.ui.theme.OutlineSubtle
import androidx.compose.material3.HorizontalDivider
import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.items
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
    var all by remember { mutableStateOf(false) }
    // nothing to say for this app, or a fresh install: just remember the version
    androidx.compose.runtime.LaunchedEffect(Unit) { if (notes.isEmpty()) prefs.edit().putString("seen", cur).apply() }
    if (all) WhatsNewScreen(onClose = { all = false })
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
        confirmButton = { TextButton(onClick = { close() }) { Text("Got it", color = IndigoPrimary) } },
        dismissButton = { TextButton(onClick = { all = true }) { Text("See everything", color = TextMuted) } }
    )
}

/** Settings row that opens the full "What's new" screen. */
@Composable
fun ReleaseNotesCard() {
    var open by remember { mutableStateOf(false) }
    if (com.predictengines.app.BuildConfig.LITE) Column(Modifier.fillMaxWidth()) {
        HorizontalDivider(color = OutlineSubtle)
        Text("What's new", style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.padding(top = 8.dp))
        Text("Version ${ReleaseNotes.current()}", style = MaterialTheme.typography.bodyMedium, color = TextMuted)
        TextButton(onClick = { open = true }) { Text("See all changes", color = BrandPrimaryText) }
    } else AppCard(title = "What's new", subtitle = "Version ${ReleaseNotes.current()}", accentColor = WinGreen) {
        Text("See what changed and what was fixed in every version.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
        TextButton(onClick = { open = true }) { Text("Open what's new", color = IndigoPrimary) }
    }
    if (open) WhatsNewScreen(onClose = { open = false })
}

/** Full screen: one card per version, newest first. */
@Composable
fun WhatsNewScreen(onClose: () -> Unit) {
    val shown = remember { ReleaseNotes.ALL.filter { ReleaseNotes.lines(it).isNotEmpty() } }
    androidx.compose.ui.window.Dialog(onDismissRequest = onClose, properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = com.predictengines.app.ui.theme.DeepSpace) {
            Column(Modifier.fillMaxSize()) {
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 24.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("What's new", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = onClose) { Text("Close", color = if (com.predictengines.app.BuildConfig.LITE) BrandPrimaryText else IndigoPrimary) }
                }
                androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)) {
                    items(shown.size) { i ->
                        val n = shown[i]
                        if (com.predictengines.app.BuildConfig.LITE) Column(Modifier.fillMaxWidth()) {
                            Text("Version ${n.version}", style = MaterialTheme.typography.titleMedium, color = if (i == 0) BrandPrimaryText else TextPrimary)
                            if (n.version == ReleaseNotes.current()) Text("You are on this version", style = MaterialTheme.typography.labelMedium, color = TextMuted)
                            ReleaseNotes.lines(n).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.padding(top = 3.dp)) }
                            HorizontalDivider(color = OutlineSubtle, modifier = Modifier.padding(top = 12.dp))
                        } else AppCard(title = "Version ${n.version}", subtitle = if (n.version == ReleaseNotes.current()) "You are on this version" else null, accentColor = if (i == 0) WinGreen else IndigoPrimary) {
                            ReleaseNotes.lines(n).forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.padding(top = 3.dp)) }
                        }
                    }
                }
            }
        }
    }
}

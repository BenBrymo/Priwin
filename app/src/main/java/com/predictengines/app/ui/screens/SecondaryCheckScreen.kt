package com.predictengines.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.predictengines.app.data.CsvParser
import com.predictengines.app.data.Match
import com.predictengines.app.data.SecondaryCheck
import com.predictengines.app.data.SecondaryCheck.Kind
import com.predictengines.app.data.TeamMatcher
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.SecondaryButton
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun SecondaryCheckDialog(state: AppUiState, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            SecondaryContent(state, onDismiss)
        }
    }
}

private fun kindColor(k: Kind): Color = when (k) {
    Kind.MATCH -> WinGreen
    Kind.SCORE -> LossRed
    Kind.DATE -> DrawAmber
    Kind.ONLY_SEC -> IndigoPrimary
    Kind.ONLY_MAIN -> DrawAmber
    Kind.DUP -> LossRed
}

@Composable
private fun SecondaryContent(state: AppUiState, onClose: () -> Unit) {
    val context = LocalContext.current
    var leagueId by remember { mutableStateOf(state.selected?.id ?: state.leagues.firstOrNull()?.id) }
    var rev by remember { mutableStateOf(0) }
    var filter by remember { mutableStateOf<Kind?>(null) }
    var showLinked by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf(false) }
    val league = state.leagues.firstOrNull { it.id == leagueId }
    fun fileFor(id: String) = File(context.filesDir, SecondaryCheck.fileName(id))

    var secText by remember(leagueId) { mutableStateOf(leagueId?.let { id -> fileFor(id).takeIf { it.exists() }?.readText(Charsets.UTF_8) }) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val id = leagueId
        if (uri == null) android.widget.Toast.makeText(context, "No file picked", android.widget.Toast.LENGTH_SHORT).show()
        if (uri != null && id != null) {
            val text = try { context.contentResolver.openInputStream(uri)?.use { String(it.readBytes(), Charsets.UTF_8) } } catch (e: Exception) { null }
            if (text == null) error = "Couldn't read that file."
            else {
                val parsed = CsvParser.parseMatches(text)
                if (parsed.error != null) error = parsed.error
                else {
                    error = null; fileFor(id).writeText(text, Charsets.UTF_8); secText = text; rev++
                    if (SecondaryCheck.enabled(id)) SecondaryCheck.onChanged(id)
                    android.widget.Toast.makeText(context, "Read ${parsed.rows.size} games" + (if (parsed.skipped > 0) " (${parsed.skipped} rows skipped)" else ""), android.widget.Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val result by produceState<Pair<SecondaryCheck.Result, Int>?>(null, leagueId, secText, rev) {
        val id = leagueId; val l = league; val t = secText
        value = if (id == null || l == null || t == null) null else withContext(Dispatchers.IO) {
            try {
                val sec: List<Match> = CsvParser.parseMatches(t).rows
                val main = SecondaryCheck.mainMatches(l)
                SecondaryCheck.compare(id, main, sec) to sec.size
            } catch (e: Throwable) { error = "Check failed: ${e.javaClass.simpleName} ${e.message}"; null }
        }
    }

    val mainTeams: List<String> = remember(leagueId, rev, secText) {
        val l = league
        if (l == null) emptyList() else SecondaryCheck.mainMatches(l).let { m -> (m.map { it.homeTeam } + m.map { it.awayTeam }).distinct().sorted() }
    }

    if (confirmRemove) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmRemove = false },
        title = { Text("Remove the secondary data?") },
        text = { Text("The secondary file for ${league?.name ?: "this league"} is deleted from the phone, \"Use in the lists\" is turned off and your score choices are cleared. The lists go back to the main data only. Your main file is not touched.") },
        confirmButton = {
            TextButton(onClick = {
                val id = leagueId
                if (id != null) {
                    fileFor(id).delete()
                    secText = null
                    filter = null
                    SecondaryCheck.forget(id)
                    rev++
                }
                confirmRemove = false
            }) { Text("Remove", color = LossRed) }
        },
        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Cancel") } }
    )
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Secondary data check", style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.weight(1f))
            TextButton(onClick = onClose) { Text("Close", color = IndigoPrimary) }
        }
        BusyBar(state, "Settling picks and working out the lists again...")
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(state.leagues) { l ->
                        PillChip(l.name, selected = l.id == leagueId, onClick = { leagueId = l.id; filter = null; error = null })
                    }
                }
            }
            item {
                AppCard(
                    title = "Secondary file",
                    subtitle = "Pick the early results file for this league. Nothing in your main data is changed. The file is kept on this phone, so you only pick it again when you have a newer one."
                ) {
                    val r = result
                    if (secText == null) Text("No secondary file yet for ${league?.name ?: "this league"}.", color = TextMuted)
                    else if (r == null) Text("Checking the file...", color = TextMuted)
                    else Text("${r.second} games · ${r.first.secFrom ?: "?"} to ${r.first.secTo ?: "?"}", color = TextPrimary)
                    error?.let { Text(it, color = LossRed) }
                    SecondaryButton(if (secText == null) "Pick secondary file" else "Replace file", onClick = { picker.launch(arrayOf("*/*")) })
                    if (secText != null) SecondaryButton("Remove secondary data", onClick = { confirmRemove = true })
                }
            }
            item {
                val on = leagueId?.let { SecondaryCheck.enabled(it) } == true
                var shown by remember(leagueId, rev) { mutableStateOf(on) }
                AppCard(
                    title = "Use in the lists",
                    subtitle = "On: this league's lists are worked out again with the secondary games added. A game with a different score uses your choice (main by default). Games only the main file has are left out. Off: everything goes back to the main data only. Early picks are not tagged separately yet.",
                    accentColor = WinGreen
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (shown) "On for ${league?.name ?: ""}" else "Off", color = TextPrimary, modifier = Modifier.weight(1f))
                        androidx.compose.material3.Switch(
                            checked = shown, enabled = secText != null && leagueId != null,
                            onCheckedChange = { v -> shown = v; SecondaryCheck.setEnabled(leagueId!!, v) }
                        )
                    }
                    if (secText == null) Text("Pick a secondary file first.", color = TextMuted)
                }
            }
            val r = result?.first
            if (r != null) {
                if (r.unlinked.isNotEmpty()) item {
                    AppCard(
                        title = "Teams to link (${r.unlinked.size})",
                        subtitle = "These names are in the secondary file but could not be matched to a team in the main file. Tap the right team. A team that is new to the league (just promoted) has no match, and that is fine: its games are skipped.",
                        accentColor = DrawAmber
                    ) {
                        val free = mainTeams.filter { it !in r.links.values }
                        r.unlinked.forEach { name ->
                            Text(name, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(TeamMatcher.suggest(name, free).take(5)) { cand ->
                                    PillChip("= $cand", selected = false, onClick = { SecondaryCheck.setLink(leagueId!!, name, cand); rev++ })
                                }
                            }
                        }
                    }
                }
                val stray = r.rows.filter { it.kind == Kind.ONLY_MAIN }.flatMap { listOf(it.home, it.away) }.distinct().filter { it !in r.links.values }.sorted()
                if (stray.isNotEmpty()) item {
                    AppCard(
                        title = "Same club, spelled two ways (${stray.size})",
                        subtitle = "These names are in your main file but match no team in the secondary file. Often it is the same club under another spelling, so its games look missing. Tap the right club to join the two names. This changes your team-name links in the whole app, not your files.",
                        accentColor = LossRed
                    ) {
                        val targets = r.links.values.distinct()
                        stray.forEach { name ->
                            Text(name, color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(TeamMatcher.suggest(name, targets).take(4)) { cand ->
                                    PillChip("same as $cand", selected = false, onClick = { SecondaryCheck.linkNames(name, cand); rev++ })
                                }
                            }
                        }
                    }
                }
                item {
                    AppCard(title = "Linked teams (${r.links.size})", onClick = { showLinked = !showLinked }) {
                        if (!showLinked) Text("Tap to see them. ${r.autoLinks.size} were linked by name, ${r.links.size - r.autoLinks.size} by you.", color = TextMuted)
                        else r.links.forEach { (s, m) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("$s  →  $m" + if (s in r.autoLinks) "  (auto)" else "", color = TextPrimary, modifier = Modifier.weight(1f))
                                if (s !in r.autoLinks) TextButton(onClick = { SecondaryCheck.setLink(leagueId!!, s, null); rev++ }) { Text("Unlink", color = LossRed) }
                            }
                        }
                    }
                }
                item {
                    val counts = r.rows.groupingBy { it.kind }.eachCount()
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { PillChip("All ${r.rows.size}", selected = filter == null, onClick = { filter = null }) }
                        items(Kind.values().toList()) { k ->
                            PillChip("${k.label} ${counts[k] ?: 0}", selected = filter == k, onClick = { filter = if (filter == k) null else k }, accent = kindColor(k))
                        }
                    }
                    r.shiftNote?.let { Text(it + " Treated as the same games. The lists use the secondary dates.", color = DrawAmber, modifier = Modifier.padding(top = 6.dp)) }
                    if (r.skippedGames > 0) Text("${r.skippedGames} secondary games were not checked because a team is not linked.", color = TextMuted, modifier = Modifier.padding(top = 6.dp))
                }
                val chosen = SecondaryCheck.secondaryChosen(leagueId!!)
                items(r.rows.filter { filter == null || it.kind == filter }) { row ->
                    AppCard(title = "${row.home} v ${row.away}", accentColor = kindColor(row.kind), subtitle = row.kind.label) {
                        when (row.kind) {
                            Kind.MATCH -> Text("${row.mainScore} in both files · ${row.mainDate}" + if (row.shift != 0) " (secondary: ${row.secDate})" else "", color = TextMuted)
                            Kind.SCORE -> {
                                Text("Main: ${row.mainScore}   ·   Secondary: ${row.secScore}   (${row.mainDate})", color = TextPrimary)
                                val sec = row.key in chosen
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PillChip("Use main", selected = !sec, onClick = { SecondaryCheck.setChoice(leagueId!!, row.key, false); rev++ })
                                    PillChip("Use secondary", selected = sec, onClick = { SecondaryCheck.setChoice(leagueId!!, row.key, true); rev++ })
                                }
                                Text("Main is used unless you change it. Nothing is changed in the files.", color = TextMuted)
                            }
                            Kind.DATE -> Text(
                                if (row.mainScore == row.secScore) "Same score (${row.mainScore}). Main says ${row.mainDate}, secondary says ${row.secDate}: main is ${row.days} ${if (row.days == 1) "day" else "days"} ${if (row.shift > 0) "later" else "earlier"}. Treated as the same game, not postponed. The lists use the secondary date."
                                else "Main ${row.mainDate} · Secondary ${row.secDate} · ${row.days} days apart, and the score differs: main ${row.mainScore}, secondary ${row.secScore}. Check which is right.", color = TextPrimary)
                            Kind.ONLY_SEC -> Text("${row.secScore} on ${row.secDate}. New in the secondary file, so it is added to the early pack only.", color = TextPrimary)
                            Kind.DUP -> Text("${row.mainScore} is in your main file twice: dated ${row.mainDate} and ${row.secDate}. It is one game. The copy dated ${row.mainDate} does not match the secondary file, so it is the extra one. Not postponed. With Use in the lists on, the extra copy is left out.", color = TextPrimary)
                            Kind.ONLY_MAIN -> Text("${row.mainScore} on ${row.mainDate}. In the main file but not the secondary one. It may have been postponed. It is left out of the early pack.", color = TextPrimary)
                        }
                    }
                }
            }
        }
    }
}

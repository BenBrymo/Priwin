package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.predictengines.app.data.LiteLists
import com.predictengines.app.data.SlipSnapshots
import com.predictengines.app.data.SlipSnapshots.Game
import com.predictengines.app.data.SlipSnapshots.Snap
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState

private fun listName(source: String) = LiteLists.ALL.firstOrNull { it.second == source }?.first ?: source

/** Data tab (Priwin): opens the saved Monday and Thursday lists. */
@Composable
internal fun SavedWeeksCard(state: AppUiState) {
    var open by remember { mutableStateOf(false) }
    AppCard(
        title = "Monday and Thursday lists",
        subtitle = "Every time you publish the data pack, Priwin keeps a copy of all lists' slips (Monday's early lists, Thursday's updated lists). Compare them here and see which did better.",
        accentColor = WinGreen
    ) {
        PrimaryButton(text = "Open saved lists (${SlipSnapshots.items.size})", onClick = { open = true })
    }
    if (open) Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { SavedWeeksScreen(state) { open = false } }
    }
}

@Composable
private fun SavedWeeksScreen(state: AppUiState, onClose: () -> Unit) {
    val all = SlipSnapshots.items
    val weeks = all.filter { it.part != 0 }.map { it.week }.distinct().sortedDescending()
    var week by remember { mutableStateOf<String?>(null) }
    var source by remember { mutableStateOf<String?>(null) }
    var view by remember { mutableStateOf(0) } // 0 compare, 1 Monday, 2 Thursday
    var showManual by remember { mutableStateOf(false) }
    val curWeek = week?.takeIf { it in weeks } ?: weeks.firstOrNull()
    val sources = all.filter { it.week == curWeek && it.part != 0 }.map { it.source }.distinct()
    val curSource = source?.takeIf { it in sources } ?: sources.firstOrNull()
    val mon = all.firstOrNull { it.week == curWeek && it.part == 1 && it.source == curSource }
    val thu = all.firstOrNull { it.week == curWeek && it.part == 2 && it.source == curSource }
    val manual = all.filter { it.part == 0 }.sortedByDescending { it.savedAt }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Saved lists", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("Close") }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { PillChip("Weeks", !showManual, { showManual = false }) }
                item { PillChip("Slips I saved (${manual.size})", showManual, { showManual = true }) }
            }
        }
        if (showManual) {
            if (manual.isEmpty()) item { Text("Nothing here yet. Use \"Save this slip\" under any slip to keep it.", color = TextMuted, style = MaterialTheme.typography.bodyMedium) }
            items(manual, key = { it.id }) { s ->
                val (r, w, p) = SlipSnapshots.tally(state, s)
                AppCard(title = "${listName(s.source)} · ${s.title} · week of ${s.week}", subtitle = "Saved ${s.savedAt.replace('T', ' ')} · $r right · $w wrong · $p waiting", accentColor = if (w > 0) LossRed else WinGreen) {
                    SlipRows(state, s)
                    TextButton(onClick = { SlipSnapshots.remove(s.id) }) { Text("Delete", color = LossRed) }
                }
            }
            return@LazyColumn
        }
        if (weeks.isEmpty()) {
            item { Text("No saved weeks yet. They are saved by themselves when you publish the data pack on Monday and on Thursday.", color = TextMuted, style = MaterialTheme.typography.bodyMedium) }
            return@LazyColumn
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(weeks) { w -> PillChip("Week of $w", w == curWeek, { week = w }) }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(sources) { s -> PillChip(listName(s), s == curSource, { source = s }) }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { PillChip("Compare", view == 0, { view = 0 }) }
                item { PillChip("Monday", view == 1, { view = 1 }) }
                item { PillChip("Thursday", view == 2, { view = 2 }) }
            }
        }
        if (mon == null && thu == null) return@LazyColumn
        item {
            AppCard(title = "How each did", accentColor = WinGreen) {
                listOf("Monday" to mon, "Thursday" to thu).forEach { (name, s) ->
                    if (s == null) Text("$name: not saved for this list", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    else {
                        val (r, w, p) = SlipSnapshots.tally(state, s)
                        Text("$name: ${s.games.size} games in ${s.slips.size} slips · $r right · $w wrong · $p waiting" + if (r + w > 0) " · ${Math.round(r * 100.0 / (r + w))}% of settled right" else "",
                            style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text("saved ${s.savedAt.replace('T', ' ')}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
                if (mon != null && thu == null) Text("No Thursday pack yet for this list.", style = MaterialTheme.typography.bodySmall, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
                if (mon != null && thu != null) {
                    val d = SlipSnapshots.diff(mon, thu)
                    Spacer(Modifier.height(6.dp))
                    Text("After the Thursday pack", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = TextPrimary)
                    if (d.removed.isEmpty() && d.added.isEmpty() && d.changed.isEmpty()) Text("No games added, removed or changed.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    ChangeLine("Removed", d.removed.map { "${it.homeShown} v ${it.awayShown}" }, LossRed)
                    ChangeLine("Added", d.added.map { "${it.homeShown} v ${it.awayShown}" }, WinGreen)
                    ChangeLine("Changed", d.changed.map { (a, b) -> "${a.homeShown} v ${a.awayShown} (${a.label} → ${b.label})" }, DrawAmber)
                }
            }
        }
        when (view) {
            0 -> if (mon == null || thu == null) item { Text("To compare, both Monday's and Thursday's copies of this list are needed.", color = TextMuted, style = MaterialTheme.typography.bodyMedium) }
            else {
                val d = SlipSnapshots.diff(mon, thu)
                item {
                    AppCard(title = "Monday against Thursday", subtitle = "${d.same} games kept the same pick · ${d.changed.size} changed pick · ${d.removed.size} only on Monday · ${d.added.size} only on Thursday", accentColor = DrawAmber) {}
                }
                if (d.changed.isNotEmpty()) item {
                    AppCard(title = "Pick changed (${d.changed.size})", accentColor = DrawAmber) {
                        d.changed.take(60).forEach { (a, b) ->
                            Text("${a.homeShown} v ${a.awayShown}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text("Monday ${mark(SlipSnapshots.correct(state, mon.source, a))} ${a.label}  →  Thursday ${mark(SlipSnapshots.correct(state, thu.source, b))} ${b.label}", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                    }
                }
                if (d.removed.isNotEmpty()) item { GameList("Only on Monday (${d.removed.size})", mon.source, d.removed, state) }
                if (d.added.isNotEmpty()) item { GameList("Only on Thursday (${d.added.size})", thu.source, d.added, state) }
            }
            1 -> if (mon != null) item { AppCard(title = "Monday slips", accentColor = WinGreen) { SlipRows(state, mon) } }
            else -> if (thu != null) item { AppCard(title = "Thursday slips", accentColor = WinGreen) { SlipRows(state, thu) } }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun ChangeLine(title: String, items: List<String>, color: androidx.compose.ui.graphics.Color) {
    if (items.isEmpty()) return
    val shown = items.take(15).joinToString(", ") + if (items.size > 15) " and ${items.size - 15} more" else ""
    Text("$title (${items.size}): $shown", style = MaterialTheme.typography.bodySmall, color = color, modifier = Modifier.padding(top = 2.dp))
}

private fun mark(c: Boolean?) = when (c) { true -> "✓"; false -> "✗"; null -> "·" }

@Composable
private fun GameList(title: String, source: String, games: List<Game>, state: AppUiState) {
    AppCard(title = title, accentColor = TextMuted) {
        games.take(60).forEach { g -> GameRow(g, SlipSnapshots.correct(state, source, g), state) }
    }
}

@Composable
private fun GameRow(g: Game, c: Boolean?, state: AppUiState) {
    val rctx = androidx.compose.ui.platform.LocalContext.current
    val rt = if (c == null) null else com.predictengines.app.data.ResultText.text(rctx, state.extras, g.league, g.date, g.home, g.away, g.key)
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(mark(c), style = MaterialTheme.typography.titleSmall, color = when (c) { true -> WinGreen; false -> LossRed; null -> TextMuted }, modifier = Modifier.width(24.dp))
        Column(Modifier.weight(1f)) {
            Text("${g.homeShown} v ${g.awayShown}", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
            Text(g.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = WinGreen)
        }
        if (rt != null) Text(rt, style = MaterialTheme.typography.labelSmall, color = TextMuted)
    }
}

@Composable
private fun SlipRows(state: AppUiState, s: Snap) {
    s.slips.forEachIndexed { i, slip ->
        val w = slip.count { SlipSnapshots.correct(state, s.source, it) == false }
        val r = slip.count { SlipSnapshots.correct(state, s.source, it) == true }
        if (s.slips.size > 1) Text("Part ${i + 1} of ${s.slips.size} · ${slip.size} picks · $r right · $w wrong", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = TextPrimary, modifier = Modifier.padding(top = 6.dp))
        slip.forEach { g -> GameRow(g, SlipSnapshots.correct(state, s.source, g), state) }
    }
}

package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.CustomLists
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.data.SlipLayout
import com.predictengines.app.data.TopPick
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState

/** Priwin: asks for a name (with ideas to tap) and makes a copy of the slips. */
@Composable
internal fun CopyButton(onCreate: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    TextButton(onClick = { open = true }) { Text("Copy slips") }
    if (!open) return
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("Copy these slips") },
        text = {
            Column {
                Text("Give the copy a name. You can then change the market of each game, split it and set its flex.")
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    items(CustomLists.NAME_IDEAS) { n -> PillChip(n, selected = name == n, onClick = { name = n }) }
                }
            }
        },
        confirmButton = { TextButton(onClick = { open = false; onCreate(name); name = "" }) { Text("Make copy", color = WinGreen) } },
        dismissButton = { TextButton(onClick = { open = false }) { Text("Cancel") } }
    )
}

/** The copies of one list's week: a card for each (share, record, change markets, delete), then its slips with the Flex plan tools. */
internal fun LazyListScope.copyItems(keyBase: String, week: String, source: String, state: AppUiState, onOpen: (TopPick) -> Unit) {
    val mine = CustomLists.copies.values.filter { it.source == source && it.week == week }.sortedBy { it.id }
    for (c in mine) {
        val csrc = CustomLists.sourceOf(c.id)
        val picks = CustomLists.picksOf(state, c)
        item(key = "cphead_${keyBase}_${c.id}") { CopyHeader(c, picks, state) }
        flexItems("cpflex_${keyBase}_${c.id}", picks.mapIndexed { i, p -> (i + 1) to p }, source, csrc, state, flexHistoryCached(state, csrc), onOpen)
    }
}

@Composable
private fun CopyHeader(c: CustomLists.Copy, picks: List<TopPick>, state: AppUiState) {
    val csrc = CustomLists.sourceOf(c.id)
    var changing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val verdicts = picks.mapNotNull { tp -> PredictionRecord.markOf(state.marks, tp.leagueId, tp.date, tp.home, tp.away, csrc, tp.pick.key)?.correct }
    val right = verdicts.count { it }
    val wrong = verdicts.count { !it }
    AppCard(title = c.name, subtitle = "Copy of ${c.source} · ${picks.size} games · record: $right right, $wrong wrong", accentColor = DrawAmber) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Share with Priwin Picks", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Text(if (c.shared) "Priwin Picks gets this list in the next data pack." else "Only you see this copy.", style = MaterialTheme.typography.labelSmall, color = if (c.shared) WinGreen else TextMuted)
            }
            Switch(checked = c.shared, onCheckedChange = { CustomLists.put(c.copy(shared = it)) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { changing = !changing }) { Text(if (changing) "Hide markets" else "Change markets", color = WinGreen) }
            TextButton(onClick = { confirmDelete = true }) { Text("Delete copy", color = LossRed) }
        }
        if (changing) picks.forEach { tp ->
            val options = CustomLists.options(tp)
            var menu by remember(c.id, tp.pick.key) { mutableStateOf(false) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${tp.homeDisplay} v ${tp.awayDisplay}", style = MaterialTheme.typography.bodySmall, color = TextPrimary, maxLines = 1)
                    Text(tp.pick.label.substringBefore(" · "), style = MaterialTheme.typography.labelMedium, color = WinGreen, maxLines = 1)
                }
                if (options.size > 1) Box {
                    TextButton(onClick = { menu = true }) { Text("Change") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        options.forEach { (k, label) ->
                            DropdownMenuItem(text = { Text(label + if (k == tp.pick.key) "  ✓" else "") }, onClick = { menu = false; CustomLists.setMarket(c, SlipLayout.keyOf(tp), k) })
                        }
                    }
                } else Text("fixed", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this copy?") },
        text = { Text("${c.name} and its slips and flex numbers are removed. The original list is not touched.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; CustomLists.delete(c.id) }) { Text("Delete", color = LossRed) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
    )
}

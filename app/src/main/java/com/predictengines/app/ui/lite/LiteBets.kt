package com.predictengines.app.ui.lite

import com.predictengines.app.ui.theme.BrandPrimaryText
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.Bet
import com.predictengines.app.data.DateUtils
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.util.Locale

private fun money(v: Double): String = (if (v < 0) "-" else if (v > 0) "+" else "") + String.format(Locale.US, "%,.2f", Math.abs(v))

private fun statusColor(s: Bet.Status) = when (s) {
    Bet.Status.WON -> WinGreen
    Bet.Status.LOST -> LossRed
    Bet.Status.CLOSE -> DrawAmber
    Bet.Status.RUNNING -> IndigoPrimary
}

/** My Bets: the slips the user added, each tracked as results come in, with optional stake and odds. */
@Composable
fun LiteBetsScreen(
    state: AppUiState, onMoney: (String, Double?, Double?) -> Unit, onRemove: (String) -> Unit, onRemoveLeg: (String, Int) -> Unit,
    onCombine: (Set<String>) -> Unit, onUndo: () -> Unit, onOpenSlips: () -> Unit
) {
    var selecting by rememberSaveable { mutableStateOf(false) }
    var picked by remember { mutableStateOf(setOf<String>()) }
    // a bet that is gone (combined or removed) cannot stay ticked
    val live = picked.filter { id -> state.bets.any { it.id == id } }.toSet()
    var filter by rememberSaveable { mutableStateOf(0) } // 0 all, 1 running, 2 finished
    val rows = remember(state.bets, state.marks) { state.bets.map { it to it.status(state.marks) } }
    val shown = rows.filter { (_, st) -> filter == 0 || (filter == 1) == (st == Bet.Status.RUNNING) }
    val running = rows.count { it.second == Bet.Status.RUNNING }
    val won = rows.count { it.second == Bet.Status.WON }
    val lost = rows.count { it.second == Bet.Status.LOST || it.second == Bet.Status.CLOSE }
    val profits = state.bets.mapNotNull { it.profit(state.marks) }
    LazyColumn(
        contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("My Bets", style = MaterialTheme.typography.headlineMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                if (state.bets.size >= 2) TextButton(onClick = { selecting = !selecting; picked = emptySet() }) {
                    Text(if (selecting) "Cancel" else "Combine", color = BrandPrimaryText)
                }
            }
        }
        if (state.canUndoBets) item {
            AppCard(accentColor = IndigoPrimary) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bets changed", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = onUndo) { Text("Undo", color = BrandPrimaryText) }
                }
            }
        }
        item { com.predictengines.app.ui.screens.StakePlanButton(state) }
        if (selecting) item {
            AppCard(accentColor = WinGreen) {
                Text(
                    if (live.size < 2) "Tick two or more bets to join them into one." else "${live.size} bets ticked",
                    style = MaterialTheme.typography.bodyMedium, color = TextPrimary
                )
                if (live.size >= 2) {
                    Spacer(Modifier.height(8.dp))
                    com.predictengines.app.ui.components.PrimaryButton(
                        text = "Combine ${live.size} bets into one",
                        onClick = { onCombine(live); selecting = false; picked = emptySet() }
                    )
                }
            }
        }
        if (state.bets.isEmpty()) {
            item {
                AppCard(title = "No bets yet", subtitle = "On the Slips tab, press and hold a slip, or tap Add to bet.", accentColor = IndigoPrimary) {
                    TextButton(onClick = onOpenSlips) { Text("Go to Slips", color = BrandPrimaryText) }
                }
            }
            return@LazyColumn
        }
        item {
            AppCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Stat("Running", running.toString(), IndigoPrimary)
                    Stat("Won", won.toString(), WinGreen)
                    Stat("Lost", lost.toString(), LossRed)
                }
                if (profits.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    val total = profits.sum()
                    Text(
                        "Profit / loss: ${money(total)}", style = MaterialTheme.typography.titleMedium,
                        color = if (total > 0) WinGreen else if (total < 0) LossRed else TextPrimary
                    )
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Running", "Finished").withIndex().toList()) { (i, t) -> PillChip(text = t, selected = filter == i, onClick = { filter = i }) }
            }
        }
        if (shown.isEmpty()) item { Text("Nothing here.", style = MaterialTheme.typography.bodyMedium, color = TextMuted) }
        items(shown, key = { it.first.id }) { (bet, status) ->
            BetCard(bet, status, state, onMoney, onRemove, onRemoveLeg, selecting, bet.id in live) { picked = if (bet.id in live) live - bet.id else live + bet.id }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = color)
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
}

@Composable
private fun BetCard(
    bet: Bet, status: Bet.Status, state: AppUiState, onMoney: (String, Double?, Double?) -> Unit, onRemove: (String) -> Unit,
    onRemoveLeg: (String, Int) -> Unit, selecting: Boolean, ticked: Boolean, onTick: () -> Unit
) {
    var open by rememberSaveable(bet.id) { mutableStateOf(false) }
    val p = bet.progress(state.marks)
    val done = p.right + p.wrong
    val bar by animateFloatAsState(if (bet.legs.isEmpty()) 0f else done / bet.legs.size.toFloat(), tween(600, easing = FastOutSlowInEasing), label = "betBar")
    val color = statusColor(status)
    AppCard(modifier = Modifier.animateContentSize(), accentColor = color, onClick = { if (selecting) onTick() else open = !open }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (selecting) androidx.compose.material3.Checkbox(checked = ticked, onCheckedChange = { onTick() })
            Column(Modifier.weight(1f)) {
                Text(bet.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text("${p.right} right · ${p.wrong} lost · ${p.waiting} to play", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            }
            Text(status.label, style = MaterialTheme.typography.titleSmall, color = color)
        }
        Spacer(Modifier.height(8.dp))
        LinearProgressIndicator(progress = { bar }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)), color = color, trackColor = OutlineSubtle)
        bet.profit(state.marks)?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                (if (it >= 0) "Profit " else "Loss ") + money(it), style = MaterialTheme.typography.titleSmall,
                color = if (it >= 0) WinGreen else LossRed
            )
        }
        AnimatedVisibility(open && !selecting) {
            Column {
                Spacer(Modifier.height(8.dp))
                bet.legs.forEachIndexed { idx, l ->
                    val c = state.marks[l.markId(bet.source)]?.correct
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${l.homeDisplay} v ${l.awayDisplay}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(com.predictengines.app.data.LiteLabels.clean(l.label), style = MaterialTheme.typography.bodyMedium, color = WinGreen)
                            Text(l.leagueName + " · " + DateUtils.kickoffLabelWithYear(l.date, l.time), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        when {
                            c == true -> Text("✓", style = MaterialTheme.typography.titleLarge, color = WinGreen)
                            c == false -> Text("✗", style = MaterialTheme.typography.titleLarge, color = LossRed)
                            DateUtils.isPlayed(l.date, l.time) -> Text("awaiting", style = MaterialTheme.typography.labelSmall, color = DrawAmber)
                            else -> Text("to play", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        }
                        androidx.compose.material3.IconButton(onClick = { onRemoveLeg(bet.id, idx) }) {
                            androidx.compose.material3.Icon(Icons.Filled.Close, contentDescription = "Remove this game", tint = TextMuted)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                MoneyFields(bet, onMoney)
                val ctx = androidx.compose.ui.platform.LocalContext.current
                Row {
                    TextButton(onClick = { com.predictengines.app.ui.screens.shareBet(ctx, bet, state.marks) }) { Text("Bookmark slip", color = BrandPrimaryText) }
                    var confirmRemove by remember { mutableStateOf(false) }
                    androidx.compose.material3.IconButton(onClick = { confirmRemove = true }) {
                        androidx.compose.material3.Icon(Icons.Filled.Delete, contentDescription = "Remove bet", tint = LossRed)
                    }
                    if (confirmRemove) androidx.compose.material3.AlertDialog(
                        onDismissRequest = { confirmRemove = false },
                        title = { Text("Remove this bet?") },
                        text = { Text("The bet and its stake will be deleted. You can undo it right after.") },
                        confirmButton = { TextButton(onClick = { confirmRemove = false; onRemove(bet.id) }) { Text("Remove", color = LossRed) } },
                        dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Keep it") } }
                    )
                }
            }
        }
    }
}

private fun numText(v: Double?): String = v?.let { if (it == Math.floor(it)) it.toLong().toString() else it.toString() } ?: ""

/** Optional stake and odds; saved as you type. Odds are decimal (for example 2.5). */
@Composable
private fun MoneyFields(bet: Bet, onMoney: (String, Double?, Double?) -> Unit) {
    var stake by remember(bet.id) { mutableStateOf(numText(bet.stake)) }
    var odds by remember(bet.id) { mutableStateOf(numText(bet.odds)) }
    fun save(s: String, o: String) = onMoney(bet.id, s.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }, o.replace(',', '.').toDoubleOrNull()?.takeIf { it > 1.0 })
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = stake, onValueChange = { stake = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10); save(stake, odds) },
            label = { Text("Stake (optional)") }, singleLine = true, modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
        OutlinedTextField(
            value = odds, onValueChange = { odds = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(8); save(stake, odds) },
            label = { Text("Odds (optional)") }, singleLine = true, modifier = Modifier.weight(1f),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }
    val s = stake.replace(',', '.').toDoubleOrNull(); val o = odds.replace(',', '.').toDoubleOrNull()
    if (s != null && o != null && o > 1.0) {
        Text("If every pick lands: returns ${money(s * o).trimStart('+')}, profit ${money(s * o - s)}", style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.padding(top = 6.dp))
    }
}

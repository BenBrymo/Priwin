package com.predictengines.app.ui.lite

import com.predictengines.app.ui.theme.SurfaceSecondary
import com.predictengines.app.ui.theme.StatusWarningText
import com.predictengines.app.ui.theme.StatusDangerText
import com.predictengines.app.ui.theme.StatusSuccessText
import com.predictengines.app.ui.components.RowDivider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.foundation.clickable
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
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.util.Locale

private fun money(v: Double): String = (if (v < 0) "-" else if (v > 0) "+" else "") + String.format(Locale.US, "%,.2f", Math.abs(v))

/** The status colour as text: the same meaning as [statusColor], in the shade that reads well on a light or dark page. */
private fun statusTextColor(s: Bet.Status) = when (s) {
    Bet.Status.WON -> StatusSuccessText
    Bet.Status.LOST -> StatusDangerText
    Bet.Status.CLOSE -> StatusWarningText
    Bet.Status.RUNNING -> BrandPrimaryText
}

private fun signColor(v: Double) = if (v > 0) StatusSuccessText else if (v < 0) StatusDangerText else TextPrimary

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
            Row(Modifier.fillMaxWidth().tintedStrip().padding(start = 14.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Bets changed", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = onUndo) { Text("Undo", color = BrandPrimaryText) }
            }
        }
        item { com.predictengines.app.ui.screens.StakePlanButton(state) }
        if (selecting) item {
            Column(Modifier.fillMaxWidth().tintedStrip().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    if (live.size < 2) "Tick 2 or more bets to join" else "${live.size} bets ticked",
                    style = MaterialTheme.typography.titleSmall, color = TextPrimary
                )
                if (live.size >= 2) com.predictengines.app.ui.components.PrimaryButton(
                    text = "Combine ${live.size} bets",
                    onClick = { onCombine(live); selecting = false; picked = emptySet() },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (state.bets.isEmpty()) {
            item {
                Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No bets yet", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                    Text("On Slips, press and hold a slip or tap Add to bet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    com.predictengines.app.ui.components.PrimaryButton(text = "Go to Slips", onClick = onOpenSlips, modifier = Modifier.fillMaxWidth())
                }
            }
            return@LazyColumn
        }
        item {
            // the one tinted block of the screen: how all the bets are doing
            Column(Modifier.fillMaxWidth().tintedStrip().padding(horizontal = 16.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    Stat("Running", running.toString(), BrandPrimaryText, Modifier.weight(1f))
                    Stat("Won", won.toString(), StatusSuccessText, Modifier.weight(1f))
                    Stat("Lost", lost.toString(), StatusDangerText, Modifier.weight(1f))
                }
                if (profits.isNotEmpty()) {
                    val total = profits.sum()
                    HorizontalDivider(color = OutlineSubtle)
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Profit / loss", style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
                        Text(money(total), style = MaterialTheme.typography.titleLarge, color = signColor(total))
                    }
                }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(listOf("All", "Running", "Finished").withIndex().toList()) { (i, t) -> PillChip(text = t, selected = filter == i, onClick = { filter = i }) }
            }
        }
        if (shown.isEmpty()) item { Text("Nothing here.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
        items(shown, key = { it.first.id }) { (bet, status) ->
            BetCard(bet, status, state, onMoney, onRemove, onRemoveLeg, selecting, bet.id in live) { picked = if (bet.id in live) live - bet.id else live + bet.id }
        }
    }
}

/** A borderless tinted background for the few things that must stand apart from the list. */
private fun Modifier.tintedStrip(): Modifier = clip(RoundedCornerShape(14.dp)).background(SurfaceSecondary)

@Composable
private fun Stat(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    Column(modifier.semantics(mergeDescendants = true) { }) {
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
    val tight = tightLayout()
    val badge: @Composable (Modifier) -> Unit = { m ->
        Text(
            status.label, style = MaterialTheme.typography.labelLarge, color = statusTextColor(status),
            modifier = m.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.12f)).padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        HorizontalDivider(color = OutlineSubtle)
        Column(
            Modifier.fillMaxWidth().padding(top = 4.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (selecting && ticked) SurfaceSecondary else androidx.compose.ui.graphics.Color.Transparent)
                .semantics { if (selecting) selected = ticked }
                .clickable(role = Role.Button) { if (selecting) onTick() else open = !open }
                .padding(horizontal = if (selecting) 8.dp else 0.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (selecting) androidx.compose.material3.Checkbox(checked = ticked, onCheckedChange = { onTick() })
                Column(Modifier.weight(1f)) {
                    Text(bet.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("${p.right} right · ${p.wrong} lost · ${p.waiting} to play", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    val entered = listOfNotNull(bet.stake?.let { "Stake ${numText(it)}" }, bet.odds?.let { "Odds ${numText(it)}" })
                    if (entered.isNotEmpty()) Text(entered.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                    // under the title when a badge beside it would squeeze the text
                    if (tight) badge(Modifier.padding(top = 4.dp))
                }
                if (!tight) badge(Modifier.padding(start = 8.dp))
                if (!selecting) androidx.compose.material3.Icon(
                    if (open) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                    contentDescription = if (open) "Hide games" else "Show games", tint = TextSecondary
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { bar }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(50)), color = color, trackColor = OutlineSubtle)
            bet.profit(state.marks)?.let {
                Spacer(Modifier.height(6.dp))
                Text(
                    (if (it >= 0) "Profit " else "Loss ") + money(it), style = MaterialTheme.typography.titleSmall,
                    color = if (it >= 0) StatusSuccessText else StatusDangerText
                )
            }
            AnimatedVisibility(open && !selecting) {
                Column {
                    Spacer(Modifier.height(4.dp))
                    bet.legs.forEachIndexed { idx, l ->
                        val c = state.marks[l.markId(bet.source)]?.correct
                        RowDivider()
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${l.homeDisplay} v ${l.awayDisplay}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(com.predictengines.app.data.LiteLabels.clean(l.label), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = BrandPrimaryText)
                                Text(l.leagueName + " · " + DateUtils.kickoffLabelWithYear(l.date, l.time), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            when {
                                c == true -> Text("✓", style = MaterialTheme.typography.titleLarge, color = StatusSuccessText)
                                c == false -> Text("✗", style = MaterialTheme.typography.titleLarge, color = StatusDangerText)
                                DateUtils.isPlayed(l.date, l.time) -> Text("awaiting", style = MaterialTheme.typography.labelSmall, color = StatusWarningText)
                                else -> Text("to play", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                            androidx.compose.material3.IconButton(onClick = { onRemoveLeg(bet.id, idx) }) {
                                androidx.compose.material3.Icon(Icons.Filled.Close, contentDescription = "Remove this game", tint = TextSecondary)
                            }
                        }
                    }
                    RowDivider()
                    Spacer(Modifier.height(8.dp))
                    MoneyFields(bet, onMoney)
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { com.predictengines.app.ui.screens.shareBet(ctx, bet, state.marks) }) { Text("Bookmark slip", color = BrandPrimaryText) }
                        Spacer(Modifier.weight(1f))
                        var confirmRemove by remember { mutableStateOf(false) }
                        androidx.compose.material3.IconButton(onClick = { confirmRemove = true }) {
                            androidx.compose.material3.Icon(Icons.Filled.Delete, contentDescription = "Remove bet", tint = StatusDangerText)
                        }
                        if (confirmRemove) androidx.compose.material3.AlertDialog(
                            onDismissRequest = { confirmRemove = false },
                            title = { Text("Remove this bet?") },
                            text = { Text("The bet and its stake will be deleted. You can undo it right after.") },
                            confirmButton = { TextButton(onClick = { confirmRemove = false; onRemove(bet.id) }) { Text("Remove", color = StatusDangerText) } },
                            dismissButton = { TextButton(onClick = { confirmRemove = false }) { Text("Keep it") } }
                        )
                    }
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
    val stakeField: @Composable (Modifier) -> Unit = { m ->
        OutlinedTextField(
            value = stake, onValueChange = { stake = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10); save(stake, odds) },
            label = { Text("Stake (optional)") }, singleLine = true, modifier = m,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }
    val oddsField: @Composable (Modifier) -> Unit = { m ->
        OutlinedTextField(
            value = odds, onValueChange = { odds = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(8); save(stake, odds) },
            label = { Text("Odds (optional)") }, singleLine = true, modifier = m,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }
    if (tightLayout()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        stakeField(Modifier.fillMaxWidth())
        oddsField(Modifier.fillMaxWidth())
    } else Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        stakeField(Modifier.weight(1f))
        oddsField(Modifier.weight(1f))
    }
    val s = stake.replace(',', '.').toDoubleOrNull(); val o = odds.replace(',', '.').toDoubleOrNull()
    if (s != null && o != null && o > 1.0) {
        Column(Modifier.padding(top = 10.dp)) {
            Text("If every pick lands", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Row(Modifier.fillMaxWidth()) {
                Stat("Returns", money(s * o).trimStart('+'), TextPrimary, Modifier.weight(1f))
                Stat("Profit", money(s * o - s), signColor(s * o - s), Modifier.weight(1f))
            }
        }
    }
}

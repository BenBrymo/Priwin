package com.predictengines.app.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.Bet
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** A simple staking plan: the same small stake on every slip, a weekly budget, no chasing losses. It only warns, never blocks. */
@Composable
fun StakePlanCard(state: AppUiState, startEditing: Boolean = false) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.applicationContext.getSharedPreferences("stake_plan", Context.MODE_PRIVATE) }
    var perWeek by remember { mutableStateOf(prefs.getInt("per_week", 0)) }
    var usual by remember { mutableStateOf(prefs.getString("usual", "") ?: "") }
    var highest by remember { mutableStateOf(prefs.getString("highest", "") ?: "") }
    var weeks by remember { mutableStateOf(prefs.getInt("weeks", 4)) }
    var start by remember { mutableStateOf(prefs.getString("start", null)) }
    var editing by remember { mutableStateOf(startEditing || perWeek == 0 || usual.isBlank()) }

    fun fmt(v: Double) = String.format(Locale.US, "%,.2f", v)
    fun save() {
        prefs.edit().putInt("per_week", perWeek).putString("usual", usual).putString("highest", highest).putInt("weeks", weeks)
            .putString("start", start ?: LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()).apply()
        if (start == null) start = prefs.getString("start", null)
    }

    val usualV = usual.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
    val highV = highest.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

    AppCard(title = "Stake plan", subtitle = "Bet small, the same amount every slip, and never chase a loss.", accentColor = WinGreen) {
        if (editing || usualV == null || perWeek == 0) {
            Text("How many slips do you bet in a week?", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                PillChip("Once", perWeek == 1, { perWeek = 1 })
                PillChip("Twice", perWeek == 2, { perWeek = 2 })
                PillChip("3 or more", perWeek == 3, { perWeek = 3 })
            }
            OutlinedTextField(usual, { usual = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(9) }, label = { Text("Your usual stake") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            OutlinedTextField(highest, { highest = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(9) }, label = { Text("Most you would ever stake (optional)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
            Text("Plan for how long?", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.padding(top = 8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                listOf(2, 4, 8).forEach { w -> PillChip("$w weeks", weeks == w, { weeks = w }) }
            }
            TextButton(onClick = { if (perWeek > 0 && usualV != null) { save(); editing = false } }) { Text("Save plan", color = WinGreen) }
            return@AppCard
        }
        val weekly = perWeek * usualV
        val period = weekly * weeks
        val monday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val periodStart = runCatching { LocalDate.parse(start) }.getOrDefault(monday)
        fun dayOf(b: Bet) = Instant.ofEpochMilli(b.addedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        val thisWeek = state.bets.filter { !dayOf(it).isBefore(monday) }
        val inPeriod = state.bets.filter { !dayOf(it).isBefore(periodStart) }
        val spentWeek = thisWeek.sumOf { it.stake ?: 0.0 }
        val spentPeriod = inPeriod.sumOf { it.stake ?: 0.0 }
        val plWeek = thisWeek.mapNotNull { it.profit(state.marks) }.sum()
        val plPeriod = inPeriod.mapNotNull { it.profit(state.marks) }.sum()
        val over = state.bets.count { (it.stake ?: 0.0) > usualV * 1.0001 }

        Text("Stake per slip: ${fmt(usualV)}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text("Weekly budget ${fmt(weekly)} · $weeks-week budget ${fmt(period)}", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        if (highV != null && highV > usualV * 2) Text("Your highest stake is much bigger than your usual one. The plan uses your usual stake.", style = MaterialTheme.typography.bodySmall, color = DrawAmber, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        Text("This week: used ${fmt(spentWeek)} · left ${fmt(maxOf(0.0, weekly - spentWeek))}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Text("This period: used ${fmt(spentPeriod)} · left ${fmt(maxOf(0.0, period - spentPeriod))}", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        Text("Profit/loss: week ${signed(plWeek)} · period ${signed(plPeriod)}", style = MaterialTheme.typography.bodyMedium, color = if (plPeriod < 0) LossRed else WinGreen)
        if (spentWeek >= weekly) Text("Weekly budget used. Next slips start Monday.", style = MaterialTheme.typography.bodyMedium, color = DrawAmber, modifier = Modifier.padding(top = 6.dp))
        if (spentPeriod > period) Text("You are over the budget for this period.", style = MaterialTheme.typography.bodyMedium, color = LossRed, modifier = Modifier.padding(top = 4.dp))
        if (over > 0) Text("$over ${if (over == 1) "bet has" else "bets have"} a stake above your plan.", style = MaterialTheme.typography.bodyMedium, color = DrawAmber, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        Text("To break even: odds 1.5 must win 2 in 3 · odds 2.0 must win 1 in 2.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Text("Rule: same stake every slip. Never raise it to win back a loss.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
        Text("Only bet money you can afford to lose. Bet responsibly.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
        TextButton(onClick = { editing = true }) { Text("Change plan", color = IndigoPrimary) }
    }
}

private fun signed(v: Double) = (if (v > 0) "+" else if (v < 0) "-" else "") + String.format(Locale.US, "%,.2f", Math.abs(v))

/** Asks for the stake plan the first time the app opens, and again on the first open of every new month. */
@Composable
fun StakePlanPrompt(state: AppUiState) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.applicationContext.getSharedPreferences("stake_plan", Context.MODE_PRIVATE) }
    val month = remember { LocalDate.now().toString().take(7) }
    var show by remember {
        val last = prefs.getString("asked_month", null)
        val due = last != month
        // a new month starts a fresh budget period, so the old start date is dropped
        if (due && last != null) prefs.edit().remove("start").apply()
        mutableStateOf(due)
    }
    if (!show) return
    val again = remember { prefs.getInt("per_week", 0) > 0 }
    fun close() { prefs.edit().putString("asked_month", month).apply(); show = false }
    androidx.compose.ui.window.Dialog(onDismissRequest = { close() }) {
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
        ) {
            Text(
                if (again) "New month: set your stake plan again" else "Set your stake plan",
                style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.padding(bottom = 8.dp)
            )
            StakePlanCard(state, startEditing = true)
            TextButton(onClick = { close() }) { Text("Close", color = TextMuted) }
        }
    }
}

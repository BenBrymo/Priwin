@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.predictengines.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.predictengines.app.data.Bet
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val Night = Color(0xFF0B0F14)
private val Snow = Color.White
private val SnowDim = Color.White.copy(alpha = 0.72f)

private fun fmt(v: Double) = String.format(Locale.US, "%,.2f", v)
private fun signed(v: Double) = (if (v > 0) "+" else if (v < 0) "-" else "") + String.format(Locale.US, "%,.2f", Math.abs(v))

/** One full-screen colour page of the stake plan story. */
@Composable
private fun WrapPage(colors: List<Color>, content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colors))) {
        Column(Modifier.fillMaxSize().padding(horizontal = 28.dp, vertical = 72.dp), verticalArrangement = Arrangement.Center, content = content)
    }
}

@Composable
private fun Big(text: String, color: Color = Snow) =
    Text(text, style = MaterialTheme.typography.displayLarge, fontWeight = FontWeight.Black, color = color)

@Composable
private fun Kicker(text: String) =
    Text(text.uppercase(Locale.US), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = SnowDim, modifier = Modifier.padding(bottom = 8.dp))

@Composable
private fun Line(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = SnowDim, modifier = Modifier.padding(top = 10.dp))

/** The full-screen stake plan: asks the questions one at a time, then shows the plan as swipeable cards. */
@Composable
fun StakeWrappedDialog(state: AppUiState, startSetup: Boolean, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.applicationContext.getSharedPreferences("stake_plan", Context.MODE_PRIVATE) }
    var perWeek by remember { mutableStateOf(prefs.getInt("per_week", 0)) }
    var usual by remember { mutableStateOf(prefs.getString("usual", "") ?: "") }
    var highest by remember { mutableStateOf(prefs.getString("highest", "") ?: "") }
    var weeks by remember { mutableStateOf(prefs.getInt("weeks", 4)) }
    var start by remember { mutableStateOf(prefs.getString("start", null)) }
    val usualV = usual.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
    var setup by remember { mutableStateOf(startSetup || perWeek == 0 || usualV == null) }
    var step by remember { mutableStateOf(0) }

    fun save() {
        val s = start ?: LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
        prefs.edit().putInt("per_week", perWeek).putString("usual", usual).putString("highest", highest).putInt("weeks", weeks).putString("start", s).apply()
        start = s
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Night) {
            Box(Modifier.fillMaxSize()) {
                if (setup) SetupSteps(
                    step, { step = it }, perWeek, { perWeek = it }, usual, { usual = it }, highest, { highest = it }, weeks, { weeks = it },
                    onDone = { save(); setup = false; step = 0 }
                ) else if (usualV != null && perWeek > 0) Summary(state, perWeek, usualV, highest, weeks, start, onChange = { setup = true; step = 0 }, onClose = onClose)
                TextButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(top = 28.dp, end = 8.dp)) { Text("Close", color = SnowDim) }
            }
        }
    }
}

@Composable
private fun Dots(total: Int, at: Int, modifier: Modifier = Modifier) {
    Row(modifier.padding(top = 36.dp, start = 28.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(total) { i -> Box(Modifier.size(width = if (i == at) 26.dp else 10.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == at) Snow else Snow.copy(alpha = 0.3f))) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.SetupSteps(
    step: Int, setStep: (Int) -> Unit,
    perWeek: Int, setPerWeek: (Int) -> Unit, usual: String, setUsual: (String) -> Unit,
    highest: String, setHighest: (String) -> Unit, weeks: Int, setWeeks: (Int) -> Unit, onDone: () -> Unit
) {
    val usualOk = usual.replace(',', '.').toDoubleOrNull()?.let { it > 0 } == true
    val colors = when (step) {
        0 -> listOf(IndigoPrimary, Night)
        1 -> listOf(WinGreen, Night)
        2 -> listOf(DrawAmber, Night)
        else -> listOf(IndigoPrimary, WinGreen)
    }
    WrapPage(colors) {
        when (step) {
            0 -> {
                Kicker("Let's set your stake plan")
                Text("How many slips do you bet in a week?", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Snow)
                Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillChip("Once", perWeek == 1, { setPerWeek(1) })
                    PillChip("Twice", perWeek == 2, { setPerWeek(2) })
                    PillChip("3 or more", perWeek == 3, { setPerWeek(3) })
                }
            }
            1 -> {
                Kicker("Your usual stake")
                Text("How much do you put on one slip?", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Snow)
                OutlinedTextField(usual, { setUsual(it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(9)) }, label = { Text("Stake per slip") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().padding(top = 20.dp))
            }
            2 -> {
                Kicker("Your limit")
                Text("What is the most you would ever stake?", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Snow)
                OutlinedTextField(highest, { setHighest(it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(9)) }, label = { Text("Highest stake (optional)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth().padding(top = 20.dp))
            }
            else -> {
                Kicker("Last one")
                Text("Plan for how long?", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Snow)
                Row(Modifier.padding(top = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 4, 8).forEach { w -> PillChip("$w weeks", weeks == w, { setWeeks(w) }) }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        val canNext = when (step) { 0 -> perWeek > 0; 1 -> usualOk; else -> true }
        PrimaryButton(text = if (step == 3) "Show my plan" else "Next", onClick = { if (step == 3) onDone() else setStep(step + 1) }, enabled = canNext, modifier = Modifier.fillMaxWidth())
        if (step > 0) TextButton(onClick = { setStep(step - 1) }, modifier = Modifier.fillMaxWidth()) { Text("Back", color = SnowDim) }
    }
    Dots(4, step, Modifier.align(Alignment.TopStart))
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.Summary(
    state: AppUiState, perWeek: Int, usual: Double, highest: String, weeks: Int, start: String?, onChange: () -> Unit, onClose: () -> Unit
) {
    val weekly = perWeek * usual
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
    val over = state.bets.count { (it.stake ?: 0.0) > usual * 1.0001 }
    val highV = highest.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
    val pager = rememberPagerState(pageCount = { 5 })

    HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
        when (page) {
            0 -> WrapPage(listOf(IndigoPrimary, Night)) {
                Kicker("Your stake plan")
                Text("One slip =", style = MaterialTheme.typography.headlineMedium, color = SnowDim)
                Big(fmt(usual))
                Line("The same stake on every slip, $perWeek ${if (perWeek == 1) "slip" else "slips"} a week.")
                if (highV != null && highV > usual * 2) Text("Your highest stake is much bigger than your usual one. The plan uses your usual stake.", style = MaterialTheme.typography.bodyMedium, color = DrawAmber, modifier = Modifier.padding(top = 12.dp))
                Line("Swipe →")
            }
            1 -> WrapPage(listOf(WinGreen, Night)) {
                Kicker("Your budget")
                Text("Every week", style = MaterialTheme.typography.headlineMedium, color = SnowDim)
                Big(fmt(weekly))
                Spacer(Modifier.height(18.dp))
                Text("$weeks weeks", style = MaterialTheme.typography.headlineMedium, color = SnowDim)
                Big(fmt(period))
            }
            2 -> WrapPage(listOf(DrawAmber, Night)) {
                Kicker("This week")
                Text("You have used", style = MaterialTheme.typography.headlineMedium, color = SnowDim)
                Big(fmt(spentWeek))
                val frac = if (weekly > 0) (spentWeek / weekly).coerceIn(0.0, 1.0).toFloat() else 0f
                Box(Modifier.padding(top = 18.dp).fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)).background(Snow.copy(alpha = 0.2f))) {
                    Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(Snow))
                }
                Line("Left this week: ${fmt(maxOf(0.0, weekly - spentWeek))}")
                Line("Left in the $weeks-week plan: ${fmt(maxOf(0.0, period - spentPeriod))}")
                if (spentWeek >= weekly) Text("Weekly budget used. Next slips start Monday.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Snow, modifier = Modifier.padding(top = 14.dp))
                if (spentPeriod > period) Text("You are over the budget for this plan.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = LossRed, modifier = Modifier.padding(top = 8.dp))
                if (over > 0) Text("$over ${if (over == 1) "bet has" else "bets have"} a stake above your plan.", style = MaterialTheme.typography.titleMedium, color = Snow, modifier = Modifier.padding(top = 8.dp))
            }
            3 -> WrapPage(listOf(if (plPeriod < 0) LossRed else WinGreen, Night)) {
                Kicker("Profit and loss")
                Text("This plan so far", style = MaterialTheme.typography.headlineMedium, color = SnowDim)
                Big(signed(plPeriod))
                Line("This week: ${signed(plWeek)}")
            }
            else -> WrapPage(listOf(IndigoPrimary, WinGreen)) {
                Kicker("Your rule")
                Text("Same stake every slip. Never raise it to win back a loss.", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Snow)
                Line("To break even: odds 1.5 must win 2 in 3 · odds 2.0 must win 1 in 2.")
                Line("Only bet money you can afford to lose. Bet responsibly.")
                Spacer(Modifier.height(24.dp))
                PrimaryButton(text = "Change my plan", onClick = onChange, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done", color = Snow) }
            }
        }
    }
    Dots(5, pager.currentPage, Modifier.align(Alignment.TopStart))
}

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
    StakeWrappedDialog(state, startSetup = true, onClose = { prefs.edit().putString("asked_month", month).apply(); show = false })
}

/** A small card on the Bets screen that opens the stake plan again. */
@Composable
fun StakePlanButton(state: AppUiState) {
    var open by remember { mutableStateOf(false) }
    AppCard(title = "Stake plan", subtitle = "Bet small, the same amount every slip, and never chase a loss.", accentColor = WinGreen) {
        PrimaryButton(text = "Open my stake plan", onClick = { open = true }, modifier = Modifier.fillMaxWidth())
    }
    if (open) StakeWrappedDialog(state, startSetup = false, onClose = { open = false })
}

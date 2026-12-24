@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.predictengines.app.ui.screens

import com.predictengines.app.ui.theme.SurfaceSecondary
import androidx.compose.ui.semantics.semantics
import androidx.compose.material3.HorizontalDivider
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import com.predictengines.app.data.Bet
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.theme.BrandGradient
import com.predictengines.app.ui.theme.BrandPrimary
import com.predictengines.app.ui.theme.BrandPrimaryText
import com.predictengines.app.ui.theme.DeepSpace
import com.predictengines.app.ui.theme.OutlineStrong
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.StatusDangerText
import com.predictengines.app.ui.theme.StatusSuccessText
import com.predictengines.app.ui.theme.StatusWarningText
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.ThemeMode
import com.predictengines.app.viewmodel.AppUiState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private fun fmt(v: Double) = String.format(Locale.US, "%,.2f", v)
private fun signed(v: Double) = (if (v > 0) "+" else if (v < 0) "-" else "") + String.format(Locale.US, "%,.2f", Math.abs(v))

private val White = Color.White
private val WhiteDim = Color.White.copy(alpha = 0.85f)

/** One scrolling page. Short content is centred; with the keyboard open it starts at the top. */
@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    val typing = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = Spacing.lg),
        verticalArrangement = Arrangement.spacedBy(Spacing.md, if (typing) Alignment.Top else Alignment.CenterVertically),
        content = content
    )
}

/** The page's one gradient panel, with white content. */
@Composable
private fun Hero(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Brush.horizontalGradient(BrandGradient))
            .padding(horizontal = Spacing.xl, vertical = Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        content = content
    )
}

@Composable
private fun HeroLabel(text: String) =
    Text(text, style = MaterialTheme.typography.titleMedium, color = WhiteDim)

/** A large figure. Long amounts step down in size and wrap, so no digit is ever cut off. */
@Composable
private fun Big(text: String, color: Color) = Text(
    text,
    style = when {
        text.length <= 8 -> MaterialTheme.typography.displayMedium
        text.length <= 12 -> MaterialTheme.typography.headlineLarge
        else -> MaterialTheme.typography.headlineMedium
    },
    fontWeight = FontWeight.Black, color = color
)

/** A warning sits straight on the page: the icon and the colour are enough, no box. */
@Composable
private fun Note(text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = color)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = color, modifier = Modifier.weight(1f))
    }
}

/** A supporting figure on the page itself: lighter than the hero, with no card or outline. */
@Composable
private fun Figure(label: String, value: String, modifier: Modifier = Modifier, supporting: String? = null, valueColor: Color = TextPrimary) {
    Column(modifier.semantics(mergeDescendants = true) { }) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Text(value, style = MaterialTheme.typography.headlineMedium, color = valueColor)
        if (supporting != null) Text(supporting, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
}

@Composable
private fun Separator() = HorizontalDivider(color = OutlineSubtle)

/** Two figures side by side, stacked when the text is large or an amount is long. */
@Composable
private fun TilePair(longest: Int, first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    if (LocalDensity.current.fontScale > 1.3f || longest > 9) {
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            first(Modifier.weight(1f))
            second(Modifier.weight(1f))
        }
    }
}

private fun amountColor(v: Double, neutral: Color, good: Color, bad: Color): Color = if (v > 0) good else if (v < 0) bad else neutral

/** Page dots on the left, Close on the right, in theme colours so both read in light and dark. */
@Composable
private fun TopBar(total: Int, at: Int, onClose: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = Spacing.sm, top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { if (total > 0) Dots(total, at) }
        TextButton(onClick = onClose) { Text("Close", color = TextPrimary) }
    }
}

/** The dialog draws edge to edge, so it follows the keyboard; its system bar icons must match the theme. */
@Composable
private fun DialogWindow() {
    val view = LocalView.current
    val light = ThemeMode.isLight
    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window ?: return@SideEffect
        @Suppress("DEPRECATION")
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val bars = WindowCompat.getInsetsController(window, view)
        bars.isAppearanceLightStatusBars = light
        bars.isAppearanceLightNavigationBars = light
    }
}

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
        com.predictengines.app.data.StakePlanStore.changed()
        start = s
    }

    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        DialogWindow()
        Surface(Modifier.fillMaxSize(), color = DeepSpace) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                if (setup) SetupSteps(
                    step, { step = it }, perWeek, { perWeek = it }, usual, { usual = it }, highest, { highest = it }, weeks, { weeks = it },
                    onDone = { save(); setup = false; step = 0 }, onClose = onClose
                ) else if (usualV != null && perWeek > 0) Summary(state, perWeek, usualV, highest, weeks, start, onChange = { setup = true; step = 0 }, onClose = onClose)
                else TopBar(0, 0, onClose)
            }
        }
    }
}

@Composable
private fun Dots(total: Int, at: Int) {
    Row(
        Modifier.clearAndSetSemantics { contentDescription = "Page ${at + 1} of $total" },
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(total) { i -> Box(Modifier.size(width = if (i == at) 26.dp else 10.dp, height = 6.dp).clip(RoundedCornerShape(3.dp)).background(if (i == at) BrandPrimary else OutlineStrong)) }
    }
}

@Composable
private fun ColumnScope.SetupSteps(
    step: Int, setStep: (Int) -> Unit,
    perWeek: Int, setPerWeek: (Int) -> Unit, usual: String, setUsual: (String) -> Unit,
    highest: String, setHighest: (String) -> Unit, weeks: Int, setWeeks: (Int) -> Unit, onDone: () -> Unit, onClose: () -> Unit
) {
    val usualOk = usual.replace(',', '.').toDoubleOrNull()?.let { it > 0 } == true
    val focus = LocalFocusManager.current
    TopBar(4, step, onClose)
    Box(Modifier.weight(1f)) {
        key(step) {
            Page {
                val question = when (step) {
                    0 -> "How many slips do you bet in a week?"
                    1 -> "How much do you put on one slip?"
                    2 -> "What is the most you would ever stake?"
                    else -> "Plan for how long?"
                }
                Text(question, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                when (step) {
                    0 -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillChip("Once", perWeek == 1, { setPerWeek(1) })
                        PillChip("Twice", perWeek == 2, { setPerWeek(2) })
                        PillChip("3 or more", perWeek == 3, { setPerWeek(3) })
                    }
                    1 -> OutlinedTextField(usual, { setUsual(it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(9)) }, label = { Text("Stake per slip") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    2 -> OutlinedTextField(highest, { setHighest(it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(9)) }, label = { Text("Highest stake (optional)") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
                    else -> FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(2, 4, 8).forEach { w -> PillChip("$w weeks", weeks == w, { setWeeks(w) }) }
                    }
                }
                Spacer(Modifier.height(Spacing.md))
                val canNext = when (step) { 0 -> perWeek > 0; 1 -> usualOk; else -> true }
                PrimaryButton(
                    text = if (step == 3) "Show Plan" else "Next",
                    onClick = { focus.clearFocus(); if (step == 3) onDone() else setStep(step + 1) },
                    enabled = canNext, modifier = Modifier.fillMaxWidth()
                )
                if (step > 0) TextButton(onClick = { focus.clearFocus(); setStep(step - 1) }, modifier = Modifier.fillMaxWidth()) { Text("Back", color = TextSecondary) }
            }
        }
    }
}

@Composable
private fun ColumnScope.Summary(
    state: AppUiState, perWeek: Int, usual: Double, highest: String, weeks: Int, start: String?, onChange: () -> Unit, onClose: () -> Unit
) {
    val weekly = perWeek * usual
    val period = weekly * weeks
    // the sums come from one shared helper, so this screen and the Home budget card cannot disagree
    val r = com.predictengines.app.data.StakeBudget.compute(state.bets, state.marks, com.predictengines.app.data.StakeBudget.Plan(perWeek, usual, weeks, start))
    val spentWeek = r.spentWeek
    val spentPeriod = r.spentPeriod
    val plWeek = r.plWeek
    val plPeriod = r.plPeriod
    val over = r.overStake
    val highV = highest.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
    val pager = rememberPagerState(pageCount = { 5 })

    TopBar(5, pager.currentPage, onClose)
    HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
        when (page) {
            0 -> Page {
                Hero {
                    HeroLabel("One slip")
                    Big(fmt(usual), White)
                    HeroLabel("$perWeek ${if (perWeek == 1) "slip" else "slips"} a week")
                }
                if (highV != null && highV > usual * 2) Note("Highest stake is far above usual. Plan uses usual.", StatusWarningText)
                Text("Swipe →", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            }
            1 -> Page {
                Hero {
                    HeroLabel("Every week")
                    Big(fmt(weekly), White)
                }
                TilePair(
                    fmt(period).length,
                    { m -> Figure("1 week", fmt(weekly), m, supporting = "$perWeek × ${fmt(usual)}") },
                    { m -> Figure("$weeks weeks", fmt(period), m, supporting = "${fmt(weekly)} × $weeks") }
                )
            }
            2 -> Page {
                Hero {
                    HeroLabel("Used this week")
                    Big(fmt(spentWeek), White)
                }
                val frac = if (weekly > 0) (spentWeek / weekly).coerceIn(0.0, 1.0).toFloat() else 0f
                Column {
                    Box(
                        Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp))
                            .background(if (ThemeMode.isLight) OutlineSubtle else SurfaceSecondary)
                            .clearAndSetSemantics { contentDescription = "Used ${fmt(spentWeek)} of ${fmt(weekly)}" }
                    ) {
                        Box(Modifier.fillMaxWidth(frac).fillMaxHeight().clip(RoundedCornerShape(7.dp)).background(BrandPrimary))
                    }
                    Text("of ${fmt(weekly)}", style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.padding(top = Spacing.sm))
                }
                Separator()
                TilePair(
                    maxOf(fmt(r.leftWeek).length, fmt(r.leftPeriod).length),
                    { m -> Figure("Left this week", fmt(r.leftWeek), m) },
                    { m -> Figure("Left in plan", fmt(r.leftPeriod), m) }
                )
                if (spentWeek >= weekly) Note("Weekly budget used. Next slips start Monday.", StatusWarningText)
                if (spentPeriod > period) Note("Over plan budget", StatusDangerText)
                if (over > 0) Note("$over ${if (over == 1) "bet" else "bets"} above your stake", StatusWarningText)
            }
            3 -> Page {
                // neutral and borderless, so the green or red figure reads clearly
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceSecondary)
                        .padding(horizontal = Spacing.xl, vertical = Spacing.xxl)
                ) {
                    Text("Profit / loss · this plan", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
                    Big(signed(plPeriod), amountColor(plPeriod, TextPrimary, StatusSuccessText, StatusDangerText))
                }
                Separator()
                Figure("This week", signed(plWeek), valueColor = amountColor(plWeek, TextPrimary, StatusSuccessText, StatusDangerText))
            }
            else -> Page {
                Hero {
                    HeroLabel("Your rule")
                    Text("Same stake every slip. Never raise it to win back a loss.", style = MaterialTheme.typography.headlineMedium, color = White)
                }
                Column {
                    Text("Break even: odds 1.5 must win 2 in 3 · odds 2.0 must win 1 in 2.", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("Only bet money you can afford to lose. Bet responsibly.", style = MaterialTheme.typography.bodyMedium, color = BrandPrimaryText, modifier = Modifier.padding(top = Spacing.sm))
                }
                Separator()
                PrimaryButton(text = "Change Plan", onClick = onChange, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("Done", color = TextSecondary) }
            }
        }
    }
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
    PrimaryButton(text = "Stake Plan", onClick = { open = true }, modifier = Modifier.fillMaxWidth())
    if (open) StakeWrappedDialog(state, startSetup = false, onClose = { open = false })
}

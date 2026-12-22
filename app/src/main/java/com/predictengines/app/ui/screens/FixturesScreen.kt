package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.predictengines.app.ui.components.inputColors
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.components.KryptoBadges
import com.predictengines.app.data.Kryptonites
import com.predictengines.app.data.KryptoMode
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.components.urgencyColor
import com.predictengines.app.ui.components.rememberNow
import com.predictengines.app.ui.components.TodayDot
import com.predictengines.app.ui.components.CountdownChip
import com.predictengines.app.data.Countdown
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.getValue
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.ListPicksStore
import com.predictengines.app.data.FixtureItem
import com.predictengines.app.data.MatchExtras
import com.predictengines.app.data.ScoreCell
import com.predictengines.app.data.PerformanceReport
import com.predictengines.app.data.fixtureKey
import com.predictengines.app.data.isPostponed
import com.predictengines.app.viewmodel.AppViewModel
import com.predictengines.app.data.Match
import com.predictengines.app.data.scoreKey
import com.predictengines.app.ui.components.ScoreDialog
import com.predictengines.app.ui.components.suggestedScores
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.data.ReportBuilder
import com.predictengines.app.data.TopPick
import com.predictengines.app.data.TrackablePick
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.BestPickChip
import com.predictengines.app.ui.components.EmptyState
import com.predictengines.app.ui.components.MarkButtons
import com.predictengines.app.ui.components.NamePickerDialog
import com.predictengines.app.ui.components.TagChip
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.time.LocalDateTime
import kotlin.math.roundToInt

@Composable
fun FixturesScreen(
    state: AppUiState,
    onOpen: (Int) -> Unit,
    onClose: () -> Unit,
    onGoToData: () -> Unit,
    onMark: (date: String, home: String, away: String, pick: TrackablePick, correct: Boolean?) -> Unit,
    onLink: (name: String, target: String) -> Unit,
    onOpenTopPick: (TopPick) -> Unit,
    onSaveScore: (fixtureId: Int, home: Int, away: Int, extras: MatchExtras?) -> Unit,
    onRemoveScore: (fixtureId: Int) -> Unit,
    onSaveScores: (List<AppViewModel.ScoreEntry>) -> Unit,
    scoreHints: (home: String, away: String) -> List<ScoreCell> = { _, _ -> emptyList() },
    jumpToResults: Int = 0,
    onPostpone: (fixtureId: Int, on: Boolean) -> Unit = { _, _ -> },
    onDecide: (com.predictengines.app.data.CaptainPlanet.Proposal, Boolean) -> Unit = { _, _ -> },
    onBestOnly: (String, Boolean) -> Unit = { _, _ -> },
    onHideList: (String, Boolean) -> Unit = { _, _ -> }
) {
    var section by rememberSaveable { mutableIntStateOf(0) }
    // leaving the screen while option edits are waiting: the lists are ranked again
    androidx.compose.runtime.DisposableEffect(Unit) { onDispose { com.predictengines.app.data.ListChoices.onFinish?.invoke() } }
    // Worked out here (not inside each sub-tab) and only when their inputs change, so opening a sub-tab is cheap.
    val now = rememberNow()
    val parts = rememberLeagueParts(state, now)
    val leagueListState = androidx.compose.runtime.saveable.rememberSaveable(state.selected?.id, saver = androidx.compose.foundation.lazy.LazyListState.Saver) {
        androidx.compose.foundation.lazy.LazyListState()
    }
    val tabTodayR = com.predictengines.app.ui.components.rememberAsync(state.fixtures, state.topPicks, state.handicapPicks, state.over15Picks, state.lokiPicks, state.cornerPicks, state.h1u15Picks, state.h1u25Picks, state.h1o05Picks, state.h2o05Picks, state.teamGoalPicks, state.teamCornerPicks, state.totalCornerPicks, state.kornerPicks, state.trendPicks, state.cardPicks, state.bookingPicks, state.over25Picks, state.under25Picks, state.ggPicks, state.winDrawPicks, now) {
        listOf(
            Countdown.anyToday(state.fixtures.map { it.fixture.date to it.fixture.time }, now),
            Countdown.anyToday(state.topPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.handicapPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.over15Picks.map { it.date to it.time }, now),
            Countdown.anyToday(state.lokiPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.cornerPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.h1u15Picks.map { it.date to it.time }, now),
            Countdown.anyToday(state.h1u25Picks.map { it.date to it.time }, now),
            Countdown.anyToday(state.h1o05Picks.map { it.date to it.time }, now),
            Countdown.anyToday(state.h2o05Picks.map { it.date to it.time }, now),
            Countdown.anyToday(state.teamGoalPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.teamCornerPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.totalCornerPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.kornerPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.trendPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.cardPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.bookingPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.over25Picks.map { it.date to it.time }, now),
            Countdown.anyToday(state.under25Picks.map { it.date to it.time }, now),
            Countdown.anyToday(state.ggPicks.map { it.date to it.time }, now),
            Countdown.anyToday(state.winDrawPicks.map { it.date to it.time }, now)
        )
    }
    val tabToday = tabTodayR ?: List(21) { false }
    // lists Captain Planet hid (you approved) lose their tab; their picks are still tracked
    val cpHidden = remember(state.cpBans) { com.predictengines.app.data.CaptainPlanet.hiddenLists(state.cpBans) }
    // dropped lists: no tab and no new picks (their old record stays in the Report)
    // Priwin shows one "Goals mix" list instead of Over 1.5, Over 2.5 and Under 2.5; Priwin Picks has no Goals mix
    val hiddenLists = remember(cpHidden) { cpHidden + setOf("Corners", "1H Under 1.5", "1H Over 0.5", "2H Over 0.5", "Corners Over") + (if (com.predictengines.app.BuildConfig.LITE) setOf("Goals mix", "Win or Draw") else setOf("Over 1.5", "Over 2.5", "Under 2.5")) }
    val listOfSection = remember { mapOf(2 to "Top 20", 3 to "Handicap", 4 to "Over 1.5", 5 to "Loki", 6 to "Corners", 7 to "1H Under 1.5", 8 to "1H Under 2.5", 9 to "1H Over 0.5", 10 to "2H Over 0.5", 11 to "Team 1-3 goals", 12 to "Corners Over", 13 to "Under 3.5", 15 to "Korners", 16 to "Cards", 17 to "Booking points", 18 to "Over 2.5", 19 to "Under 2.5", 20 to "GG", 21 to "Goals mix", 22 to "Win or Draw") }
    val goalsMix = remember(state.over15Picks, state.over25Picks, state.under25Picks) { com.predictengines.app.data.GoalsMix.merge(state.over15Picks, state.over25Picks, state.under25Picks) }
    val shownSections = remember(hiddenLists) { (0..22).filter { listOfSection[it] !in hiddenLists } }
    val crumbCtx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(section) { com.predictengines.app.CrashLog.crumb(crumbCtx, "Fixtures list ${listOfSection[section] ?: if (section == 14) "Trends" else section.toString()}") }
    androidx.compose.runtime.LaunchedEffect(shownSections) { if (section !in shownSections) section = 0 }
    val waitingResults = remember(state.fixtures, state.scores, state.postponed, now) { missingResults(state).size }
    // The "games need results" prompt asks for the Results sub-tab.
    androidx.compose.runtime.LaunchedEffect(jumpToResults) { if (jumpToResults > 0) section = 1 }
    if (state.openFixtureId != null) {
        FixtureDetail(state, onClose, onMark, onLink)
        return
    }
    val lite = com.predictengines.app.BuildConfig.LITE
    Column(modifier = Modifier.fillMaxSize()) {
        if (!lite) FirstKickoffs(state)
        if (!lite) ScrollableTabRow(
            selectedTabIndex = shownSections.indexOf(section).coerceAtLeast(0), containerColor = Color.Transparent, contentColor = IndigoPrimary,
            edgePadding = 8.dp
        ) {
            Tab(selected = section == 0, onClick = { section = 0 }, text = {
                TabLabel("This league", tabToday[0])
            })
            Tab(selected = section == 1, onClick = { section = 1 }, text = {
                val waiting = waitingResults
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Results")
                    if (waiting > 0 || state.isLoading) {
                        Spacer(Modifier.width(6.dp))
                        com.predictengines.app.ui.components.ResultBadge(count = waiting, checking = state.isLoading)
                    }
                }
            })
            if ("Top 20" !in hiddenLists) Tab(selected = section == 2, onClick = { section = 2 }, text = {
                TabLabel("Top 20 picks", tabToday[1])
            })
            if ("Handicap" !in hiddenLists) Tab(selected = section == 3, onClick = { section = 3 }, text = {
                TabLabel("Handicap", tabToday[2])
            })
            if ("Over 1.5" !in hiddenLists) Tab(selected = section == 4, onClick = { section = 4 }, text = {
                TabLabel("Over 1.5", tabToday[3])
            })
            if ("Goals mix" !in hiddenLists) Tab(selected = section == 21, onClick = { section = 21 }, text = {
                TabLabel("Goals mix", Countdown.anyToday(goalsMix.map { it.date to it.time }, now))
            })
            if ("Loki" !in hiddenLists) Tab(selected = section == 5, onClick = { section = 5 }, text = {
                TabLabel("Loki", tabToday[4])
            })
            if ("Corners" !in hiddenLists) Tab(selected = section == 6, onClick = { section = 6 }, text = {
                TabLabel("Corners Under", tabToday[5])
            })
            if ("1H Under 1.5" !in hiddenLists) Tab(selected = section == 7, onClick = { section = 7 }, text = {
                TabLabel("1H Under 1.5", tabToday[6])
            })
            if ("1H Under 2.5" !in hiddenLists) Tab(selected = section == 8, onClick = { section = 8 }, text = {
                TabLabel("1H Under 2.5", tabToday[7])
            })
            if ("1H Over 0.5" !in hiddenLists) Tab(selected = section == 9, onClick = { section = 9 }, text = {
                TabLabel("1H Over 0.5", tabToday[8])
            })
            if ("2H Over 0.5" !in hiddenLists) Tab(selected = section == 10, onClick = { section = 10 }, text = {
                TabLabel("2H Over 0.5", tabToday[9])
            })
            if ("Team 1-3 goals" !in hiddenLists) Tab(selected = section == 11, onClick = { section = 11 }, text = {
                TabLabel("Team 1-3 goals", tabToday[10])
            })
            if ("Corners Over" !in hiddenLists) Tab(selected = section == 12, onClick = { section = 12 }, text = {
                TabLabel("Corners Over", tabToday[11])
            })
            if ("Under 3.5" !in hiddenLists) Tab(selected = section == 13, onClick = { section = 13 }, text = {
                TabLabel("Under 3.5", tabToday[12])
            })
            if ("Over 2.5" !in hiddenLists) Tab(selected = section == 18, onClick = { section = 18 }, text = {
                TabLabel("Over 2.5", tabToday[17])
            })
            if ("Under 2.5" !in hiddenLists) Tab(selected = section == 19, onClick = { section = 19 }, text = {
                TabLabel("Under 2.5", tabToday[18])
            })
            if ("GG" !in hiddenLists) Tab(selected = section == 20, onClick = { section = 20 }, text = {
                TabLabel("GG", tabToday[19])
            })
            if ("Win or Draw" !in hiddenLists) Tab(selected = section == 22, onClick = { section = 22 }, text = {
                TabLabel("Win or Draw", tabToday[20])
            })
            if ("Korners" !in hiddenLists) Tab(selected = section == 15, onClick = { section = 15 }, text = {
                TabLabel("Korners", tabToday[13])
            })
            if ("Cards" !in hiddenLists) Tab(selected = section == 16, onClick = { section = 16 }, text = {
                TabLabel("Cards", tabToday[15])
            })
            if ("Booking points" !in hiddenLists) Tab(selected = section == 17, onClick = { section = 17 }, text = {
                TabLabel("Booking points", tabToday[16])
            })
            Tab(selected = section == 14, onClick = { section = 14 }, text = {
                TabLabel("Trends", tabToday[14])
            })
        }
        if (!lite) {
            // hide the list you are on, or bring a hidden one back
            val current = listOfSection[section]
            if (current != null || cpHidden.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.foundation.lazy.LazyRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    cpHidden.toList().sorted().forEach { n ->
                        item(key = n) { com.predictengines.app.ui.components.PillChip(text = "${com.predictengines.app.data.ListPicksStore.label(n)} · Show", selected = false, onClick = { onHideList(n, false) }) }
                    }
                }
                if (current != null) androidx.compose.material3.TextButton(onClick = { onHideList(current, true) }) {
                    Text("Hide this list", color = TextSecondary)
                }
            }
        }
        Box(Modifier.weight(1f)) {
            if (section == 0) LeagueFixtures(state, parts, leagueListState, onOpen, onGoToData, onMark, onLink, onSaveScore, onRemoveScore, scoreHints, onPostpone)
            else if (section == 1) ResultsEntry(state, onSaveScore, scoreHints, onPostpone)
            else if (section == 2) TopPicksList(state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly)
            else if (section == 3) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.handicapPicks, prefix = "h", source = "Handicap", showBest = false,
                title = "Brymo handicap picks of each week",
                subtitle = "every pick per week across all leagues · Brymo's strongest +2 handicap pick per game · tap a card to open the analysis",
                emptyText = "No upcoming games have a Brymo handicap pick yet."
            )
            else if (section == 4) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.over15Picks, prefix = "o", source = "Over 1.5", showBest = false,
                title = "Over 1.5 goals of each week",
                subtitle = "Brymo's goals line: a mix of a High and a Low Scoring team (or any game that fits no other goals line) · the higher team's over-1.5 rate is the percentage · tap a card to open the analysis",
                emptyText = "No upcoming games have an Over 1.5 pick yet."
            )
            else if (section == 5) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.lokiPicks, prefix = "l", source = "Loki", showBest = false,
                title = "Loki picks of each week",
                subtitle = "picks made from Kryptonite flags, e.g. a team that just lost its winning streak: its opponent to win or draw · the Backed-by line names the Loki · tap a card to open the analysis",
                emptyText = "No upcoming games trigger a Loki yet. Lokis can be switched on and off on the Data tab."
            )
            else if (section == 6) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.cornerPicks, prefix = "c", source = "Corners", showBest = false,
                title = "Corners Under, each week",
                subtitle = "each game's best UNDER corner line (the game's total or one team's own, any line) where Poisson and/or Stats back it · both models backing it first, then the higher percentage · tap a card to open the analysis",
                emptyText = "No upcoming games have an under-corners pick yet (needs corner counts in the matches file)."
            )
            else if (section == 7) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.h1u15Picks, prefix = "u15", source = "1H Under 1.5", showBest = false,
                title = "1st half Under 1.5 goals of each week",
                subtitle = "every game at 72%+ chance of 0 or 1 goals before half-time, from each team's half-time scores (HTHG / HTAG) · strongest first · tap a card to open the analysis",
                emptyText = "No upcoming games qualify yet. This list needs half-time scores (HTHG / HTAG) for at least 5 games of each team."
            )
            else if (section == 8) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.h1u25Picks, prefix = "u25", source = "1H Under 2.5", showBest = false,
                title = "1st half Under 2.5 goals of each week",
                subtitle = "Brymo's way, on half-time scores (HTHG / HTAG): both teams Low Scoring in the first half (under 1.5 first-half goals a game, 5+ games each) · the higher team's share of games with 2 or fewer first-half goals is the percentage · tap a card to open the analysis",
                emptyText = "No upcoming games qualify yet. This list needs a league whose matches file has half-time scores (HTHG / HTAG) for 60+ games."
            )
            else if (section == 9) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.h1o05Picks, prefix = "o1", source = "1H Over 0.5", showBest = false,
                title = "1st half Over 0.5 goals of each week",
                subtitle = "every game at 85%+ chance of a goal before half-time, from each team's half-time scores (HTHG / HTAG) · strongest first · tap a card to open the analysis",
                emptyText = "No upcoming games qualify yet. This list needs a league whose matches file has half-time scores (HTHG / HTAG) for 60+ games."
            )
            else if (section == 10) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.h2o05Picks, prefix = "o2", source = "2H Over 0.5", showBest = false,
                title = "2nd half Over 0.5 goals of each week",
                subtitle = "every game at 95%+ chance of a goal after half-time (full time minus half time, from HTHG / HTAG) · strongest first · tap a card to open the analysis",
                emptyText = "No upcoming games qualify yet. This list needs a league whose matches file has half-time scores (HTHG / HTAG) for 60+ games."
            )
            else if (section == 11) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.teamGoalPicks, prefix = "tg", source = "Team 1-3 goals", showBest = false,
                title = "Team to score 1-3 goals, each week",
                subtitle = "every game where one side has a 70%+ chance of scoring 1, 2 or 3 goals (not none, not 4+), from Brymo: how often the side scored 1 to 3 goals in its own games at its venue (5+ games) · the likelier side per game · strongest first · tap a card to open the analysis",
                emptyText = "No upcoming games have a side at 70%+ yet (needs enough played matches in the league)."
            )
            else if (section == 12) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.teamCornerPicks, prefix = "cov", source = "Corners Over", showBest = false,
                title = "Corners Over, each week",
                subtitle = "each game's best OVER corner line (the game's total or one team's own, any line) where Poisson and/or Stats back it · both models backing it first, then the higher percentage · tap a card to open the analysis",
                emptyText = "No upcoming games have an over-corners pick yet (needs corner counts in the matches file)."
            )
            else if (section == 13) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.totalCornerPicks, prefix = "u35", source = "Under 3.5", showBest = false,
                title = "Under 3.5 goals, each week",
                subtitle = "Brymo's goals line: both teams Low Scoring (average under 3 goals a game) but not both mostly under 2.5 · the higher team's under-3.5 rate is the percentage · tap a card to open the analysis",
                emptyText = "No upcoming games have an Under 3.5 pick yet."
            )
            else if (section == 18) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.over25Picks, prefix = "o25", source = "Over 2.5", showBest = false,
                title = "Over 2.5 goals, each week",
                subtitle = "Brymo's goals line: both teams High Scoring (average 3 goals or more a game) · the higher team's over-2.5 rate is the percentage · tap a card to open the analysis",
                emptyText = "No upcoming games have an Over 2.5 pick yet."
            )
            else if (section == 21) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = goalsMix, prefix = "gmx", source = "Goals mix", showBest = false,
                title = "Goals mix, each week",
                subtitle = "Over 1.5, Over 2.5 and Under 2.5 in one list · one pick per game, the strongest of the three · tap a card to open the analysis",
                emptyText = "No upcoming games have a goals pick yet."
            )
            else if (section == 22) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.winDrawPicks, prefix = "wd", source = "Win or Draw", showBest = false,
                title = "Win or Draw, each week",
                subtitle = "Brymo's way: the side that did not lose in most of its recent games at its venue (5+ games, same bar as the other Brymo lists) · that share is the percentage · tap a card to open the analysis",
                emptyText = "No upcoming games have a Win or Draw pick yet."
            )
            else if (section == 20) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.ggPicks, prefix = "gg", source = "GG", showBest = false,
                title = "GG (both teams score), each week",
                subtitle = "Brymo's way: both teams GG-prone (both teams scored in more than half of their games, 5+ games each) · the higher team's GG rate is the percentage · tap a card to open the analysis",
                emptyText = "No upcoming games have a GG pick yet."
            )
            else if (section == 19) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.under25Picks, prefix = "u25", source = "Under 2.5", showBest = false,
                title = "Under 2.5 goals, each week",
                subtitle = "Brymo's goals line: both teams Low Scoring and both under 2.5 goals in most of their games · the higher team's under-2.5 rate is the percentage · tap a card to open the analysis",
                emptyText = "No upcoming games have an Under 2.5 pick yet."
            )
            else if (section == 15) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.kornerPicks, prefix = "kor", source = "Korners", showBest = false,
                title = "Korners, each week",
                subtitle = "corner trends by venue: a team's own and its opponents' corners at home or away, over all past games, kept when more than half of at least 5 games passed (like 7/10) · tap a card to open the analysis",
                emptyText = "No upcoming games have a Korners trend yet."
            )
            else if (section == 16) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.cardPicks, prefix = "cds", source = "Cards", showBest = false,
                title = "Cards, each week",
                subtitle = "card trends by venue: a team's own and its opponents' cards (yellow and red, each counting 1) at home or away, over all past games, kept when more than half of at least 5 games passed (like 7/10) · tap a card to open the analysis",
                emptyText = "No upcoming games have a Cards trend yet (needs card columns in the matches file)."
            )
            else if (section == 17) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.bookingPicks, prefix = "bkp", source = "Booking points", showBest = false,
                title = "Booking points, each week",
                subtitle = "booking-point trends by venue (a yellow card is 10 points, a red card 25) for a team, its opponents or the game's total, over all past games, kept when more than half of at least 5 games passed (like 7/10) · tap a card to open the analysis",
                emptyText = "No upcoming games have a Booking points trend yet (needs card columns in the matches file)."
            )
            else if (section == 14) TopPicksList(
                state, onOpenTopPick, onDecide = onDecide, onBestOnly = onBestOnly, allPicks = state.trendPicks, prefix = "tr", source = "Trends", showBest = false,
                title = "Trend picks of each week",
                subtitle = "each week split by list (Top 20, Handicap, Over 1.5, Loki, Corners, the corner-line, 1st/2nd-half goals lists): the models' own picks in the markets, confidence bands and leagues that list's Report calls Strong · every pick per list per week · tap a card to open the analysis",
                emptyText = "Nothing the models picked for upcoming games is in a Strong league or market yet. Strong needs 65%+ right over enough settled picks in the Report.",
                header = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { TrendSpots(state); SlipCard(state) } },
                allSections = state.trendByList,
                sectionNote = { name ->
                    val rows = state.trendStrong.filter { it.isGlobal && it.leagueName.substringBefore(',') == name }
                    val parts = rows.filter { it.scope == "band" }.map { "${it.name} confidence ${it.shortText}" } +
                        rows.filter { it.scope == "market" }.map { "${it.name} ${it.shortText}" } +
                        state.trendStrong.filter { it.isList && it.list == name }.map { "${it.leagueName} ${it.shortText}" }
                    if (parts.isEmpty()) null else "Strong on this list: " + parts.joinToString(" \u00b7 ")
                }
            )
        }
    }
}

@Composable
private fun TopPicksList(
    state: AppUiState,
    onOpenTopPick: (TopPick) -> Unit,
    allPicks: List<TopPick> = state.topPicks,
    prefix: String = "t",
    source: String = "Top 20",
    showBest: Boolean = true,
    title: String = "Top 20 picks of each week",
    subtitle: String? = null,
    emptyText: String = "No upcoming predictable fixtures in any league yet. Add fixtures files (built in or loaded on the Data tab) and the strongest picks will be ranked here.",
    header: (@Composable () -> Unit)? = null,
    /** When set, each week is split into one row per list (name to its picks) instead of one row. */
    allSections: Map<String, List<TopPick>>? = null,
    sectionNote: (String) -> String? = { null },
    onDecide: (com.predictengines.app.data.CaptainPlanet.Proposal, Boolean) -> Unit = { _, _ -> },
    onBestOnly: (String, Boolean) -> Unit = { _, _ -> }
) {
    // "Best picks only" keeps each week's 30 strongest (plus the ones already played); the Top 20 list is that already
    val canTrim = source != "Top 20"
    val bestOn = canTrim && source in state.bestOnly
    val picks = remember(allPicks, bestOn, state.strongLeagues) { if (bestOn) bestOfWeeks(allPicks) { tp -> tp.leagueId in state.strongLeagues[source].orEmpty() } else allPicks }
    val bySection = remember(allSections, bestOn, state.strongLeagues) {
        if (bestOn) allSections?.mapValues { (name, l) -> bestOfWeeks(l) { tp -> tp.leagueId in state.strongLeagues[name].orEmpty() } } else allSections
    }
    // every week card starts folded; the keys here are the ones the user has opened
    var unfolded by remember(prefix) { mutableStateOf(ListUiMemory.unfolded[prefix] ?: emptySet()) }
    androidx.compose.runtime.LaunchedEffect(unfolded) { ListUiMemory.unfolded[prefix] = unfolded }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState(
        ListUiMemory.scroll[prefix]?.first ?: 0, ListUiMemory.scroll[prefix]?.second ?: 0
    )
    androidx.compose.runtime.DisposableEffect(prefix) {
        onDispose { ListUiMemory.scroll[prefix] = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
    }
    // Cards on the other lists say when their league and market is a strong or cold spot in your data.
    val spotTags = remember(state.trendStrong, state.trendCold, source) {
        if (source == "Trends") emptyMap() else {
            val m = HashMap<String, Pair<String, Boolean>>()
            state.trendCold.forEach { m["${it.leagueId}|${it.key}"] = "Cold spot ${it.shortText}" to false }
            state.trendStrong.filter { !it.isList && !it.isGlobal }.forEach { m["${it.leagueId}|${it.key}"] = "Trend spot ${it.shortText}" to true }
            m
        }
    }
    if (state.topPicksLoading && picks.isEmpty()) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            com.predictengines.app.ui.components.ThinkingLoader(step = state.loadStep)
        }
        return
    }
    if (picks.isEmpty()) {
        if (header != null) {
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                header()
                Text(emptyText, style = MaterialTheme.typography.bodyMedium, color = TextMuted)
            }
        } else {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextMuted
                )
            }
        }
        return
    }
    val slipHistory = com.predictengines.app.ui.components.rememberAsync(state.listEntries, state.marks, source) { com.predictengines.app.data.Slips.history(state.listEntries, state.marks, source) }
    // each list's picks split by week once, not on every redraw
    val sectionWeeksR = com.predictengines.app.ui.components.rememberAsync(bySection, cache = "weeks_sec_$prefix") {
        bySection?.mapValues { (_, l) -> l.groupBy { ReportBuilder.weekStartOf(it.date) } }
    }
    val groupsR = com.predictengines.app.ui.components.rememberAsync(picks, cache = "weeks_$prefix") {
        picks.groupBy { ReportBuilder.weekStartOf(it.date) }
            .map { (week, picks) -> week to picks.mapIndexed { i, tp -> (i + 1) to tp } }
    }
    if (groupsR == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            com.predictengines.app.ui.components.ThinkingLoader(step = "")
        }
        return
    }
    val groups = groupsR
    val sectionWeeks = sectionWeeksR
    // Only the last 2 played weeks are listed with this week and the coming ones; older weeks wait behind a button.
    var showOlder by remember(prefix) { mutableStateOf(ListUiMemory.older[prefix] ?: false) }
    androidx.compose.runtime.LaunchedEffect(showOlder) { ListUiMemory.older[prefix] = showOlder }
    val thisWeekStart = remember { ReportBuilder.weekStartOf(LocalDate.now().toString()) }
    val olderWeeks = remember(groups, thisWeekStart) {
        val past = groups.mapNotNull { it.first }.filter { thisWeekStart != null && it < thisWeekStart }.sorted()
        past.dropLast(2).toSet()
    }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    androidx.compose.runtime.CompositionLocalProvider(LocalSlipList provides listState) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AppCard(
                title = title,
                subtitle = "${picks.size} picks · " + (subtitle ?: "best 20 per week across all leagues, ranked within the week · tap a card to open the analysis"),
                accentColor = WinGreen
            ) {
                val earlyLeagues = remember(state.leagues, state.isLoading, state.topPicksLoading, source) {
                    if (state.isLoading || state.topPicksLoading || source in setOf("Cards", "Booking points", "1H Under 2.5", "Loki")) emptyList()
                    else state.leagues.filter { com.predictengines.app.data.SecondaryCheck.enabled(it.id) }.map { it.name }
                }
                if (earlyLeagues.isNotEmpty()) Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.predictengines.app.ui.components.TagChip("Early update", WinGreen)
                    Text(earlyLeagues.joinToString(", "), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
                if (canTrim) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.predictengines.app.ui.components.PillChip("Every pick", selected = !bestOn, onClick = { onBestOnly(source, false) })
                    com.predictengines.app.ui.components.PillChip("Best 30 a week", selected = bestOn, onClick = { onBestOnly(source, true) })
                }
            }
        }
        // Captain Planet's proposal to hide this list, and how its slips have done (3+ legs lost is a slip you can't combine)
        state.cpProposals.firstOrNull { it.isList && !it.lift && it.listName == source }?.let { p ->
            item(key = "hide_$prefix") {
                AppCard(title = "Hide this list?", subtitle = p.text, accentColor = LossRed) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { onDecide(p, true) }) { Text("Hide the tab", color = IndigoPrimary) }
                        TextButton(onClick = { onDecide(p, false) }) { Text("Not now", color = TextMuted) }
                    }
                }
            }
        }
        if (slipHistory != null && slipHistory.slips > 0) item(key = "hist_$prefix") {
            AppCard(
                title = "Slip record",
                subtitle = "${slipHistory.bad} of ${slipHistory.slips} settled slips lost ${com.predictengines.app.data.Slips.BAD_LOSSES}+ legs (${Math.round(slipHistory.badRate)}%)" +
                    (if (slipHistory.badWeeks > 0) " · ${slipHistory.badWeeks} of ${slipHistory.weeks} weeks had two or more such slips" else " · no week had two such slips"),
                accentColor = if (slipHistory.badWeeks > 0) LossRed else WinGreen
            ) {}
        }
        if (source in com.predictengines.app.data.ListChoices.SOURCES) item(key = "choices_$prefix") {
            val rec = remember(state.listChoices, state.listEntries, state.marks, source) { com.predictengines.app.data.ListChoices.record(source, state.listChoices, state.listEntries, state.marks) }
            var showChoices by remember { androidx.compose.runtime.mutableStateOf(false) }
            if (showChoices) ChoicesDialog(state) { showChoices = false }
            if (state.listChoices.keys.any { it.startsWith("$source|") }) AppCard(
                title = "Your choices",
                subtitle = "games where you picked another line than the model's first pick · tap for the details",
                accentColor = IndigoPrimary,
                onClick = { showChoices = true }
            ) {
                Text("Your choices: ${rec.first.first} of ${rec.first.second} right · the model's first picks in those games: ${rec.second.first} of ${rec.second.second} right", style = MaterialTheme.typography.labelMedium, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = TextPrimary)
            }
        }
        item(key = "flexrec_$prefix") {
            // how a flex would have done in the past weeks (a week's games cut into slips of about 25 to 30)
            val fh = remember(state.listEntries, state.marks, state.leagues, source) { com.predictengines.app.data.FlexPlan.history(state, source) }
            if (fh.weekCount > 0) AppCard(
                title = "Flex check",
                subtitle = "A week of games cut into slips of about 25 to 30; a slip lands when no more than the flex of its games lose",
                accentColor = WinGreen
            ) {
                ((1..3).toList() + listOfNotNull(com.predictengines.app.data.FlexPlan.manual[source]).filter { it > 3 }).forEach { f ->
                    fh.lines(f).forEachIndexed { i, t ->
                        Text(
                            t, style = MaterialTheme.typography.labelMedium.let { if (i == 0) it else MaterialTheme.typography.labelSmall },
                            fontWeight = if (i == 0) androidx.compose.ui.text.font.FontWeight.Bold else androidx.compose.ui.text.font.FontWeight.Normal,
                            color = when {
                                i == 0 -> if (fh.weeksWon(f) == fh.weekCount) WinGreen else if (fh.weeksWon(f) == 0) LossRed else TextPrimary
                                t.startsWith("Lost") -> LossRed
                                else -> TextMuted
                            }
                        )
                    }
                }
            }
        }
        if (header != null) item { header() }
        // Same week groups as the league list: Monday-Sunday, foldable, games side by side.
        val thisWeek = ReportBuilder.weekStartOf(LocalDate.now().toString())
        // The list arrives week by week, strongest first inside each week: rank = position within the week.
        val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        if (olderWeeks.isNotEmpty()) item(key = "older_$prefix") {
            val n = groups.filter { it.first in olderWeeks }.sumOf { it.second.size }
            AppCard(onClick = { showOlder = !showOlder }) {
                Text(
                    if (showOlder) "Hide the ${olderWeeks.size} older weeks" else "Show ${olderWeeks.size} older ${if (olderWeeks.size == 1) "week" else "weeks"} ($n picks)",
                    style = MaterialTheme.typography.titleSmall, color = IndigoPrimary
                )
            }
        }
        val upcomingWeek = groups.filter { (_, l) -> l.any { !DateUtils.isPlayed(it.second.date, it.second.time) } }.mapNotNull { it.first }.minOrNull()
        for ((week, list) in groups) {
            if (week in olderWeeks && !showOlder) continue
            val key = "$prefix|${week ?: "none"}"
            val open = key in unfolded
            val title = when {
                week == null -> "Date TBC"
                week == thisWeek -> "This week"
                thisWeek != null && week == thisWeek.plusWeeks(1) -> "Next week"
                else -> "Week of ${week.format(fmt)}"
            }
            val range = if (week != null) "${week.format(fmt)} - ${week.plusDays(6).format(fmt)}" else ""
            item(key = "wk_$key") {
                AppCard(onClick = { unfolded = if (key in unfolded) unfolded - key else unfolded + key }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                            Text(
                                listOf(range, "${list.size} ${if (list.size == 1) "pick" else "picks"}")
                                    .filter { it.isNotBlank() }.joinToString(" · "),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextMuted
                            )
                            val near = Countdown.summaryWith(list.map { (_, p) -> Triple(p.date, p.time, "${p.home} v ${p.away}") }, rememberNow())
                            if (near != null) {
                                Text(near.first, style = MaterialTheme.typography.labelMedium, color = urgencyColor(near.second))
                            }
                            if (bySection == null && (source in ListPicksStore.GROUPS || source == ListPicksStore.GOALSMIX)) FlexWeekLine(state, source, list.map { it.second })
                            if (!com.predictengines.app.BuildConfig.LITE) {
                                val warnedKeys = com.predictengines.app.data.PlaysTwice.warned(state, source)
                                val nTwice = list.count { com.predictengines.app.data.SlipLayout.keyOf(it.second) in warnedKeys }
                                if (nTwice > 0) Text("⚠ $nTwice " + com.predictengines.app.data.PlaysTwice.WEEK_NOTE, style = MaterialTheme.typography.labelSmall, color = DrawAmber)
                            }
                        }
                        Icon(
                            if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = if (open) "Fold" else "Unfold",
                            tint = TextSecondary
                        )
                    }
                }
            }
            if (open && bySection != null) {
                // one section per list that has picks this week, then the played ones with their results
                val parts = ArrayList<Pair<String, List<TopPick>>>()
                for (name in ListPicksStore.GROUPS) {
                    val sub = sectionWeeks?.get(name)?.get(week).orEmpty()
                    if (sub.isNotEmpty()) parts += name to sub
                }
                val playedNow = list.map { it.second }.filter { DateUtils.isPlayed(it.date, it.time) }
                if (playedNow.isNotEmpty()) parts += "Played" to playedNow
                for ((name, sub) in parts) {
                    item(key = "sec_${key}_$name") {
                        Column {
                            Text(
                                "$name \u00b7 ${sub.size} ${if (sub.size == 1) "pick" else "picks"}",
                                style = MaterialTheme.typography.titleSmall, color = TextPrimary
                            )
                            sectionNote(name)?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = TextMuted) }
                        }
                    }
                    slipItems(
                        "${key}_$name", sub.mapIndexed { i, p -> (i + 1) to p },
                        if (name == "Played") PerformanceReport.ALL_LISTS else name, source, state, onOpenTopPick, weekTitle = title
                    )
                }
            } else if (open) {
                // Priwin: the Flex plan of the coming week (split, order and flex by hand); Priwin Picks gets the same
                val showFlexPlan = !com.predictengines.app.BuildConfig.LITE && (source in ListPicksStore.GROUPS || source == ListPicksStore.GOALSMIX) && week != null && week == upcomingWeek
                if (showFlexPlan) {
                    flexItems("flexp_$key", list.filter { !com.predictengines.app.data.SlipLayout.isOut(source, it.second) }, source, source, state, flexHistoryCached(state, source), onOpenTopPick)
                    copyItems("cp_$key", week.toString(), source, state, onOpenTopPick)
                }
                // the Flex plan already shows the week's slips, so the plain slips come only when there is no Flex plan (else every slip showed twice)
                if (!showFlexPlan) slipItems("row_$key", list.filter { !com.predictengines.app.data.SlipLayout.isOut(source, it.second) }, source, source, state, onOpenTopPick, weekTitle = title)
            }
        }
    }
    JumpFab(listState, Modifier.align(Alignment.BottomEnd))
    }
    }
}

/** What each list remembers while the app is open: its opened week cards, "older weeks" switch and scroll position. */
/** Which week cards are open, per league and screen. Kept outside the screen so a date change (which reloads the league) does not close them. */
internal object FixturesMemory {
    val sets = HashMap<String, Set<String>>()
    val flags = HashMap<String, Boolean>()
}

@Composable
internal fun rememberKeptSet(kind: String, leagueId: String): androidx.compose.runtime.MutableState<Set<String>> {
    val st = remember(kind, leagueId) { mutableStateOf(FixturesMemory.sets["$kind|$leagueId"] ?: emptySet()) }
    androidx.compose.runtime.SideEffect { FixturesMemory.sets["$kind|$leagueId"] = st.value }
    return st
}

@Composable
internal fun rememberKeptFlag(kind: String, leagueId: String): androidx.compose.runtime.MutableState<Boolean> {
    val st = remember(kind, leagueId) { mutableStateOf(FixturesMemory.flags["$kind|$leagueId"] ?: false) }
    androidx.compose.runtime.SideEffect { FixturesMemory.flags["$kind|$leagueId"] = st.value }
    return st
}

internal object ListUiMemory {
    val unfolded = HashMap<String, Set<String>>()
    val older = HashMap<String, Boolean>()
    val scroll = HashMap<String, Pair<Int, Int>>()
}

/** Each week's 30 strongest upcoming picks, plus every pick already played; the order stays strongest first. */
private const val BEST_PER_WEEK = 30

private fun bestOfWeeks(list: List<TopPick>, keep: (TopPick) -> Boolean = { false }): List<TopPick> =
    list.groupBy { ReportBuilder.weekStartOf(it.date) }.values.flatMap { week ->
        var room = (BEST_PER_WEEK - week.count { DateUtils.isPlayed(it.date, it.time) }).coerceAtLeast(0)
        week.filter { if (DateUtils.isPlayed(it.date, it.time)) true else if (room > 0) { room--; true } else keep(it) }
    }

private class ListResult(val played: Boolean, val correct: Boolean?, val score: Match?)

@Composable
private fun TopPickCard(
    rank: Int, tp: TopPick, onClick: () -> Unit, modifier: Modifier = Modifier, showBest: Boolean = true,
    result: ListResult? = null,
    spotTag: Pair<String, Boolean>? = null
) {
    val pick = tp.pick
    AppCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "#$rank",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (rank <= 3) WinGreen else TextSecondary,
                modifier = Modifier.width(48.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "${tp.homeDisplay} v ${tp.awayDisplay}",
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    tp.leagueName + " · " + DateUtils.kickoffLabelWithYear(tp.date, tp.time),
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMuted
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        if (result != null && result.played) {
            // A finished game stays on the list with its outcome.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (result.correct) {
                    true -> TagChip("✓ Correct", WinGreen)
                    false -> TagChip("✗ Wrong", LossRed)
                    null -> TagChip("Played · awaiting result", DrawAmber)
                }
                result.score?.let { Text("${it.homeGoals} - ${it.awayGoals}", style = MaterialTheme.typography.titleSmall, color = TextPrimary) }
            }
        } else {
            CountdownChip(tp.date, tp.time)
            KryptoBadges(Kryptonites.shown(Kryptonites.relevant(tp.flags, tp.pick.group), tp.leagueId), Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                pick.label, modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = WinGreen
            )
            Spacer(Modifier.width(8.dp))
            if (showBest) BestPickChip(pick)
        }
        Text(
            if (pick.backers.isEmpty()) {
                "Recorded before it was played"
            } else if (pick.isSingleModel) {
                "${pick.backers[0].model} only · ${pick.backers[0].confidence.roundToInt()}%"
            } else {
                "${pick.backers.joinToString(", ") { it.model }} (${pick.backers.size} of ${pick.modelCount}) · avg ${pick.averageConfidence.roundToInt()}%"
            },
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        if (spotTag != null) {
            Spacer(Modifier.height(6.dp))
            TagChip(spotTag.first, if (spotTag.second) WinGreen else LossRed)
        }
    }
}

@Composable
private fun TabLabel(text: String, today: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text)
        if (today) {
            Spacer(Modifier.width(6.dp))
            TodayDot()
        }
    }
}

/** Played games in the open league that have no score yet (not in the matches file, not entered by you). */
internal fun missingResults(state: AppUiState): List<FixtureItem> {
    val now = LocalDateTime.now()
    return state.fixtures.filter { fx ->
        fx.home != null && fx.away != null && fx.fixture.date.isNotBlank() &&
            DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now) &&
            !state.scores.containsKey(scoreKey(fx.fixture.date, fx.home, fx.away)) &&
            !fx.isPostponed(state.selected?.id.orEmpty(), state.postponed)
    }.sortedByDescending { DateUtils.sortKey(it.fixture.date, it.fixture.time) }
}

/**
 * Played games that have no score yet (neither in the matches file nor entered by you). Tap Add result, pick the
 * score, corners, cards and who scored first, and the stats and picks are settled for you.
 */
@Composable
private fun ResultsEntry(
    state: AppUiState,
    onSaveScore: (Int, Int, Int, MatchExtras?) -> Unit,
    scoreHints: (home: String, away: String) -> List<ScoreCell>,
    onPostpone: (Int, Boolean) -> Unit
) {
    val missing = missingResults(state)
    var flipped by rememberKeptSet("res", state.selected?.id.orEmpty())
    val thisWeek = ReportBuilder.weekStartOf(LocalDate.now().toString())

    var scoring by remember { mutableStateOf<FixtureItem?>(null) }
    val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

    if (state.showLoader) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { com.predictengines.app.ui.components.ThinkingLoader(step = state.loadStep) }
        return
    }
    if (missing.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(
                "No played games are waiting for a result in ${state.selected?.name.orEmpty()}." +
                    if (state.fixtures.any { it.isPostponed(state.selected?.id.orEmpty(), state.postponed) }) " Postponed games are listed on the This league tab." else "",
                style = MaterialTheme.typography.bodyMedium, color = TextMuted
            )
        }
        return
    }

    val missingGroups = remember(missing) { buildWeekGroups(missing) }
    val missState = androidx.compose.foundation.lazy.rememberLazyListState()
    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        state = missState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { PickBar(state.selected?.id.orEmpty()) }
        item {
            AppCard(
                title = "${missing.size} games need a result",
                subtitle = "The matches file has no score for these. Tap Add result and pick the score, corners, cards and who scored first.",
                accentColor = WinGreen
            ) {}
        }
        weekGroups(
            prefix = "r", groups = missingGroups, thisWeek = thisWeek, flipped = flipped,
            onFlip = { flipped = if (it in flipped) flipped - it else flipped + it },
            defaultOpen = { _, _ -> true },
            showMarks = false,
            card = { fx, _, modifier ->
                AppCard(modifier = modifier) {
                    Text(
                        DateUtils.kickoffLabelWithYear(fx.fixture.date, fx.fixture.time),
                        style = MaterialTheme.typography.labelMedium, color = TextMuted
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        fx.fixture.homeTeam,
                        style = MaterialTheme.typography.titleSmall, color = TextPrimary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        fx.fixture.awayTeam,
                        style = MaterialTheme.typography.titleSmall, color = TextPrimary,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(text = "Add result", onClick = { scoring = fx }, color = WinGreen)
                    PickBox(state.selected?.id.orEmpty(), fx.fixture.date, fx.fixture.homeTeam, fx.fixture.awayTeam, fx.fixture.time, fx.home, fx.away)
                    EditTimeButton(state.selected?.id.orEmpty(), fx.fixture.date, fx.fixture.homeTeam, fx.fixture.awayTeam, fx.fixture.time, mHome = fx.home, mAway = fx.away)
                    TextButton(onClick = { onPostpone(fx.id, true) }) { Text("Mark postponed", color = DrawAmber) }
                }
            }
        )
    }
    JumpFab(missState, Modifier.align(Alignment.BottomEnd))
    }

    scoring?.let { fx ->
        ScoreDialog(
            home = fx.home.orEmpty(), away = fx.away.orEmpty(),
            initial = null,
            initialExtras = state.extras[fixtureKey(state.selected?.id.orEmpty(), fx.fixture.date, fx.home.orEmpty(), fx.away.orEmpty())],
            canRemove = false,
            onSave = { h, a, x -> onSaveScore(fx.id, h, a, x); scoring = null },
            onRemove = { scoring = null },
            onDismiss = { scoring = null },
            suggested = suggestedScores(scoreHints(fx.home.orEmpty(), fx.away.orEmpty()))
        )
    }
}

@Composable
private fun LeagueFixtures(
    state: AppUiState,
    parts: LeagueParts,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onOpen: (Int) -> Unit,
    onGoToData: () -> Unit,
    onMark: (date: String, home: String, away: String, pick: TrackablePick, correct: Boolean?) -> Unit,
    onLink: (name: String, target: String) -> Unit,
    onSaveScore: (fixtureId: Int, home: Int, away: Int, extras: MatchExtras?) -> Unit,
    onRemoveScore: (fixtureId: Int) -> Unit,
    scoreHints: (home: String, away: String) -> List<ScoreCell>,
    onPostpone: (fixtureId: Int, on: Boolean) -> Unit
) {
    val leagueName = state.selected?.name.orEmpty()
    if (state.showLoader) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            com.predictengines.app.ui.components.ThinkingLoader(step = state.loadStep)
        }
        return
    }
    if (state.fixtures.isEmpty()) {
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
            EmptyState(
                icon = Icons.Filled.CalendarMonth,
                title = "No fixtures for $leagueName yet",
                message = "Load a fixtures file from your phone and the models will predict every game in it.",
                actionLabel = "Load fixtures file",
                onAction = onGoToData
            )
        }
        return
    }

    val leagueId = state.selected?.id.orEmpty()

    // Upcoming fixtures stay in view. Played games and games that can't be predicted yet are folded away.
    // The split, the Kryptonite hiding and the week grouping are worked out once (see rememberLeagueParts), not on every redraw.
    val upcoming = parts.upcoming
    val played = parts.played
    val notReady = parts.notReady
    val hiddenByKrypto = parts.hiddenByKrypto
    var showPlayed by rememberKeptFlag("showPlayed", state.selected?.id.orEmpty())
    // only the last 2 played weeks are listed first; older played weeks wait behind a button
    var showOlderPlayed by rememberKeptFlag("showOlderPlayed", state.selected?.id.orEmpty())
    var showNotReady by rememberKeptFlag("showNotReady", state.selected?.id.orEmpty())
    // Week groups the user has folded or unfolded (flips the default for that group).
    var flipped by rememberKeptSet("fix", state.selected?.id.orEmpty())
    // The fixture name the user tapped "Link" on; the picker shows the matches file's teams.
    var linking by remember { mutableStateOf<String?>(null) }
    // The played fixture whose score is being typed in.
    var scoring by remember { mutableStateOf<FixtureItem?>(null) }

    val upcomingGroups = remember(parts) { buildWeekGroups(parts.upcoming, parts.bottomIds) }
    val playedGroups = remember(parts, showPlayed) { if (showPlayed) buildWeekGroups(parts.played) else emptyList() }
    val notReadyGroups = remember(parts, showNotReady) { if (showNotReady) buildWeekGroups(parts.notReady) else emptyList() }

    fun markId(fx: FixtureItem, key: String) =
        PredictionRecord.idOf(leagueId, fx.fixture.date, fx.home.orEmpty(), fx.away.orEmpty(), "Consensus", key)
    val toMark = remember(parts, state.marks, leagueId) {
        parts.played.sumOf { fx -> fx.summary?.consensus?.picks.orEmpty().count { markId(fx, it.key) !in state.marks } }
    }

    // switching "Show not-ready fixtures" on takes you to those cards
    var nrFirst by remember { mutableStateOf(true) }
    androidx.compose.runtime.LaunchedEffect(showNotReady) {
        if (nrFirst) { nrFirst = false; return@LaunchedEffect }
        if (!showNotReady) return@LaunchedEffect
        kotlinx.coroutines.delay(80)
        listState.scrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
        var tries = 0
        while (tries < 60 && listState.layoutInfo.visibleItemsInfo.none { it.key == "notready_anchor" } && listState.firstVisibleItemIndex > 0) {
            listState.scrollBy(-600f); tries++
        }
        listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "notready_anchor" }?.index?.let { listState.animateScrollToItem(it) }
    }
    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { PickBar(state.selected?.id.orEmpty()) }
        item {
            AppCard(
                title = "${upcoming.size} upcoming fixtures",
                subtitle = (state.fixturesImport?.fileName ?: "Fixtures file") +
                    " · consensus picks · tap a game for each model's analysis" +
                    if (hiddenByKrypto > 0) " · $hiddenByKrypto hidden by a Kryptonite" else "",
                accentColor = IndigoPrimary
            ) {}
        }

        if (parts.postponed.isNotEmpty()) {
            item(key = "postponed") {
                AppCard(title = "${parts.postponed.size} postponed", subtitle = "Left out of every list and not waiting for a result. A saved score brings a game back.", accentColor = DrawAmber) {
                    parts.postponed.forEach { fx ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("${fx.fixture.homeTeam} v ${fx.fixture.awayTeam}", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                Text(DateUtils.kickoffLabelWithYear(fx.fixture.date, fx.fixture.time), style = MaterialTheme.typography.labelSmall, color = TextMuted)
                            }
                            TextButton(onClick = { onPostpone(fx.id, false) }) { Text("Undo", color = IndigoPrimary) }
                        }
                    }
                }
            }
        }

        if (played.isNotEmpty() || notReady.isNotEmpty()) {
            item(key = "toggles") {
                AppCard {
                    if (played.isNotEmpty()) {
                        ToggleRow(
                            label = "Show played fixtures (${played.size})",
                            note = if (toMark > 0) "$toMark picks still to mark" else "all picks marked",
                            checked = showPlayed,
                            onChange = { showPlayed = it }
                        )
                    }
                    if (played.isNotEmpty() && notReady.isNotEmpty()) Spacer(Modifier.height(8.dp))
                    if (notReady.isNotEmpty()) {
                        ToggleRow(
                            label = "Show not-ready fixtures (${notReady.size})",
                            note = "a team wasn't found in the matches file · tap Link to fix",
                            checked = showNotReady,
                            onChange = { showNotReady = it }
                        )
                    }
                }
            }
        }

        val thisWeek = ReportBuilder.weekStartOf(LocalDate.now().toString())
        val card: @Composable (FixtureItem, Boolean, Modifier) -> Unit = { fx, marksOn, mod ->
            val sk = scoreKey(fx.fixture.date, fx.home.orEmpty(), fx.away.orEmpty())
            FixtureCard(
                fx, state.marks, leagueId, showMarks = marksOn, onMark = onMark,
                onLinkName = { linking = it }, onClick = { onOpen(fx.id) }, modifier = mod,
                score = state.scores[sk], scoreEditable = sk in state.addedScoreKeys && !com.predictengines.app.BuildConfig.LITE, onScore = { scoring = fx },
                postponeLabel = if (!com.predictengines.app.BuildConfig.LITE && fx.home != null && fx.away != null && state.scores[sk] == null) "Mark postponed" else null,
                onPostpone = { onPostpone(fx.id, true) }
            )
        }

        // Played weeks come first (most recent week on top), then upcoming weeks, then not-ready games.
        if (showPlayed) {
            weekGroups(
                prefix = "p", groups = if (showOlderPlayed) playedGroups else playedGroups.take(2), thisWeek = thisWeek, flipped = flipped,
                onFlip = { flipped = if (it in flipped) flipped - it else flipped + it },
                defaultOpen = { index, _ -> index == 0 }, showMarks = true, card = card
            )
            if (playedGroups.size > 2) item(key = "older_played") {
                val older = playedGroups.drop(2)
                AppCard(onClick = { showOlderPlayed = !showOlderPlayed }) {
                    Text(
                        if (showOlderPlayed) "Hide the ${older.size} older played weeks"
                        else "Show ${older.size} older played ${if (older.size == 1) "week" else "weeks"} (${older.sumOf { it.ordered.size }} games)",
                        style = MaterialTheme.typography.titleSmall, color = IndigoPrimary
                    )
                }
            }
        }
        weekGroups(
            prefix = "u", groups = upcomingGroups, thisWeek = thisWeek, flipped = flipped,
            onFlip = { flipped = if (it in flipped) flipped - it else flipped + it },
            defaultOpen = { _, week -> week == null || thisWeek == null || !week.isAfter(thisWeek.plusWeeks(1)) },
            showMarks = false, card = card
        )
        if (showNotReady && notReady.isNotEmpty()) {
            item(key = "notready_anchor") { Spacer(Modifier.height(1.dp)) }
            weekGroups(
                prefix = "n", groups = notReadyGroups, thisWeek = thisWeek, flipped = flipped,
                onFlip = { flipped = if (it in flipped) flipped - it else flipped + it },
                defaultOpen = { _, _ -> true }, showMarks = false, card = card, singleGroupTitle = "Not ready"
            )
        }
    }
    JumpFab(listState, Modifier.align(Alignment.BottomEnd))
    }

    scoring?.let { fx ->
        val sk = scoreKey(fx.fixture.date, fx.home.orEmpty(), fx.away.orEmpty())
        val current = state.scores[sk]
        ScoreDialog(
            home = fx.home.orEmpty(), away = fx.away.orEmpty(),
            initial = current?.let { it.homeGoals to it.awayGoals },
            initialExtras = state.extras[fixtureKey(state.selected?.id.orEmpty(), fx.fixture.date, fx.home.orEmpty(), fx.away.orEmpty())],
            canRemove = sk in state.addedScoreKeys,
            onSave = { h, a, x -> onSaveScore(fx.id, h, a, x); scoring = null },
            onRemove = { onRemoveScore(fx.id); scoring = null },
            onDismiss = { scoring = null },
            suggested = suggestedScores(scoreHints(fx.home.orEmpty(), fx.away.orEmpty()))
        )
    }

    linking?.let { name ->
        NamePickerDialog(
            name = name,
            candidates = state.teams,
            sourceDescription = "your matches file ($leagueName)",
            onPick = { target ->
                onLink(name, target)
                linking = null
            },
            onDismiss = { linking = null }
        )
    }
}

/** What the This league list shows, worked out once per change of fixtures, Kryptonite modes or clock minute. */
private class LeagueParts(
    val upcoming: List<FixtureItem>,
    val played: List<FixtureItem>,
    val notReady: List<FixtureItem>,
    /** Games marked postponed (and with no score), kept out of the other lists. */
    val postponed: List<FixtureItem>,
    val hiddenByKrypto: Int,
    /** Ids of upcoming fixtures a Kryptonite pushes to the bottom of their week. */
    val bottomIds: Set<Int>
)

@Composable
private fun rememberLeagueParts(state: AppUiState, now: LocalDateTime): LeagueParts =
    remember(state.fixtures, state.kryptoModes, state.postponed, state.scores, now) {
        val up = ArrayList<FixtureItem>()
        val pl = ArrayList<FixtureItem>()
        val nr = ArrayList<FixtureItem>()
        val pp = ArrayList<FixtureItem>()
        val lid = state.selected?.id.orEmpty()
        for (fx in state.fixtures) {
            when {
                fx.isPostponed(lid, state.postponed) && !state.scores.containsKey(scoreKey(fx.fixture.date, fx.home.orEmpty(), fx.away.orEmpty())) -> pp.add(fx)
                DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now) -> pl.add(fx)
                fx.summary == null -> nr.add(fx)
                else -> up.add(fx)
            }
        }
        // Kryptonites: flagged upcoming fixtures are hidden or sent to the bottom of their week when you chose that.
        val bottom = HashSet<Int>()
        var hidden = 0
        val it = up.iterator()
        while (it.hasNext()) {
            val fx = it.next()
            when (Kryptonites.effect(fx.summary?.flags.orEmpty(), state.kryptoModes, null, lid)) {
                KryptoMode.HIDE -> { hidden++; it.remove() }
                KryptoMode.BOTTOM -> bottom.add(fx.id)
                else -> {}
            }
        }
        pl.reverse() // most recent first
        LeagueParts(up, pl, nr, pp, hidden, bottom)
    }

private class WeekGroup(val week: LocalDate?, val ordered: List<FixtureItem>)

/** Monday-Sunday groups of fixtures, each in date order (pushed-down ones last). */
private fun buildWeekGroups(fixtures: List<FixtureItem>, bottomIds: Set<Int> = emptySet()): List<WeekGroup> {
    val groups = LinkedHashMap<LocalDate?, MutableList<FixtureItem>>()
    for (fx in fixtures) groups.getOrPut(ReportBuilder.weekStartOf(fx.fixture.date)) { ArrayList() }.add(fx)
    return groups.map { (week, list) ->
        WeekGroup(
            week,
            list.sortedWith(compareBy<FixtureItem> { it.id in bottomIds }.thenBy { DateUtils.sortKey(it.fixture.date, it.fixture.time) })
        )
    }
}

/**
 * Lays fixtures out as Monday-Sunday week groups. Each group has a foldable header and its games
 * sit side by side in a horizontally scrolling row. [defaultOpen] decides which groups start unfolded
 * (index within this list, week start); tapping a header flips that group.
 */
private fun LazyListScope.weekGroups(
    prefix: String,
    groups: List<WeekGroup>,
    thisWeek: LocalDate?,
    flipped: Set<String>,
    onFlip: (String) -> Unit,
    defaultOpen: (index: Int, week: LocalDate?) -> Boolean,
    showMarks: Boolean,
    card: @Composable (FixtureItem, Boolean, Modifier) -> Unit,
    singleGroupTitle: String? = null
) {
    val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    groups.forEachIndexed { index, group ->
        val week = group.week
        val ordered = group.ordered
        val list = ordered
        val key = "$prefix|${week ?: "none"}"
        val open = defaultOpen(index, week) != (key in flipped)
        val title = singleGroupTitle ?: when {
            week == null -> "Date TBC"
            week == thisWeek -> "This week"
            thisWeek != null && week == thisWeek.plusWeeks(1) -> "Next week"
            thisWeek != null && week == thisWeek.minusWeeks(1) -> "Last week"
            else -> "Week of ${week.format(fmt)}"
        }
        val range = if (week != null) "${week.format(fmt)} - ${week.plusDays(6).format(fmt)}" else ""
        item(key = "wk_$key") {
            AppCard(onClick = { onFlip(key) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(
                            listOf(range, "${list.size} ${if (list.size == 1) "game" else "games"}")
                                .filter { it.isNotBlank() }.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted
                        )
                        val near = Countdown.summaryWith(list.map { Triple(it.fixture.date, it.fixture.time, "${it.fixture.homeTeam} v ${it.fixture.awayTeam}") }, rememberNow())
                        if (near != null) {
                            Text(near.first, style = MaterialTheme.typography.labelMedium, color = urgencyColor(near.second))
                        }
                    }
                    Icon(
                        if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (open) "Fold" else "Unfold",
                        tint = TextSecondary
                    )
                }
            }
        }
        if (open) {
            item(key = "row_$key") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(end = 16.dp)
                ) {
                    items(ordered, key = { "fx_${it.id}" }) { fx -> card(fx, showMarks, Modifier.width(300.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(label: String, note: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(note, style = MaterialTheme.typography.labelSmall, color = TextMuted)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun FixtureCard(
    item: FixtureItem,
    marks: Map<String, PredictionRecord>,
    leagueId: String,
    showMarks: Boolean,
    onMark: (date: String, home: String, away: String, pick: TrackablePick, correct: Boolean?) -> Unit,
    onLinkName: (String) -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    score: Match? = null,
    scoreEditable: Boolean = false,
    onScore: () -> Unit = {},
    postponeLabel: String? = null,
    onPostpone: () -> Unit = {}
) {
    val summary = item.summary
    AppCard(modifier = modifier, onClick = if (summary != null) onClick else null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.fixture.homeTeam,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    item.fixture.awayTeam,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (item.fixture.time.isNotBlank() || item.fixture.date.isNotBlank()) {
                Spacer(Modifier.width(12.dp))
                TagChip(DateUtils.kickoffLabel(item.fixture.date, item.fixture.time), IndigoPrimary)
            }
        }
        if (Countdown.of(item.fixture.date, item.fixture.time) != null) {
            Spacer(Modifier.height(6.dp))
            CountdownChip(item.fixture.date, item.fixture.time)
        }
        if (summary != null && Countdown.of(item.fixture.date, item.fixture.time) != null) {
            KryptoBadges(Kryptonites.shown(summary.flags, leagueId), Modifier.padding(top = 6.dp))
        }

        if (showMarks && item.home != null && item.away != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (score != null) {
                    TagChip("Final ${score.homeGoals} - ${score.awayGoals}", WinGreen)
                    TextButton(onClick = onScore) {
                        Text(if (scoreEditable) "Edit score" else "Fix score", color = IndigoPrimary)
                    }
                } else {
                    TextButton(onClick = onScore) { Text("Add score", color = IndigoPrimary) }
                }
            }
        }

        PickBox(leagueId, item.fixture.date, item.fixture.homeTeam, item.fixture.awayTeam, item.fixture.time, item.home, item.away)
        EditTimeButton(leagueId, item.fixture.date, item.fixture.homeTeam, item.fixture.awayTeam, item.fixture.time, mHome = item.home, mAway = item.away)
        if (postponeLabel != null) {
            TextButton(onClick = onPostpone) { Text(postponeLabel, color = DrawAmber) }
        }

        if (summary == null) {
            Spacer(Modifier.height(12.dp))
            val missing = listOfNotNull(
                item.fixture.homeTeam.takeIf { item.home == null },
                item.fixture.awayTeam.takeIf { item.away == null }
            )
            val message = if (missing.isNotEmpty()) {
                "Couldn't find ${missing.joinToString(" and ")} in the matches file."
            } else {
                "Home and away resolve to the same team."
            }
            Text(message, style = MaterialTheme.typography.bodyMedium, color = LossRed)
            missing.forEach { name ->
                TextButton(onClick = { onLinkName(name) }) {
                    Text("Link \"$name\" to a team", color = IndigoPrimary)
                }
            }
            return@AppCard
        }

        val bans = LocalCaptainBans.current
        val bansLeague = LocalCaptainLeague.current
        if (com.predictengines.app.data.CaptainPlanet.gameBanned(bans, leagueId, item.home.orEmpty(), item.away.orEmpty())) {
            Spacer(Modifier.height(12.dp))
            Text(
                "Captain Planet dropped this game (a team or league you approved dropping). Lift it on the Data tab to see its picks again.",
                style = MaterialTheme.typography.labelMedium, color = DrawAmber
            )
            return@AppCard
        }
        val picks = summary.consensus.picks.filter { !com.predictengines.app.data.CaptainPlanet.isBanned(it.key, it.group, bans, bansLeague) }
        val droppedNames = summary.consensus.picks.filter { com.predictengines.app.data.CaptainPlanet.isBanned(it.key, it.group, bans, bansLeague) }.map { it.label }
        Spacer(Modifier.height(12.dp))
        if (droppedNames.isNotEmpty()) {
            Text(
                "Captain Planet held back: " + droppedNames.joinToString(),
                style = MaterialTheme.typography.labelSmall, color = DrawAmber
            )
        }
        if (picks.isEmpty()) {
            if (droppedNames.isEmpty()) Text(
                "No pick available: the models have no usable data for this game.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
            return@AppCard
        }
        picks.forEachIndexed { i, pick ->
            val id = PredictionRecord.idOf(
                leagueId, item.fixture.date, item.home.orEmpty(), item.away.orEmpty(), "Consensus", pick.key
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            pick.label,
                            modifier = Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (i == 0) WinGreen else TextPrimary
                        )
                        if (i == 0) {
                            Spacer(Modifier.width(8.dp))
                            BestPickChip(pick)
                        }
                    }
                    Text(
                        if (pick.isSingleModel) {
                            "${pick.backers[0].model} only · ${pick.backers[0].confidence.roundToInt()}%"
                        } else {
                            "${pick.backers.size} of ${pick.modelCount} models · avg ${pick.averageConfidence.roundToInt()}%"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                if (showMarks) {
                    MarkButtons(
                        state = marks[id]?.correct,
                        onChange = { value ->
                            onMark(
                                item.fixture.date, item.home.orEmpty(), item.away.orEmpty(),
                                TrackablePick("Consensus", pick.key, pick.label, pick.group, pick.averageConfidence),
                                value
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FixtureDetail(
    state: AppUiState,
    onClose: () -> Unit,
    onMark: (date: String, home: String, away: String, pick: TrackablePick, correct: Boolean?) -> Unit,
    onLink: (name: String, target: String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
            }
            Text("Fixture analysis", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        }
        val analysis = state.fixtureAnalysis
        if (analysis == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                com.predictengines.app.ui.components.ThinkingLoader(step = "Brymo, Poisson and Stats are reading this fixture")
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp)
            ) {
                state.fixtures.firstOrNull { it.id == state.openFixtureId }?.summary?.flags?.takeIf { !com.predictengines.app.BuildConfig.LITE }?.let { KryptoBadges(Kryptonites.shown(it, state.selected?.id), Modifier.padding(bottom = 8.dp)) }
                AnalysisContent(
                    analysis,
                    marks = state.marks,
                    leagueId = state.selected?.id.orEmpty(),
                    onMark = { pick, value ->
                        onMark(analysis.date, analysis.homeTeam, analysis.awayTeam, pick, value)
                    },
                    statsTeams = state.statsTeams,
                    onLinkStatsName = onLink
                )
            }
        }
    }
}


/** Jumps to the bottom of the list, and back to the top once you are down there (same button as the Data tab). */
@Composable
private fun JumpFab(listState: androidx.compose.foundation.lazy.LazyListState, modifier: Modifier = Modifier) {
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val nearBottom by remember { androidx.compose.runtime.derivedStateOf { listState.layoutInfo.totalItemsCount > 3 && (!listState.canScrollForward || listState.firstVisibleItemIndex > listState.layoutInfo.totalItemsCount / 2) } }
    androidx.compose.material3.SmallFloatingActionButton(
        onClick = { scope.launch { if (nearBottom) listState.animateScrollToItem(0) else listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) } },
        modifier = modifier.padding(16.dp),
        containerColor = com.predictengines.app.ui.theme.CardSurface, contentColor = IndigoPrimary
    ) { Icon(if (nearBottom) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = if (nearBottom) "Jump to top" else "Jump to bottom") }
}

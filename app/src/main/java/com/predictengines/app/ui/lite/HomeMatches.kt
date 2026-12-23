package com.predictengines.app.ui.lite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.FixtureOverview
import com.predictengines.app.data.FixtureTimes
import com.predictengines.app.data.LiteLabels
import com.predictengines.app.data.LiteLists
import com.predictengines.app.data.PremiumLite
import com.predictengines.app.data.Slips
import com.predictengines.app.data.TopPick
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.MatchRow
import com.predictengines.app.ui.components.RowDivider
import com.predictengines.app.ui.components.SecondaryButton
import com.predictengines.app.ui.components.SectionHeader
import com.predictengines.app.ui.screens.legChance
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.viewmodel.AppUiState
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val TODAY_SHOWN = 5
private const val FIXTURES_SHOWN = 6
private const val FIXTURE_DAYS = 7L

/** Kick-off clock for a row; blank when the time is not known (an unknown 00:00 is never shown as a time). */
private fun clock(time: String): String = if (FixtureTimes.unknown(time)) "" else time.trim().take(5)

private class TodayRow(val pick: TopPick, val source: String)

/**
 * Today's picks from the slips Priwin Picks really shows: only lists that are visible in Lite (never a list set to Never
 * show, and only lists whose slips earned a place), only the slips that earned a place, and only the games the data pack
 * published for the list. The same rules as the Slips tab, narrowed to games that are still to be played today.
 */
private fun todayRows(state: AppUiState, qualified: Map<String, Set<Int>>, today: LocalDate): List<TodayRow> {
    val out = ArrayList<TodayRow>()
    val seen = HashSet<String>()
    for ((_, source) in LiteLists.ALL) {
        val numbers = qualified[source] ?: continue
        if (LiteLists.mode(state, source) == LiteLists.Mode.NEVER) continue
        val slips = Slips.build(weekRanked(LiteLists.picksOf(state, source), source)) { legChance(state, source, it) }
        for (slip in slips) {
            if (slip.number !in numbers) continue
            for (leg in slip.legs) {
                val p = leg.pick
                if (DateUtils.parse(p.date) != today || DateUtils.isPlayed(p.date, p.time)) continue
                if (seen.add("${p.leagueId}|${p.date}|${p.home}|${p.away}|${p.pick.key}")) out += TodayRow(p, source)
            }
        }
    }
    return out.sortedBy { DateUtils.sortKey(it.pick.date, it.pick.time) }
}

/**
 * Today's predictions. While this week's slips are locked for the user (free users Monday to Wednesday, or a premium member
 * whose picks are still being prepared) nothing is read or drawn: the section only says it is locked. The lock comes from
 * [PremiumLite.locked], the same test the slips panel's LockedGate uses.
 */
@Composable
internal fun TodayPredictionsSection(state: AppUiState, insights: LiteInsights?, onOpenPick: (TopPick) -> Unit, onSlips: () -> Unit) {
    val locked = PremiumLite.locked()
    val qualified = insights?.qualified
    val today = remember { LocalDate.now() }
    val rows by produceState<List<TodayRow>?>(
        null, locked, qualified, state.trendPicks, state.handicapPicks, state.cornerPicks, state.listRates, state.liteListModes, state.topPicks,
        state.over15Picks, state.kornerPicks, state.cardPicks, state.bookingPicks, state.over25Picks, state.under25Picks, state.ggPicks,
        state.winDrawPicks, state.totalCornerPicks, PremiumLite.tops
    ) {
        value = if (locked || qualified == null) null
        else withContext(Dispatchers.Default) { todayRows(state, qualified, today) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader("Today's predictions", action = "All slips", onAction = onSlips)
        when {
            locked -> LockedNote()
            rows == null || state.topPicksLoading -> AppCard(title = "Getting today's picks ready...") {}
            rows!!.isEmpty() -> AppCard(title = "No picks for today", subtitle = "Games today that are not in this week's slips are left out. Have a look at the slips for the days ahead.") {
                SecondaryButton(text = "See this week's slips", onClick = onSlips, modifier = Modifier.fillMaxWidth())
            }
            else -> {
                val all = rows!!
                AppCard {
                    all.take(TODAY_SHOWN).forEachIndexed { i, r ->
                        if (i > 0) RowDivider()
                        MatchRow(
                            title = "${r.pick.homeDisplay} v ${r.pick.awayDisplay}",
                            meta = r.pick.leagueName,
                            leading = clock(r.pick.time).ifBlank { "–" },
                            highlight = LiteLabels.pickName(r.pick),
                            trailing = LiteLists.label(r.source),
                            onClick = { onOpenPick(r.pick) }
                        )
                    }
                    if (all.size > TODAY_SHOWN) {
                        RowDivider()
                        Text(
                            "+ ${all.size - TODAY_SHOWN} more today in the slips",
                            style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.padding(top = Spacing.sm)
                        )
                    }
                }
            }
        }
    }
}

/** Shown in place of the picks while they are locked. It reads and shows no pick at all. */
@Composable
private fun LockedNote() {
    val premium = PremiumLite.isPremium()
    val cooking = PremiumLite.updating() || premium
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = DrawAmber)
            Text(
                if (cooking) "Slips are being cooked. Check back soon." else "Today's predictions open for everyone on Thursday.",
                style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f)
            )
        }
        if (!premium) {
            Spacer(Modifier.height(Spacing.sm))
            SecondaryButton(text = "Unlock", onClick = { PremiumLite.openPage = true; PremiumLite.goSettings() }, modifier = Modifier.fillMaxWidth())
        }
    }
}

private fun dayName(d: LocalDate, today: LocalDate): String = when (d) {
    today -> "Today"
    today.plusDays(1) -> "Tomorrow"
    else -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + d.dayOfMonth + " " + d.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
}

/**
 * The next games still to be played, in kick-off order and grouped by day. It is information only: nothing here opens a match.
 * It reads each league's fixtures file (with the corrected dates and times and without removed copies), skips games with a
 * score or that are over, and waits while the app is busy working out the lists, as the Pro kick-off cards do.
 */
@Composable
internal fun UpcomingFixturesSection(state: AppUiState) {
    val busy = state.topPicksLoading || state.importBusy
    val games by produceState<List<FixtureOverview.Game>?>(null, state.leagues, busy) {
        if (!busy) value = withContext(Dispatchers.IO) { FixtureOverview.upcoming(state.leagues) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader("Upcoming fixtures")
        val list = games
        if (list == null) {
            AppCard(title = "Getting the fixtures ready...") {}
            return@Column
        }
        val shown = remember(list) {
            val now = LocalDateTime.now()
            val limit = now.toLocalDate().plusDays(FIXTURE_DAYS)
            val coming = list
                .filter { !DateUtils.isPlayed(it.day.toString(), it.time, now) && it.day <= limit }
                .distinctBy { "${it.leagueId}|${it.day}|${it.home}|${it.away}" }
                .sortedBy { it.sortKey }
            coming.take(FIXTURES_SHOWN) to coming.size
        }
        if (shown.first.isEmpty()) {
            AppCard(title = "No upcoming fixtures", subtitle = "No games in the next $FIXTURE_DAYS days. New fixtures appear when the data is updated.") {}
            return@Column
        }
        val today = LocalDate.now()
        AppCard {
            var lastDay: LocalDate? = null
            shown.first.forEachIndexed { i, g ->
                if (g.day != lastDay) {
                    if (i > 0) Spacer(Modifier.height(Spacing.sm))
                    Text(dayName(g.day, today), style = MaterialTheme.typography.labelLarge, color = TextSecondary, modifier = Modifier.padding(top = if (i > 0) Spacing.xs else 0.dp))
                    lastDay = g.day
                } else RowDivider()
                MatchRow(title = "${g.home} v ${g.away}", meta = g.league, leading = clock(g.time).ifBlank { "–" })
            }
            if (shown.second > shown.first.size) {
                Text(
                    "Next ${shown.first.size} of ${shown.second} games in the coming $FIXTURE_DAYS days",
                    style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.padding(top = Spacing.sm)
                )
            }
        }
    }
}

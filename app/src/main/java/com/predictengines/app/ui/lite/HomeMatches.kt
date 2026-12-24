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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.predictengines.app.ui.components.LocalNow
import com.predictengines.app.ui.components.MatchRow
import com.predictengines.app.ui.components.RowDivider
import com.predictengines.app.ui.components.SecondaryButton
import com.predictengines.app.ui.components.SectionHeader
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.viewmodel.AppUiState
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

private const val TODAY_SHOWN = 5
private const val FIXTURES_SHOWN = 6
private const val FIXTURE_DAYS = 7L

/** Kick-off clock for a row; blank when the time is not known (an unknown 00:00 is never shown as a time). */
private fun clock(time: String): String = if (FixtureTimes.unknown(time)) "" else time.trim().take(5)

internal class TodayRow(val pick: TopPick, val source: String)

/**
 * Today's picks from the slips Priwin Picks really shows: only lists that are visible in Lite (never a list set to Never
 * show, and only lists whose slips earned a place), only the slips that earned a place, and only the games the data pack
 * published for the list. The same rules as the Slips tab, narrowed to today's games; the section drops the finished ones.
 */
internal fun todayRows(state: AppUiState, qualified: Map<String, Set<Int>>, today: LocalDate, slipsOf: (String) -> List<Slips.Slip>): List<TodayRow> {
    val out = ArrayList<TodayRow>()
    val seen = HashSet<String>()
    for ((_, source) in LiteLists.ALL) {
        val numbers = qualified[source] ?: continue
        if (LiteLists.mode(state, source) == LiteLists.Mode.NEVER) continue
        for (slip in slipsOf(source)) {
            if (slip.number !in numbers) continue
            for (leg in slip.legs) {
                val p = leg.pick
                if (DateUtils.parse(p.date) != today) continue
                if (seen.add("${p.leagueId}|${p.date}|${p.home}|${p.away}|${p.pick.key}")) out += TodayRow(p, source)
            }
        }
    }
    return out.sortedBy { DateUtils.sortKey(it.pick.date, it.pick.time) }
}

/**
 * Today's predictions. While this week's slips are locked for the user (free users Monday to Wednesday, or a premium member
 * whose picks are still being prepared) no pick is read for this section: it only says it is locked. The lock comes from
 * [PremiumLite.locked], the same test the slips panel's LockedGate uses. [rows] is null while the picks are not ready.
 */
@Composable
internal fun TodayPredictionsSection(locked: Boolean, rows: List<TodayRow>?, onOpenPick: (TopPick) -> Unit, onSlips: () -> Unit) {
    val now = LocalNow.current
    val all = rows?.filter { !DateUtils.isPlayed(it.pick.date, it.pick.time, now) }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader("Today's predictions", action = "All slips", onAction = onSlips)
        when {
            locked -> LockedNote()
            all == null -> Text("Loading picks…", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            all.isEmpty() -> {
                Text("No picks for today", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                SecondaryButton(text = "View Slips", onClick = onSlips, modifier = Modifier.fillMaxWidth())
            }
            else -> {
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
                            "+ ${all.size - TODAY_SHOWN} more",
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
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = DrawAmber)
            Text(
                if (cooking) "Picks coming soon" else "Picks open Thursday",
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
 * [games] is null while the fixtures are being read or refreshed, so games from before a refresh are never shown.
 */
@Composable
internal fun UpcomingFixturesSection(games: List<FixtureOverview.Game>?) {
    val now = LocalNow.current
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionHeader("Upcoming fixtures")
        if (games == null) {
            Text("Loading fixtures…", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            return@Column
        }
        val coming = remember(games, now) { FixtureOverview.window(games, now, FIXTURE_DAYS) }
        if (coming.isEmpty()) {
            Text("No fixtures in $FIXTURE_DAYS days", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            return@Column
        }
        val shown = coming.take(FIXTURES_SHOWN) to coming.size
        val today = now.toLocalDate()
        Column(Modifier.fillMaxWidth()) {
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
                    "${shown.first.size} of ${shown.second} games",
                    style = MaterialTheme.typography.labelMedium, color = TextSecondary, modifier = Modifier.padding(top = Spacing.sm)
                )
            }
        }
    }
}

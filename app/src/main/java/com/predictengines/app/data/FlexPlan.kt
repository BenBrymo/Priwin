package com.predictengines.app.data

import com.predictengines.app.viewmodel.AppUiState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Flex bets: a slip of N games with a flex of F still wins when F or fewer of its games lose.
 * A list's week of games is cut into slips of about 25 to 30 games; the flex that would have landed them
 * in the past weeks is worked out from the list's own record.
 */
object FlexPlan {
    const val MAX_SLIP = 30
    const val SHORT_HISTORY = 4
    const val MAX_FLEX = 5
    /** The flex is the smallest one that would have landed at least this share of the past slips. */
    const val LAND_SHARE = 0.9

    /** Slip sizes for [n] games: as few slips as keep each at 30 or less, sized evenly (47 -> 24 + 23, 52 -> 26 + 26). */
    fun sizes(n: Int): List<Int> {
        if (n <= 0) return emptyList()
        val k = (n + MAX_SLIP - 1) / MAX_SLIP
        val base = n / k
        val extra = n % k
        return List(k) { base + if (it < extra) 1 else 0 }
    }

    /** [weeks] holds, for each past settled week (newest first), the lost games of every slip of that week. */
    class History(val weeks: List<List<Int>>) {
        val slips: List<Int> get() = weeks.flatten()
        val weekCount: Int get() = weeks.size
        val shortHistory: Boolean get() = weekCount < SHORT_HISTORY

        /** Weeks in which every slip would have landed with this flex. */
        fun weeksWon(flex: Int): Int = weeks.count { w -> w.all { it <= flex } }

        /** The flex to suggest, or null when there is no record or no flex up to [MAX_FLEX] would have held up. */
        fun suggested(): Int? {
            val all = slips
            if (all.isEmpty()) return null
            val f = (1..MAX_FLEX).firstOrNull { f -> all.count { it <= f } >= all.size * LAND_SHARE } ?: return null
            return if (shortHistory) maxOf(f, 3) else f
        }

        fun line(flex: Int): String =
            if (weekCount == 0) "no settled week yet"
            else "would have won ${weeksWon(flex)} of the last $weekCount ${if (weekCount == 1) "week" else "weeks"}"
    }

    /** Past, fully settled weeks of the list, each cut into slips the way [sizes] says; the lost games of every slip. */
    fun history(state: AppUiState, source: String, today: LocalDate = LocalDate.now()): History {
        val visible = state.leagues.map { it.id }.toSet()
        val thisWeek = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val out = ArrayList<Pair<LocalDate, List<Int>>>()
        val mine = state.listEntries.filter { it.source == source && it.leagueId in visible }
        for ((week, wk) in mine.groupBy { ReportBuilder.weekStartOf(it.date) }) {
            if (week == null || !week.isBefore(thisWeek)) continue
            val seen = HashSet<String>()
            val legs = wk.sortedWith(compareByDescending<ListPicksStore.Entry> { it.strength }.thenBy { it.date })
                .filter { seen.add("${it.leagueId}|${it.date}|${it.home}|${it.away}") }
            if (legs.isEmpty() || legs.any { state.marks[it.id] == null }) continue // wait until the whole week is settled
            var i = 0
            val wrong = sizes(legs.size).map { n ->
                val chunk = legs.subList(i, i + n); i += n
                chunk.count { state.marks[it.id]?.correct == false }
            }
            out += week to wrong
        }
        return History(out.sortedByDescending { it.first }.map { it.second })
    }
}

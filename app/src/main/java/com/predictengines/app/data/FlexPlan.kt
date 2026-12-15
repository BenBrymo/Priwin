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
    /** Flex numbers set by hand, per list (source). A list without an entry uses the suggested flex. */
    val manual = androidx.compose.runtime.mutableStateMapOf<String, Int>()
    const val MAX_MANUAL = 15
    var load: (String) -> String? = { null }
    var save: (String, String) -> Unit = { _, _ -> }

    fun loadSaved() {
        manual.clear()
        load("flex_manual").orEmpty().split('\n').forEach { line ->
            val i = line.lastIndexOf('=')
            val v = if (i > 0) line.substring(i + 1).toIntOrNull() else null
            if (v != null) manual[line.substring(0, i)] = v.coerceIn(0, MAX_MANUAL)
        }
    }

    /** The share of this list's settled picks that were right, or null when fewer than 40 are settled. */
    fun hitRate(state: AppUiState, source: String): Double? {
        var n = 0
        var ok = 0
        for (e in state.listEntries) {
            if (e.source != source) continue
            val m = state.marks[com.predictengines.app.data.PredictionRecord.idOf(e.leagueId, e.date, e.home, e.away, source, e.key)] ?: continue
            n++
            if (m.correct == true) ok++
        }
        return if (n >= 40) ok.toDouble() / n else null
    }

    /**
     * The flex for a slip of [n] games: the smallest number of lost games that keeps at least [LAND_SHARE] of such slips
     * landing, given the list's [rate] of right picks. A longer slip gets a bigger flex. Null when the rate is unknown.
     */
    fun flexFor(n: Int, rate: Double?): Int? {
        if (rate == null || n <= 0) return null
        val q = (1.0 - rate).coerceIn(0.01, 0.99)
        var term = Math.pow(1.0 - q, n.toDouble())
        var cum = term
        var f = 0
        while (cum < LAND_SHARE && f < n) {
            f++
            term = term * (n - f + 1) / f * q / (1.0 - q)
            cum += term
        }
        return f.coerceIn(1, minOf(MAX_MANUAL, n))
    }

    /** Sets a list's flex by hand; null goes back to the suggested flex. */
    fun setManual(source: String, flex: Int?) {
        if (flex == null) manual.remove(source) else manual[source] = flex.coerceIn(0, MAX_MANUAL)
        save("flex_manual", manual.entries.joinToString("\n") { "${it.key}=${it.value}" })
    }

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
    class History(val weeks: List<List<Int>>, val starts: List<LocalDate> = emptyList()) {
        val slips: List<Int> get() = weeks.flatten()
        val weekCount: Int get() = weeks.size
        val shortHistory: Boolean get() = weekCount < SHORT_HISTORY

        /** Weeks in which every slip would have landed with this flex. */
        fun weeksWon(flex: Int): Int = weeks.count { w -> w.all { it <= flex } }

        /** The flex to suggest, or null when there is no record or no flex up to [MAX_FLEX] would have held up. */
        fun suggested(): Int? {
            val all = slips
            if (all.isEmpty()) return 3 // no past week to judge from: a cautious start
            val f = (1..MAX_FLEX).firstOrNull { f -> all.count { it <= f } >= all.size * LAND_SHARE } ?: return null
            return if (shortHistory) maxOf(f, 3) else f
        }

        /** One clear sentence on which past weeks a flex would have landed (every slip of the week) and which it would have lost. */
        fun sentence(flex: Int): String {
            if (weekCount == 0) return "Flex $flex: no settled week yet."
            val fmt = java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.ENGLISH)
            fun name(i: Int) = if (i < starts.size) "Week of ${starts[i].format(fmt)}" else "week ${i + 1}"
            val won = weeks.indices.filter { i -> weeks[i].all { it <= flex } }
            val lost = weeks.indices.filter { it !in won }
            val weeksWord = { n: Int -> if (n == 1) "week" else "weeks" }
            return when {
                won.isEmpty() -> "Flex $flex would not have landed any week."
                lost.isEmpty() -> "Flex $flex would have landed all $weekCount ${weeksWord(weekCount)} of slips."
                else -> "Flex $flex would have landed the slips of ${won.size} ${weeksWord(won.size)}: ${won.joinToString(" and ") { name(it) }}. " +
                    "It would have lost: ${lost.joinToString(" and ") { name(it) }}."
            }
        }

        /** The same as [sentence], as short lines: how many weeks, then the weeks it would have won and the weeks it would have lost. */
        fun lines(flex: Int): List<String> {
            if (weekCount == 0) return listOf("Flex $flex: no settled week yet")
            val fmt = java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.ENGLISH)
            fun name(i: Int) = if (i < starts.size) "Week of ${starts[i].format(fmt)}" else "week ${i + 1}"
            val won = weeks.indices.filter { i -> weeks[i].all { it <= flex } }
            val lost = weeks.indices.filter { it !in won }
            val out = arrayListOf("Flex $flex: would have won ${won.size} of $weekCount ${if (weekCount == 1) "week" else "weeks"}")
            if (won.isNotEmpty() && lost.isNotEmpty()) out += "Won: " + won.joinToString(", ") { name(it) }
            if (lost.isNotEmpty()) out += "Lost: " + lost.joinToString(", ") { name(it) }
            return out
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
        val sorted = out.sortedByDescending { it.first }
        return History(sorted.map { it.second }, sorted.map { it.first })
    }
}

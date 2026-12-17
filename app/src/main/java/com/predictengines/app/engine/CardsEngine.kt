package com.predictengines.app.engine

import com.predictengines.app.data.ConsensusVote
import com.predictengines.app.data.CornerListPick
import com.predictengines.app.data.KornerTrend
import com.predictengines.app.data.Match
import java.util.Locale

/**
 * The Cards and Booking points models: the Korners model applied to cards. Per team and venue (home / away) it looks at
 * every past game of the league that has card counts and notes a trend when MORE THAN HALF of at least [MIN_GAMES] games
 * passed a line (a team's own cards, its opponents' cards, or the game's total).
 *  - CARDS: every yellow and every red card counts 1 (HY + HR, AY + AR).
 *  - POINTS: booking points, a yellow card 10 and a red card 25 (the usual bookmaker count).
 */
object CardsEngine {
    const val MIN_GAMES = 5
    const val YELLOW_POINTS = 10
    const val RED_POINTS = 25

    enum class Mode(
        val source: String, val noun: String, val total: String, val home: String, val away: String,
        val totalNarrow: List<Double>, val sideNarrow: List<Double>, val totalWide: List<Double>, val sideWide: List<Double>,
        val reachTotal: Double, val reachSide: Double
    ) {
        CARDS(
            "Cards", "cards", "K_", "KC_H_", "KC_A_",
            listOf(3.5, 4.5, 5.5), listOf(1.5, 2.5), listOf(2.5, 3.5, 4.5, 5.5, 6.5, 7.5), listOf(0.5, 1.5, 2.5, 3.5, 4.5),
            1.0, 0.8
        ),
        POINTS(
            "Booking points", "points", "P_", "PC_H_", "PC_A_",
            listOf(35.5, 45.5, 55.5), listOf(15.5, 25.5), listOf(25.5, 35.5, 45.5, 55.5, 65.5, 75.5), listOf(5.5, 15.5, 25.5, 35.5, 45.5),
            10.0, 8.0
        )
    }

    /** Booking points of a team from its cards (yellow + red) and its reds. */
    fun points(cards: Int, reds: Int?): Int {
        val r = (reds ?: 0).coerceIn(0, cards)
        return (cards - r) * YELLOW_POINTS + r * RED_POINTS
    }

    private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)

    /** One (own, opponent) pair per past game the team played at the venue; null counts are skipped. */
    private fun samples(mode: Mode, team: String, atHome: Boolean, matches: List<Match>): List<Pair<Int, Int>> = matches.sortedBy { com.predictengines.app.data.DateUtils.parse(it.date)?.toEpochDay() ?: 0L }.mapNotNull { m ->
        val x = m.extras ?: return@mapNotNull null
        val hc = x.homeCards ?: return@mapNotNull null
        val ac = x.awayCards ?: return@mapNotNull null
        val h = if (mode == Mode.CARDS) hc else points(hc, x.homeReds)
        val a = if (mode == Mode.CARDS) ac else points(ac, x.awayReds)
        if (atHome && m.homeTeam == team) h to a else if (!atHome && m.awayTeam == team) a to h else null
    }

    private fun trends(mode: Mode, team: String, other: String, homeSide: Boolean, matches: List<Match>, wide: Boolean, onlyKey: String? = null): List<KornerTrend> {
        val s = samples(mode, team, homeSide, matches)
        val n = s.size
        if (n < MIN_GAMES) return emptyList()
        val where = if (homeSide) "at home" else "away"
        val noun = mode.noun
        val out = ArrayList<KornerTrend>()
        val ownKey = if (homeSide) mode.home else mode.away
        val oppKey = if (homeSide) mode.away else mode.home
        val tot = { p: Pair<Int, Int> -> p.first + p.second }
        val own = { p: Pair<Int, Int> -> p.first }
        val opp = { p: Pair<Int, Int> -> p.second }
        val avgTotal = s.map { it.first + it.second }.average()
        val avgOwn = s.map { it.first }.average()
        val avgOpp = s.map { it.second }.average()
        val matchName = if (mode == Mode.CARDS) "Match cards" else "Match booking points"
        fun add(key: String, label: String, note: String, avg: Double, line: Double, reach: Double, value: (Pair<Int, Int>) -> Int, test: (Pair<Int, Int>) -> Boolean) {
            val k = s.count(test)
            val mo = KornersEngine.momentum(s.map(value))
            if (onlyKey != null) { if (key != onlyKey) return } else if (k * 2 <= n) return
            out.add(KornerTrend(key, label, k, n, note, Math.abs(line - avg) <= reach, avg, mo?.second ?: 0.0, mo?.third ?: 0.0, if (mo != null) 3 else 0))
        }
        val oLine = onlyKey?.let { Regex("([0-9]+\\.[0-9])$").find(it)?.groupValues?.get(1)?.toDouble() }
        for (line in if (oLine != null) listOf(oLine) else if (wide) mode.totalWide else mode.totalNarrow) {
            add("${mode.total}O${fmt(line)}", "$matchName over ${fmt(line)}", "$team $where: ${matchName.lowercase()} over ${fmt(line)}", avgTotal, line, mode.reachTotal * 2, tot) { it.first + it.second > line }
            add("${mode.total}U${fmt(line)}", "$matchName under ${fmt(line)}", "$team $where: ${matchName.lowercase()} under ${fmt(line)}", avgTotal, line, mode.reachTotal * 2, tot) { it.first + it.second < line }
        }
        for (line in if (oLine != null) listOf(oLine) else if (wide) mode.sideWide else mode.sideNarrow) {
            add("${ownKey}O${fmt(line)}", "$team $noun over ${fmt(line)}", "$team $where: own $noun over ${fmt(line)}", avgOwn, line, mode.reachSide, own) { it.first > line }
            add("${ownKey}U${fmt(line)}", "$team $noun under ${fmt(line)}", "$team $where: own $noun under ${fmt(line)}", avgOwn, line, mode.reachSide, own) { it.first < line }
            add("${oppKey}O${fmt(line)}", "$other $noun over ${fmt(line)}", "$team $where: opponent $noun over ${fmt(line)}", avgOpp, line, mode.reachSide, opp) { it.second > line }
            add("${oppKey}U${fmt(line)}", "$other $noun under ${fmt(line)}", "$team $where: opponent $noun under ${fmt(line)}", avgOpp, line, mode.reachSide, opp) { it.second < line }
        }
        return out
    }

    /** Every line of either team that passed (more than half of 5+ games), for the options shown on a game. */
    fun trendList(mode: Mode, home: String, away: String, matches: List<Match>): List<KornerTrend> =
        trends(mode, home, away, true, matches, wide = true) + trends(mode, away, home, false, matches, wide = true)

    /** A line the user picked by hand: how often each team's games passed it (any record, not only more than half). */
    fun customTrends(mode: Mode, home: String, away: String, matches: List<Match>, key: String): List<KornerTrend> =
        trends(mode, home, away, true, matches, wide = true, onlyKey = key) + trends(mode, away, home, false, matches, wide = true, onlyKey = key)

    /** The game's tracked selection: the obvious first pick from every line that passed, or null when neither team has a trend. */
    fun best(mode: Mode, home: String, away: String, matches: List<Match>): CornerListPick? =
        KornersEngine.pick(trendList(mode, home, away, matches), mode.source, unitOf(mode))

    fun unitOf(mode: Mode) = if (mode == Mode.POINTS) 5.0 else 1.0
}

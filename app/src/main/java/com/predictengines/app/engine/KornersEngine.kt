package com.predictengines.app.engine

import com.predictengines.app.data.ConsensusVote
import com.predictengines.app.data.CornerListPick
import com.predictengines.app.data.KornerTrend
import com.predictengines.app.data.Match
import java.util.Locale

/**
 * The Korners model. It looks only at corners, venue by venue, using every past game of the league that has corner counts:
 *  - the team's own corners and its opponents' corners when the team plays at HOME (home team) or AWAY (away team);
 *  - a trend is noted when MORE THAN HALF of at least [MIN_GAMES] recorded games passed a line (3/5, 7/10 ...), the way Brymo
 *    tags a team only when more than half of its matches fit.
 * The tracked pick ([best]) uses the usual lines; [trendList] keeps every line that passed so a game can show options.
 */
object KornersEngine {
    const val MIN_GAMES = 5
    private val TOTAL_LINES = listOf(8.5, 9.5, 10.5, 11.5)
    private val OWN_LINES = listOf(5.5, 6.5)
    private val OPP_LINES = listOf(4.5, 5.5, 6.5)
    private val WIDE_TOTAL = listOf(7.5, 8.5, 9.5, 10.5, 11.5, 12.5)
    private val WIDE_SIDE = listOf(1.5, 2.5, 3.5, 4.5, 5.5, 6.5, 7.5, 8.5)


    /** Momentum of a series in date order: the average, the last 3 games' average and the average before them (needs 6+ games). */
    internal fun momentum(v: List<Int>): Triple<Double, Double, Double>? {
        if (v.size < 6) return null
        val recent = v.takeLast(3).average()
        val early = v.dropLast(3).average()
        return Triple(v.average(), recent, early)
    }

    private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)

    /** One (own corners, opponent corners) pair per past game the team played at the venue. */
    private fun samples(team: String, atHome: Boolean, matches: List<Match>): List<Pair<Int, Int>> = matches.sortedBy { com.predictengines.app.data.DateUtils.parse(it.date)?.toEpochDay() ?: 0L }.mapNotNull { m ->
        val x = m.extras ?: return@mapNotNull null
        val h = x.homeCorners ?: return@mapNotNull null
        val a = x.awayCorners ?: return@mapNotNull null
        if (atHome && m.homeTeam == team) h to a else if (!atHome && m.awayTeam == team) a to h else null
    }

    /** [homeSide]: the trends are for the home team at home (selections are about it and its opponent). */
    private fun trends(team: String, other: String, homeSide: Boolean, matches: List<Match>, wide: Boolean, onlyKey: String? = null): List<KornerTrend> {
        val s = samples(team, homeSide, matches)
        val n = s.size
        if (n < MIN_GAMES) return emptyList()
        val where = if (homeSide) "at home" else "away"
        val out = ArrayList<KornerTrend>()
        val ownKey = if (homeSide) "TC_H_" else "TC_A_"
        val oppKey = if (homeSide) "TC_A_" else "TC_H_"
        val tot = { p: Pair<Int, Int> -> p.first + p.second }
        val own = { p: Pair<Int, Int> -> p.first }
        val opp = { p: Pair<Int, Int> -> p.second }
        val avgTotal = s.map { it.first + it.second }.average()
        val avgOwn = s.map { it.first }.average()
        val avgOpp = s.map { it.second }.average()
        fun add(key: String, label: String, note: String, avg: Double, line: Double, reach: Double, value: (Pair<Int, Int>) -> Int, test: (Pair<Int, Int>) -> Boolean) {
            val k = s.count(test)
            val mo = KornersEngine.momentum(s.map(value))
            if (onlyKey != null) { if (key != onlyKey) return } else if (k * 2 <= n) return
            out.add(KornerTrend(key, label, k, n, note, Math.abs(line - avg) <= reach, avg, mo?.second ?: 0.0, mo?.third ?: 0.0, if (mo != null) 3 else 0))
        }
        val oLine = onlyKey?.let { KEY.matchEntire(it)?.groupValues?.get(3)?.toDouble() }
        for (line in if (oLine != null) listOf(oLine) else if (wide) WIDE_TOTAL else TOTAL_LINES) {
            add("C_O${fmt(line)}", "Match corners over ${fmt(line)}", "$team $where: match corners over ${fmt(line)}", avgTotal, line, 2.0, tot) { it.first + it.second > line }
            add("C_U${fmt(line)}", "Match corners under ${fmt(line)}", "$team $where: match corners under ${fmt(line)}", avgTotal, line, 2.0, tot) { it.first + it.second < line }
        }
        for (line in if (oLine != null) listOf(oLine) else if (wide) WIDE_SIDE else OWN_LINES) {
            val who = if (homeSide) team else team
            add("${ownKey}O${fmt(line)}", "$who corners over ${fmt(line)}", "$team $where: own corners over ${fmt(line)}", avgOwn, line, 1.5, own) { it.first > line }
            add("${ownKey}U${fmt(line)}", "$who corners under ${fmt(line)}", "$team $where: own corners under ${fmt(line)}", avgOwn, line, 1.5, own) { it.first < line }
        }
        for (line in if (oLine != null) listOf(oLine) else if (wide) WIDE_SIDE else OPP_LINES) {
            add("${oppKey}O${fmt(line)}", "$other corners over ${fmt(line)}", "$team $where: opponent corners over ${fmt(line)}", avgOpp, line, 1.5, opp) { it.second > line }
            add("${oppKey}U${fmt(line)}", "$other corners under ${fmt(line)}", "$team $where: opponent corners under ${fmt(line)}", avgOpp, line, 1.5, opp) { it.second < line }
        }
        return out
    }

    /** Every line of either team that passed (more than half of 5+ games), for the options shown on a game. */
    fun trendList(home: String, away: String, matches: List<Match>): List<KornerTrend> =
        trends(home, away, true, matches, wide = true) + trends(away, home, false, matches, wide = true)

    /** A line the user picked by hand: how often each team's games passed it (any record, not only more than half), for the pick's reason. */
    fun customTrends(home: String, away: String, matches: List<Match>, key: String): List<KornerTrend> =
        trends(home, away, true, matches, wide = true, onlyKey = key) + trends(away, home, false, matches, wide = true, onlyKey = key)

    /** The game's tracked Korners selection: the obvious first pick from every line that passed, or null when neither team has a trend. */
    fun best(home: String, away: String, matches: List<Match>): CornerListPick? =
        pick(trendList(home, away, matches), "Korners", 1.0)

    /** The first pick of [all] (see [options]) as the list's tracked selection, its reasons joined into the label. */
    fun pick(all: List<KornerTrend>, source: String, unit: Double): CornerListPick? {
        val o = options(all, emptySet(), 0, unit).first ?: return null
        return CornerListPick(o.key, o.label + " · " + o.reasons.joinToString("; "), o.trends.map { ConsensusVote("$source ${it.k}/${it.n}", it.k * 100.0 / it.n) })
    }

    // ---- options for one game ------------------------------------------------------------------

    /** One selection of the game with everything that backs it and the [reasons] to show for it. */
    data class Option(val key: String, val label: String, val trends: List<KornerTrend>, val score: Double, val near: Boolean, val reasons: List<String>) {
        val rate: Double get() = trends.map { it.k * 100.0 / it.n }.average()
        val conflict: String? get() = null
    }

    data class Options(val first: Option?, val alternatives: List<Option>, val all: List<Option>, val dropped: List<Option>)

    private val KEY = Regex("^(.*)_([OU])(\\d+\\.\\d)$")

    /**
     * One plain line for a trend, starting with whose games it is: the record, the average, and how the last 3 games differ from
     * the games before when the change is 20% or more. "Den Haag away: own corners under 8.5 (7/7). They average about 4. Last 3 games: about 2, down from about 4 before."
     */
    internal fun reasonOf(t: KornerTrend): String {
        val noun = when {
            t.key.startsWith("C_") || t.key.startsWith("TC_") -> "corners"
            t.key.startsWith("K") -> "cards"
            else -> "points"
        }
        val total = t.key.length > 1 && t.key[1] == '_' && !t.key.startsWith("TC_")
        val opponent = t.note.contains(": opponent ")
        val who = when { total -> "The games average"; opponent -> "Opponents average"; else -> "They average" }
        val got = when { total -> "the games had"; opponent -> "opponents got"; else -> "they got" }
        val sb = StringBuilder("${t.note} (${t.k}/${t.n}).")
        if (t.avg > 0) sb.append(" $who about ${Math.round(t.avg)} $noun.")
        if (t.recentN > 0) {
            val ratio = if (t.early > 0) t.recent / t.early else if (t.recent > 0) 2.0 else 1.0
            if (ratio >= 1.2 || ratio <= 0.8)
                sb.append(" In the last ${t.recentN} games $got about ${Math.round(t.recent)}, ${if (ratio >= 1.2) "up" else "down"} from about ${Math.round(t.early)} before.")
        }
        return sb.toString()
    }

    private fun oneDecimal(v: Double) = String.format(Locale.US, "%.1f", v)

    /**
     * The first pick and up to [maxAlternatives] alternatives, leaving out the selections in [off] (not offered by the user's app).
     * Each selection is weighed the way a bettor would: how often it held (k/n), how far the team's average sits on the safe side of
     * the line, whether the recent games point the same way (momentum), and whether another trend squeezes it into a 1-2 step window
     * (then it ranks lower; a wide window is fine). Nothing is flagged risky: the weighing decides the order.
     */
    fun options(trends: List<KornerTrend>, off: Set<String>, maxAlternatives: Int = 3, unit: Double = 1.0): Options {
        val groups = trends.groupBy { it.key }
        data class Parsed(val key: String, val metric: String, val over: Boolean, val line: Double)
        val parsed = groups.keys.mapNotNull { k -> KEY.matchEntire(k)?.let { Parsed(k, it.groupValues[1], it.groupValues[2] == "O", it.groupValues[3].toDouble()) } }.associateBy { it.key }
        val all = groups.map { (key, l) ->
            val p = parsed[key]
            var score = l.map { it.k * 100.0 / it.n }.average() + 100.0 * (l.size - 1)
            val reasons = ArrayList<String>()
            l.forEach { reasons += reasonOf(it) }
            if (p != null) {
                val avg = l.map { it.avg }.filter { it > 0 }.average().takeIf { !it.isNaN() }
                if (avg != null) {
                    val margin = (if (p.over) avg - p.line else p.line - avg) / avg
                    score += margin.coerceIn(-0.5, 1.0) * 30
                }
                var mom = 0
                for (t in l) {
                    if (t.recentN == 0) continue
                    val ratio = if (t.early > 0) t.recent / t.early else if (t.recent > 0) 2.0 else 1.0
                    val up = ratio >= 1.2
                    val down = ratio <= 0.8
                    val agrees = (p.over && up) || (!p.over && down)
                    val against = (p.over && down) || (!p.over && up)
                    if (agrees) mom += 1
                    if (against) mom -= 1
                }
                score += mom * 8
                // another trend of the same metric in the other direction that leaves only a 1-2 step window
                val squeezed = parsed.values.any { o ->
                    o.metric == p.metric && o.over != p.over &&
                        (if (p.over) o.line - p.line else p.line - o.line).let { it > 0 && it <= 2.0 * unit }
                }
                if (squeezed) score -= 25
            }
            Option(key, l.first().label, l, score, l.any { it.near }, reasons)
        }
        val order = compareByDescending<Option> { it.score }.thenByDescending { it.trends.sumOf { t -> t.n } }
        val live = all.filter { it.key !in off }.sortedWith(order)
        return Options(live.firstOrNull(), live.drop(1).take(maxAlternatives), all.sortedBy { it.key }, all.filter { it.key in off })
    }
}

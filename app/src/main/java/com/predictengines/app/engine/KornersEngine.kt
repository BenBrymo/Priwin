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

    private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)

    /** One (own corners, opponent corners) pair per past game the team played at the venue. */
    private fun samples(team: String, atHome: Boolean, matches: List<Match>): List<Pair<Int, Int>> = matches.mapNotNull { m ->
        val x = m.extras ?: return@mapNotNull null
        val h = x.homeCorners ?: return@mapNotNull null
        val a = x.awayCorners ?: return@mapNotNull null
        if (atHome && m.homeTeam == team) h to a else if (!atHome && m.awayTeam == team) a to h else null
    }

    /** [homeSide]: the trends are for the home team at home (selections are about it and its opponent). */
    private fun trends(team: String, other: String, homeSide: Boolean, matches: List<Match>, wide: Boolean): List<KornerTrend> {
        val s = samples(team, homeSide, matches)
        val n = s.size
        if (n < MIN_GAMES) return emptyList()
        val where = if (homeSide) "at home" else "away"
        val out = ArrayList<KornerTrend>()
        val ownKey = if (homeSide) "TC_H_" else "TC_A_"
        val oppKey = if (homeSide) "TC_A_" else "TC_H_"
        val avgTotal = s.map { it.first + it.second }.average()
        val avgOwn = s.map { it.first }.average()
        val avgOpp = s.map { it.second }.average()
        fun add(key: String, label: String, note: String, avg: Double, line: Double, reach: Double, test: (Pair<Int, Int>) -> Boolean) {
            val k = s.count(test)
            if (k * 2 > n) out.add(KornerTrend(key, label, k, n, note, Math.abs(line - avg) <= reach))
        }
        for (line in if (wide) WIDE_TOTAL else TOTAL_LINES) {
            add("C_O${fmt(line)}", "Match corners over ${fmt(line)}", "$team $where: match corners over ${fmt(line)}", avgTotal, line, 2.0) { it.first + it.second > line }
            add("C_U${fmt(line)}", "Match corners under ${fmt(line)}", "$team $where: match corners under ${fmt(line)}", avgTotal, line, 2.0) { it.first + it.second < line }
        }
        for (line in if (wide) WIDE_SIDE else OWN_LINES) {
            val who = if (homeSide) team else team
            add("${ownKey}O${fmt(line)}", "$who corners over ${fmt(line)}", "$team $where: own corners over ${fmt(line)}", avgOwn, line, 1.5) { it.first > line }
            add("${ownKey}U${fmt(line)}", "$who corners under ${fmt(line)}", "$team $where: own corners under ${fmt(line)}", avgOwn, line, 1.5) { it.first < line }
        }
        for (line in if (wide) WIDE_SIDE else OPP_LINES) {
            add("${oppKey}O${fmt(line)}", "$other corners over ${fmt(line)}", "$team $where: opponent corners over ${fmt(line)}", avgOpp, line, 1.5) { it.second > line }
            add("${oppKey}U${fmt(line)}", "$other corners under ${fmt(line)}", "$team $where: opponent corners under ${fmt(line)}", avgOpp, line, 1.5) { it.second < line }
        }
        return out
    }

    /** Every line of either team that passed (more than half of 5+ games), for the options shown on a game. */
    fun trendList(home: String, away: String, matches: List<Match>): List<KornerTrend> =
        trends(home, away, true, matches, wide = true) + trends(away, home, false, matches, wide = true)

    /** The game's tracked Korners selection (the best record among the usual lines), or null when neither team has a trend. */
    fun best(home: String, away: String, matches: List<Match>): CornerListPick? {
        val all = trends(home, away, true, matches, false) + trends(away, home, false, matches, false)
        if (all.isEmpty()) return null
        val byKey = all.groupBy { it.key }
        fun score(l: List<KornerTrend>) = l.map { it.k * 100.0 / it.n }.average() + 100.0 * (l.size - 1)
        val (key, list) = byKey.entries.maxWithOrNull(
            compareBy<Map.Entry<String, List<KornerTrend>>> { score(it.value) }.thenBy { it.value.sumOf { t -> t.n } }
        )!!
        val label = list.first().label + " · " + list.joinToString("; ") { "${it.note} (${it.k}/${it.n})" }
        return CornerListPick(key, label, list.map { ConsensusVote("Korners ${it.k}/${it.n}", it.k * 100.0 / it.n) })
    }

    // ---- options for one game ------------------------------------------------------------------

    /** One selection of the game with everything that backs it. [conflict] says when another trend leaves it a narrow window. */
    data class Option(val key: String, val label: String, val trends: List<KornerTrend>, val score: Double, val near: Boolean, val conflict: String?) {
        val rate: Double get() = trends.map { it.k * 100.0 / it.n }.average()
    }

    data class Options(val first: Option?, val alternatives: List<Option>, val all: List<Option>, val dropped: List<Option>)

    private val KEY = Regex("^(.*)_([OU])(\\d+\\.\\d)$")

    /**
     * The first choice and up to three alternatives, leaving out the selections in [off] (not offered by the user's app).
     * Lines near the team's average come first; a line that another trend squeezes into a 1-2 corner window is marked risky.
     */
    fun options(trends: List<KornerTrend>, off: Set<String>, maxAlternatives: Int = 3, unit: Double = 1.0): Options {
        val groups = trends.groupBy { it.key }
        data class Parsed(val key: String, val metric: String, val over: Boolean, val line: Double)
        val parsed = groups.keys.mapNotNull { k -> KEY.matchEntire(k)?.let { Parsed(k, it.groupValues[1], it.groupValues[2] == "O", it.groupValues[3].toDouble()) } }.associateBy { it.key }
        fun rec(l: List<KornerTrend>) = l.joinToString(" + ") { "${it.k}/${it.n}" }
        val all = groups.map { (key, l) ->
            val p = parsed[key]
            var conflict: String? = null
            if (p != null) for (o in parsed.values) {
                if (o.metric != p.metric || o.over == p.over) continue
                val lo = if (p.over) p.line else o.line
                val hi = if (p.over) o.line else p.line
                if (hi <= lo || hi - lo > 2.0 * unit) continue
                val width = ((hi - lo) / unit).toInt().coerceAtLeast(1)
                val first = (lo + 0.5).toInt()
                val window = if (width == 1) "exactly $first" else "$first or ${first + 1}"
                val others = groups.getValue(o.key)
                val other = others.first()
                // the opposite trend sets a floor (it went over a line) or a ceiling (it went under a line) for the usual corners
                val subject = other.label.substringBefore(if (o.over) " over" else " under")
                val more = if (unit > 1.0) (Math.ceil(o.line / unit) * unit).toInt() else (o.line + 0.5).toInt()
                val fewer = if (unit > 1.0) (Math.floor(o.line / unit) * unit).toInt() else (o.line - 0.5).toInt()
                val usual = if (o.over) "usually reach $more or more" else "usually stay at $fewer or fewer"
                val mine = if (p.over) "Over ${fmt(p.line)}" else "Under ${fmt(p.line)}"
                conflict = "RISKY, very little room. ${others.joinToString(" and ") { "${it.note} (${it.k}/${it.n})" }}, so $subject $usual."
                break
            }
            Option(key, l.first().label, l, l.map { it.k * 100.0 / it.n }.average() + 100.0 * (l.size - 1), l.any { it.near }, conflict)
        }
        fun rank(o: Option) = o.score - (if (o.conflict != null) 15 else 0)
        val order = compareByDescending<Option> { it.near }.thenByDescending { rank(it) }.thenByDescending { it.trends.sumOf { t -> t.n } }
        val live = all.filter { it.key !in off }.sortedWith(order)
        return Options(live.firstOrNull(), live.drop(1).take(maxAlternatives), all.sortedBy { it.key }, all.filter { it.key in off })
    }
}

package com.predictengines.app.engine

import com.predictengines.app.data.CornerListPick
import com.predictengines.app.data.ConsensusVote
import com.predictengines.app.data.Match
import java.util.Locale

/**
 * The Korners model. It looks only at corners, venue by venue, using every past game of the league that has corner counts:
 *  - the team's own corners and its opponents' corners when the team plays at HOME (home team) or AWAY (away team);
 *  - a trend is noted when MORE THAN HALF of at least [MIN_GAMES] recorded games passed a line (3/5, 7/10 ...), the way Brymo
 *    tags a team only when more than half of its matches fit.
 * Each trend of the two teams backs one selection of the coming game; the selection with the most backers wins, then the best record.
 */
object KornersEngine {
    const val MIN_GAMES = 5
    private val TOTAL_LINES = listOf(8.5, 9.5, 10.5, 11.5)
    private val OWN_LINES = listOf(5.5, 6.5)
    private val OPP_LINES = listOf(4.5, 5.5, 6.5)

    private fun fmt(v: Double) = String.format(Locale.US, "%.1f", v)

    /** One (own corners, opponent corners) pair per past game the team played at the venue. */
    private fun samples(team: String, atHome: Boolean, matches: List<Match>): List<Pair<Int, Int>> = matches.mapNotNull { m ->
        val x = m.extras ?: return@mapNotNull null
        val h = x.homeCorners ?: return@mapNotNull null
        val a = x.awayCorners ?: return@mapNotNull null
        if (atHome && m.homeTeam == team) h to a else if (!atHome && m.awayTeam == team) a to h else null
    }

    private data class Trend(val key: String, val label: String, val k: Int, val n: Int, val note: String)

    /** [homeSide]: the trends are for the home team at home (selections are about it and its opponent). */
    private fun trends(team: String, other: String, homeSide: Boolean, matches: List<Match>): List<Trend> {
        val s = samples(team, homeSide, matches)
        val n = s.size
        if (n < MIN_GAMES) return emptyList()
        val where = if (homeSide) "at home" else "away"
        val out = ArrayList<Trend>()
        // the fixture's own sides: the team is the home team of the coming game when homeSide, else the away team
        val ownKey = if (homeSide) "TC_H_" else "TC_A_"
        val oppKey = if (homeSide) "TC_A_" else "TC_H_"
        fun add(key: String, label: String, note: String, test: (Pair<Int, Int>) -> Boolean, inverse: Boolean = true) {
            val k = s.count(test)
            if (k * 2 > n) out.add(Trend(key, label, k, n, note))
        }
        for (line in TOTAL_LINES) {
            add("C_O${fmt(line)}", "Corners Over ${fmt(line)}", "$team $where: match corners over ${fmt(line)}", { it.first + it.second > line })
            add("C_U${fmt(line)}", "Corners Under ${fmt(line)}", "$team $where: match corners under ${fmt(line)}", { it.first + it.second < line })
        }
        for (line in OWN_LINES) {
            add("${ownKey}O${fmt(line)}", "$team corners over ${fmt(line)}", "$team $where: own corners over ${fmt(line)}", { it.first > line })
            add("${ownKey}U${fmt(line)}", "$team corners under ${fmt(line)}", "$team $where: own corners under ${fmt(line)}", { it.first < line })
        }
        for (line in OPP_LINES) {
            add("${oppKey}O${fmt(line)}", "$other corners over ${fmt(line)}", "$team $where: opponent corners over ${fmt(line)}", { it.second > line })
            add("${oppKey}U${fmt(line)}", "$other corners under ${fmt(line)}", "$team $where: opponent corners under ${fmt(line)}", { it.second < line })
        }
        return out
    }

    /** The game's best Korners selection, or null when neither team has a trend. */
    fun best(home: String, away: String, matches: List<Match>): CornerListPick? {
        val all = trends(home, away, true, matches) + trends(away, home, false, matches)
        if (all.isEmpty()) return null
        val byKey = all.groupBy { it.key }
        fun score(l: List<Trend>) = l.map { it.k * 100.0 / it.n }.average() + 100.0 * (l.size - 1)
        val (key, list) = byKey.entries.maxWithOrNull(
            compareBy<Map.Entry<String, List<Trend>>> { score(it.value) }.thenBy { it.value.sumOf { t -> t.n } }
        )!!
        val label = list.first().label + " · " + list.joinToString("; ") { "${it.note} (${it.k}/${it.n})" }
        return CornerListPick(key, label, list.map { ConsensusVote("Korners ${it.k}/${it.n}", it.k * 100.0 / it.n) })
    }
}

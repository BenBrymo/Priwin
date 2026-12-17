package com.predictengines.app.data

import com.predictengines.app.viewmodel.AppUiState

/**
 * Games of a list whose team has an earlier game in the same list and week with no result in Priwin yet. The later pick was worked
 * out before that result, so it may be less accurate. Once the earlier result is in, the warning goes away.
 */
object PlaysTwice {
    fun message(team: String) = "Second game of the week for $team. Wait for the first result before you bet."
    const val WEEK_NOTE = "games here belong to teams that play twice this week. Their second picks may change after the first game."

    private var stamp: Pair<Any, Any>? = null
    private val bySource = HashMap<String, Map<String, String>>()

    /** Game keys (see [SlipLayout.keyOf]) of [source] that carry the warning, each with the team that plays twice. */
    fun warned(state: AppUiState, source: String): Map<String, String> {
        val s = stamp
        if (s == null || s.first !== state.listEntries || s.second !== state.marks) { bySource.clear(); stamp = state.listEntries to state.marks }
        return bySource.getOrPut(source) { compute(state, source) }
    }

    private fun compute(state: AppUiState, source: String): Map<String, String> {
        val out = HashMap<String, String>()
        val games = state.listEntries.filter { it.source == source }
            .distinctBy { "${it.leagueId}|${it.date}|${it.home}|${it.away}" }
            .sortedBy { DateUtils.sortKey(it.date, it.time) }
        for ((_, week) in games.groupBy { ReportBuilder.weekStartOf(it.date) }) {
            val earlier = HashMap<String, MutableList<ListPicksStore.Entry>>()
            for (g in week) {
                val key = "${g.leagueId}|${g.date}|${g.home}|${g.away}"
                val waiting = listOf(g.home to g.homeDisplay, g.away to g.awayDisplay).firstOrNull { (team, _) -> earlier[team].orEmpty().any { e -> state.marks[e.id] == null } }
                if (waiting != null) out[key] = waiting.second.ifBlank { waiting.first }
                listOf(g.home, g.away).forEach { earlier.getOrPut(it) { ArrayList() }.add(g) }
            }
        }
        return out
    }
}

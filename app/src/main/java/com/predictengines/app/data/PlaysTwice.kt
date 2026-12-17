package com.predictengines.app.data

import com.predictengines.app.viewmodel.AppUiState

/**
 * Games of a list whose team has an earlier game in the same list and week with no result in Priwin yet. The later pick was worked
 * out before that result, so it may be less accurate. Once the earlier result is in, the warning goes away.
 */
object PlaysTwice {
    const val MESSAGE = "This team plays twice this week. The pick was made before its first game, so it may be less accurate."
    const val WEEK_NOTE = "games here belong to teams that play twice this week. Their second picks may change after the first game."

    private var stamp: Pair<Any, Any>? = null
    private val bySource = HashMap<String, Set<String>>()

    /** Game keys (see [SlipLayout.keyOf]) of [source] that carry the warning. */
    fun warned(state: AppUiState, source: String): Set<String> {
        val s = stamp
        if (s == null || s.first !== state.listEntries || s.second !== state.marks) { bySource.clear(); stamp = state.listEntries to state.marks }
        return bySource.getOrPut(source) { compute(state, source) }
    }

    private fun compute(state: AppUiState, source: String): Set<String> {
        val out = HashSet<String>()
        val games = state.listEntries.filter { it.source == source }
            .distinctBy { "${it.leagueId}|${it.date}|${it.home}|${it.away}" }
            .sortedBy { DateUtils.sortKey(it.date, it.time) }
        for ((_, week) in games.groupBy { ReportBuilder.weekStartOf(it.date) }) {
            val earlier = HashMap<String, MutableList<ListPicksStore.Entry>>()
            for (g in week) {
                val key = "${g.leagueId}|${g.date}|${g.home}|${g.away}"
                val waiting = listOf(g.home, g.away).any { team -> earlier[team].orEmpty().any { e -> state.marks[e.id] == null } }
                if (waiting) out += key
                listOf(g.home, g.away).forEach { earlier.getOrPut(it) { ArrayList() }.add(g) }
            }
        }
        return out
    }
}

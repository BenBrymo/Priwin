package com.predictengines.app.data

/** Priwin: the "Goals mix" list. Over 1.5, Over 2.5 and Under 2.5 in one list, one pick per game (the strongest of the three). */
object GoalsMix {
    fun merge(vararg lists: List<TopPick>): List<TopPick> {
        val best = LinkedHashMap<String, TopPick>()
        for (l in lists) for (p in l) {
            val k = "${p.leagueId}|${p.date}|${p.home}|${p.away}"
            val cur = best[k]
            if (cur == null || p.pick.strength > cur.pick.strength) best[k] = p
        }
        return best.values.sortedByDescending { it.pick.strength }
    }
}

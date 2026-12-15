package com.predictengines.app.data

/**
 * Finds a played game by its teams even when the date is a day or two off (a fixtures file or a typed-in score can be
 * a day late). A team pair meets once per league season, so the same two teams within [DAYS] days is the same game.
 */
object NearDates {
    const val DAYS = 3

    /** Every game under its own date key, plus the same game under the dates up to [DAYS] days either side (an exact key always wins). */
    fun index(matches: List<Match>): Map<String, Match> {
        val out = HashMap<String, Match>(matches.size * 4)
        for (m in matches) out[scoreKey(m.date, m.homeTeam, m.awayTeam)] = m
        for (off in 1..DAYS) {
            for (m in matches) {
                val d = DateUtils.parse(m.date) ?: continue
                out.putIfAbsent(scoreKey(d.minusDays(off.toLong()).toString(), m.homeTeam, m.awayTeam), m)
                out.putIfAbsent(scoreKey(d.plusDays(off.toLong()).toString(), m.homeTeam, m.awayTeam), m)
            }
        }
        return out
    }

    fun keys(matches: List<Match>): Set<String> = index(matches).keys

    /** True when [a] is the same game as one in [basePairs] (same teams, same score, a different date within [DAYS] days). */
    fun isTwin(a: Match, basePairs: Map<String, List<Match>>): Boolean {
        val ad = DateUtils.parse(a.date) ?: return false
        return basePairs[a.homeTeam + "|" + a.awayTeam].orEmpty().any { b ->
            val bd = DateUtils.parse(b.date)
            b.date != a.date && b.homeGoals == a.homeGoals && b.awayGoals == a.awayGoals && bd != null &&
                Math.abs(java.time.temporal.ChronoUnit.DAYS.between(bd, ad)) <= DAYS
        }
    }

    /** Set by the view model: how many typed-in scores copy a game the matches file already has, and the button that removes them. */
    var duplicateCount: (League) -> Int = { 0 }
    var removeDuplicates: (League) -> Int = { 0 }
}

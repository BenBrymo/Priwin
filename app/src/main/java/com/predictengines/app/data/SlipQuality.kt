package com.predictengines.app.data

import java.time.LocalDate

/**
 * Which slips of which list have earned a place in Priwin Picks. Slips are rebuilt from the recorded picks the way they are
 * shown (a week's picks by strength, one per game, cut into slips of 8), and each slip NUMBER is judged on its own record,
 * because slip 1 holds the strongest picks and later slips hold weaker ones. A slip counts as clean when none of its 8
 * picks lost, which is what a bettor who combines slips needs.
 *
 * A slip number qualifies when it has at least [MIN_SLIPS] settled slips over [MIN_WEEKS] weeks (an early record until [FIRM_SLIPS]), at least [MIN_CLEAN]% of them
 * clean, at most [MAX_BAD]% bad (3 or more lost), no bad slip among its last [RECENT] weeks, and its list has had no week
 * with two or more bad slips in those last weeks (the weeks that hurt when slips are combined).
 */
object SlipQuality {
    const val MIN_SLIPS = 4
    const val MIN_WEEKS = 4
    /** Below this many settled slips a slip number counts, but is marked as an early record. */
    const val FIRM_SLIPS = 8
    const val MIN_CLEAN = 30.0
    const val MAX_BAD = 15.0
    const val RECENT = 4

    class Position(val number: Int, val slips: Int, val weeks: Int, val clean: Int, val oneLost: Int, val bad: Int, val badRecent: Boolean) {
        val cleanRate: Double get() = if (slips == 0) 0.0 else clean * 100.0 / slips
        val oneLostRate: Double get() = if (slips == 0) 0.0 else oneLost * 100.0 / slips
        val badRate: Double get() = if (slips == 0) 0.0 else bad * 100.0 / slips
        val early: Boolean get() = slips < FIRM_SLIPS
        val qualifiesAlone: Boolean get() = slips >= MIN_SLIPS && weeks >= MIN_WEEKS && cleanRate >= MIN_CLEAN && badRate <= MAX_BAD && !badRecent
    }

    /** [pairClean]/[tripleClean]: of the weeks where the first 2 (or 3) qualifying slips were all settled, the % in which all of them were clean. */
    class ListQuality(
        val list: String, val positions: List<Position>, val badWeekRecent: Boolean,
        val pairClean: Double?, val pairWeeks: Int, val tripleClean: Double?, val tripleWeeks: Int
    ) {
        /** The slip numbers Priwin Picks may show for this list. */
        val qualified: Set<Int> get() = if (badWeekRecent) emptySet() else positions.filter { it.qualifiesAlone }.map { it.number }.toSet()
    }

    private class Slip(val week: LocalDate, val number: Int, val settled: Boolean, val lost: Int)

    fun analyse(
        entries: Collection<ListPicksStore.Entry>, marks: Map<String, PredictionRecord>, sources: Collection<String>, size: Int = Slips.SIZE
    ): Map<String, ListQuality> {
        val out = LinkedHashMap<String, ListQuality>()
        for (source in sources) {
            val slips = ArrayList<Slip>()
            for ((week, wk) in entries.filter { it.source == source }.groupBy { ReportBuilder.weekStartOf(it.date) }) {
                if (week == null) continue
                val seen = HashSet<String>()
                val legs = wk.sortedWith(compareByDescending<ListPicksStore.Entry> { it.strength }.thenBy { it.date })
                    .filter { seen.add("${it.leagueId}|${it.date}|${it.home}|${it.away}") }
                legs.chunked(size).forEachIndexed { i, chunk ->
                    if (chunk.size < size) return@forEachIndexed
                    val lost = chunk.count { marks[it.id]?.correct == false }
                    val settled = chunk.all { marks[it.id] != null }
                    if (settled || lost >= Slips.BAD_LOSSES) slips += Slip(week, i + 1, settled, lost)
                }
            }
            if (slips.isEmpty()) continue
            val recentWeeks = slips.map { it.week }.distinct().sortedDescending().take(RECENT).toSet()
            val positions = slips.groupBy { it.number }.toSortedMap().map { (n, ss) ->
                Position(
                    n, ss.size, ss.map { it.week }.distinct().size,
                    ss.count { it.settled && it.lost == 0 }, ss.count { it.settled && it.lost == 1 }, ss.count { it.lost >= Slips.BAD_LOSSES },
                    ss.any { it.week in recentWeeks && it.lost >= Slips.BAD_LOSSES }
                )
            }
            val badWeekRecent = slips.filter { it.week in recentWeeks && it.lost >= Slips.BAD_LOSSES }.groupBy { it.week }.values.any { it.size >= 2 }
            val good = positions.filter { it.qualifiesAlone }.map { it.number }
            fun combo(k: Int): Pair<Double?, Int> {
                if (good.size < k) return null to 0
                val pick = good.take(k)
                val byWeek = slips.filter { it.number in pick }.groupBy { it.week }.filterValues { w -> w.map { it.number }.toSet().containsAll(pick) && w.all { it.settled } }
                if (byWeek.isEmpty()) return null to 0
                val clean = byWeek.values.count { w -> w.all { it.lost == 0 } }
                return (clean * 100.0 / byWeek.size) to byWeek.size
            }
            val (p2, w2) = combo(2); val (p3, w3) = combo(3)
            out[source] = ListQuality(source, positions, badWeekRecent, p2, w2, p3, w3)
        }
        return out
    }
}

package com.predictengines.app.data

import java.time.LocalDate

/**
 * Which lists (and how many of their slips) have earned a place in Priwin Picks.
 *
 * Users may combine ANY 2 or 3 slips of a list, so a list is judged on how its slips behave together, not slip by slip.
 * Slips are rebuilt from the recorded picks the way they are shown (a week's picks by strength, one per game, cut into slips
 * of 8). A slip is bad when 3 or more of its games lost. For each recent week with b bad slips out of s known slips, the
 * chance that a random pair has no bad slip is C(s-b,2)/C(s,2), and for a random triple C(s-b,3)/C(s,3). Averaged over the
 * last [RECENT_WEEKS] weeks:
 *  - pairs must be free of bad slips at least [MIN_PAIR]% of the time and triples at least [MIN_TRIPLE]%,
 *  - at least [MIN_WEEKS] weeks must be known, and the last two weeks must not both have two or more bad slips.
 * The weak tail is trimmed: slips 1..N are shown, N being the largest count of slips (at least 3) for which that holds.
 */
object SlipQuality {
    const val MIN_PAIR = 80.0
    const val MIN_TRIPLE = 70.0
    const val MIN_WEEKS = 4
    const val RECENT_WEEKS = 8
    const val MIN_SHOWN = 3

    class WeekRow(val week: LocalDate, val slips: Int, val bad: Int)

    class ListQuality(
        val list: String, val maxSlips: Int, val shown: Int, val weeks: List<WeekRow>,
        val pairPct: Double?, val triplePct: Double?, val lastTwoBad: Boolean
    ) {
        /** The slip numbers Priwin Picks may show for this list (1..shown); none when the list does not qualify. */
        val qualified: Set<Int> get() = (1..shown).toSet()
        val ok: Boolean get() = shown > 0
    }

    private class Slip(val week: LocalDate, val number: Int, val bad: Boolean)

    private fun choose(n: Int, k: Int): Double {
        if (k > n || n < 0) return 0.0
        var r = 1.0
        for (i in 1..k) r = r * (n - k + i) / i
        return r
    }

    /** The recent weeks of [slips] and the averaged pair/triple chance, or nulls when there are too few weeks. */
    private class Eval(val weeks: List<WeekRow>, val pair: Double?, val triple: Double?, val lastTwoBad: Boolean) {
        val passes: Boolean
            get() = weeks.count { it.slips >= 3 } >= MIN_WEEKS && pair != null && triple != null &&
                pair >= MIN_PAIR && triple >= MIN_TRIPLE && !lastTwoBad
    }

    private fun evaluate(slips: List<Slip>): Eval {
        val rows = slips.groupBy { it.week }.map { (w, ss) -> WeekRow(w, ss.size, ss.count { it.bad }) }
            .sortedByDescending { it.week }.take(RECENT_WEEKS)
        val pairs = rows.filter { it.slips >= 2 }.map { choose(it.slips - it.bad, 2) / choose(it.slips, 2) }
        val triples = rows.filter { it.slips >= 3 }.map { choose(it.slips - it.bad, 3) / choose(it.slips, 3) }
        val lastTwo = rows.take(2)
        return Eval(
            rows, pairs.takeIf { it.isNotEmpty() }?.average()?.times(100), triples.takeIf { it.isNotEmpty() }?.average()?.times(100),
            lastTwo.size == 2 && lastTwo.all { it.bad >= 2 }
        )
    }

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
                    // a slip is known once it has settled, or once it already has too many lost games
                    if (settled || lost >= Slips.BAD_LOSSES) slips += Slip(week, i + 1, lost >= Slips.BAD_LOSSES)
                }
            }
            if (slips.isEmpty()) continue
            val maxN = slips.maxOf { it.number }
            var shown = 0
            for (n in maxN downTo MIN_SHOWN) {
                if (evaluate(slips.filter { it.number <= n }).passes) { shown = n; break }
            }
            val ev = evaluate(slips.filter { it.number <= (if (shown > 0) shown else maxN) })
            out[source] = ListQuality(source, maxN, shown, ev.weeks, ev.pair, ev.triple, ev.lastTwoBad)
        }
        return out
    }
}

package com.predictengines.app.data

/** Bet slips: a week's ranked picks of one list, cut by the Flex plan (about 25 to 30 different games per slip). [SIZE] is only the size of the quality-check slips used for the Report and for which lists qualify; it is not shown. */
object Slips {
    const val SIZE = 8

    /** [hit] is how often this kind of pick has landed in your record (0-100), [safe] the same corrected for few picks; null = no record yet. */
    data class Leg(val rank: Int, val pick: TopPick, val hit: Double?, val safe: Double?)

    data class Slip(val number: Int, val legs: List<Leg>, val size: Int = SIZE) {
        val isShort: Boolean get() = legs.size < size
        private val known: List<Leg> get() = legs.filter { it.hit != null }
        val withRecord: Int get() = known.size
        /** Every leg with a record landing (hit rates multiplied, 0-100); null when no leg has a record yet. */
        val chance: Double? get() = known.takeIf { it.isNotEmpty() }?.fold(1.0) { a, l -> a * (l.hit ?: 0.0) / 100.0 }?.times(100.0)
        val cautious: Double? get() = known.takeIf { it.isNotEmpty() }?.fold(1.0) { a, l -> a * (l.safe ?: 0.0) / 100.0 }?.times(100.0)
        val expected: Double get() = known.sumOf { (it.hit ?: 0.0) / 100.0 }
    }

    /**
     * How a list's slips did in your record: [slips] settled slips (every leg settled, or already 3+ legs lost), [bad] of them lost
     * 3 or more legs, over [weeks] weeks with a settled slip, of which [badWeeks] had two or more such slips (the weeks that hurt
     * when slips are combined). Slips are rebuilt from the recorded picks the way they are shown: a week's picks by strength,
     * one per game, cut into slips of [size].
     */
    data class History(val weeks: Int, val slips: Int, val bad: Int, val badWeeks: Int) {
        val badRate: Double get() = if (slips == 0) 0.0 else bad * 100.0 / slips
    }

    const val BAD_LOSSES = 3

    fun history(
        entries: Collection<ListPicksStore.Entry>, marks: Map<String, PredictionRecord>, source: String,
        from: java.time.LocalDate? = null, size: Int = SIZE
    ): History {
        var weeks = 0; var slips = 0; var bad = 0; var badWeeks = 0
        val mine = entries.filter { e ->
            e.source == source && (from == null || DateUtils.parse(e.date)?.let { !it.isBefore(from) } == true)
        }
        for ((_, wk) in mine.groupBy { ReportBuilder.weekStartOf(it.date) }) {
            val seen = HashSet<String>()
            val legs = wk.sortedWith(compareByDescending<ListPicksStore.Entry> { it.strength }.thenBy { it.date })
                .filter { seen.add("${it.leagueId}|${it.date}|${it.home}|${it.away}") }
            var weekSlips = 0; var weekBad = 0
            for (chunk in legs.chunked(size)) {
                val lost = chunk.count { marks[it.id]?.correct == false }
                val allSettled = chunk.all { marks[it.id] != null }
                if (!allSettled && lost < BAD_LOSSES) continue
                weekSlips++
                if (lost >= BAD_LOSSES) weekBad++
            }
            if (weekSlips > 0) { weeks++; slips += weekSlips; bad += weekBad; if (weekBad >= 2) badWeeks++ }
        }
        return History(weeks, slips, bad, badWeeks)
    }

    /** A finished slip that landed: every pick right, or only one lost (two or more lost never counts). */
    data class WonSlip(val week: java.time.LocalDate, val source: String, val number: Int, val right: Int, val size: Int, val legs: List<ListPicksStore.Entry> = emptyList())

    const val WON_MIN = 6

    /** Settled slips (rebuilt the way they are shown) of the given lists that were fully won or had 6+ picks right, newest week first. */
    fun won(entries: Collection<ListPicksStore.Entry>, marks: Map<String, PredictionRecord>, sources: Collection<String>): List<WonSlip> {
        val out = ArrayList<WonSlip>()
        for (source in sources) {
            val mine = entries.filter { it.source == source }
            for ((week, wk) in mine.groupBy { ReportBuilder.weekStartOf(it.date) }) {
                if (week == null) continue
                val seen = HashSet<String>()
                val legs = wk.sortedWith(compareByDescending<ListPicksStore.Entry> { it.strength }.thenBy { it.date })
                    .filter { seen.add("${it.leagueId}|${it.date}|${it.home}|${it.away}") }
                cut(legs).forEachIndexed { i, chunk ->
                    if (!chunk.all { marks[it.id] != null }) return@forEachIndexed
                    val right = chunk.count { marks[it.id]?.correct == true }
                    if (chunk.size >= WON_MIN && chunk.size - right <= 1) out += WonSlip(week, source, i + 1, right, chunk.size, chunk)
                }
            }
        }
        return out.sortedWith(compareByDescending<WonSlip> { it.week }.thenByDescending { it.right })
    }

    /**
     * [ranked] is the week's picks, strongest first, with their rank. Only the strongest pick of each game is kept,
     * so no slip holds the same game twice; then the Flex plan cuts them into even slips.
     */
    /** Cuts a week's games into the Flex plan's slips (even parts of at most 30). */
    fun <T> cut(legs: List<T>): List<List<T>> {
        var from = 0
        return FlexPlan.sizes(legs.size).map { n -> legs.subList(from, from + n).also { from += n } }
    }

    fun build(ranked: List<Pair<Int, TopPick>>, chance: (TopPick) -> Pair<Double, Double>?): List<Slip> {
        val seen = HashSet<String>()
        val legs = ranked.filter { (_, tp) -> seen.add("${tp.leagueId}|${tp.date}|${tp.home}|${tp.away}") }
            .map { (rank, tp) -> chance(tp).let { c -> Leg(rank, tp, c?.first, c?.second) } }
        return cut(legs).mapIndexed { i, l -> Slip(i + 1, l, l.size) }
    }
}

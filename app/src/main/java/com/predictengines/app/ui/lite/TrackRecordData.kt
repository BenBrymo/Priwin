package com.predictengines.app.ui.lite

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/*
 * The figures of the Stats tab. Plain Kotlin with no Android or app classes, so it can be tested on its own.
 *
 * A "prediction" is one pick on one game: the same pick written down by several lists counts once.
 * Accuracy is won / (won + lost). Picks with no result are never part of it.
 */

/** One settled prediction. [id] is the game and the pick, without the list it came from. */
data class TrackResult(
    val id: String, val date: LocalDate?, val won: Boolean, val type: String,
    val home: String, val away: String, val pick: String, val league: String, val markedAt: Long
)

/** A game and pick with no result yet, whose game has been played. */
data class TrackWaiting(val id: String, val date: LocalDate?)

enum class TrackPeriod(val label: String, val previousLabel: String) {
    WEEK("Week", "previous 7 days"), MONTH("Month", "previous 4 weeks"), YEAR("Year", "year before"), ALL("All", "")
}

data class TrackTally(val won: Int, val lost: Int) {
    val total: Int get() = won + lost
    /** 0-100, or null when nothing is settled. */
    val accuracy: Int? get() = if (total == 0) null else Math.round(won * 100.0 / total).toInt()
}

/** One bar of the trend chart: a short [label] under it and the [detail] shown when it is chosen. */
data class TrackBucket(val label: String, val detail: String, val tally: TrackTally)

data class TrackSummary(
    val tally: TrackTally,
    /** The period before this one, only when both hold enough results to compare. */
    val previous: TrackTally?,
    val buckets: List<TrackBucket>,
    val types: List<Pair<String, TrackTally>>,
    /** Newest first. */
    val recent: List<TrackResult>,
    val waiting: Int
)

object TrackRecord {
    /** Fewest settled picks in each period before the two are compared. */
    const val MIN_COMPARE = 10
    private const val MAX_BARS = 12

    private fun tally(x: List<TrackResult>) = TrackTally(x.count { it.won }, x.count { !it.won })

    /** One result per game and pick; when two disagree the one marked last wins. */
    fun dedupe(results: List<TrackResult>): List<TrackResult> =
        results.groupBy { it.id }.values.map { same -> same.maxByOrNull { it.markedAt }!! }

    /** First day of the period, or null for all time. */
    fun start(period: TrackPeriod, today: LocalDate): LocalDate? = when (period) {
        TrackPeriod.WEEK -> today.minusDays(6)
        TrackPeriod.MONTH -> today.minusDays(27)
        TrackPeriod.YEAR -> today.withDayOfMonth(1).minusMonths(11)
        TrackPeriod.ALL -> null
    }

    private fun previousStart(period: TrackPeriod, start: LocalDate): LocalDate = when (period) {
        TrackPeriod.WEEK -> start.minusDays(7)
        TrackPeriod.MONTH -> start.minusDays(28)
        else -> start.minusMonths(12)
    }

    private fun between(d: LocalDate?, from: LocalDate, to: LocalDate) = d != null && !d.isBefore(from) && !d.isAfter(to)

    fun summarize(all: List<TrackResult>, waiting: List<TrackWaiting>, period: TrackPeriod, today: LocalDate, locale: Locale = Locale.getDefault()): TrackSummary {
        val results = dedupe(all)
        val from = start(period, today)
        // all time also keeps results whose date is unknown; they cannot sit in a dated period or on the chart
        val inPeriod = if (from == null) results else results.filter { between(it.date, from, today) }
        val now = tally(inPeriod)
        val before = if (from == null) null else tally(results.filter { between(it.date, previousStart(period, from), from.minusDays(1)) })
        val settled = results.mapTo(HashSet()) { it.id }
        val open = waiting.filter { it.id !in settled && (from == null || between(it.date, from, today)) }.distinctBy { it.id }.size
        return TrackSummary(
            tally = now,
            previous = before?.takeIf { it.total >= MIN_COMPARE && now.total >= MIN_COMPARE },
            buckets = buckets(inPeriod, period, today, locale),
            types = inPeriod.groupBy { it.type.ifBlank { "Other" } }.map { it.key to tally(it.value) }
                .sortedWith(compareByDescending<Pair<String, TrackTally>> { it.second.total }.thenBy { it.first }),
            recent = inPeriod.sortedWith(compareByDescending<TrackResult> { it.date ?: LocalDate.MIN }.thenByDescending { it.markedAt }),
            waiting = open
        )
    }

    private fun buckets(results: List<TrackResult>, period: TrackPeriod, today: LocalDate, locale: Locale): List<TrackBucket> {
        fun fmt(p: String, d: LocalDate) = d.format(DateTimeFormatter.ofPattern(p, locale))
        fun range(from: LocalDate, to: LocalDate, label: String, detail: String) =
            TrackBucket(label, detail, tally(results.filter { between(it.date, from, to) }))
        fun months(first: LocalDate, count: Int) = (0 until count).map { i ->
            val a = first.plusMonths(i.toLong())
            range(a, a.plusMonths(1).minusDays(1), fmt("MMM", a), fmt("MMMM yyyy", a))
        }
        return when (period) {
            TrackPeriod.WEEK -> (6 downTo 0).map { val d = today.minusDays(it.toLong()); range(d, d, fmt("EEE", d), fmt("EEE d MMM", d)) }
            TrackPeriod.MONTH -> (3 downTo 0).map {
                val end = today.minusDays(7L * it); val a = end.minusDays(6)
                range(a, end, fmt("d MMM", a), fmt("d MMM", a) + " – " + fmt("d MMM", end))
            }
            TrackPeriod.YEAR -> months(today.withDayOfMonth(1).minusMonths(11), 12)
            TrackPeriod.ALL -> {
                val first = results.mapNotNull { it.date }.filter { !it.isAfter(today) }.minOrNull() ?: return emptyList()
                val start = first.withDayOfMonth(1)
                val count = ChronoUnit.MONTHS.between(start, today.withDayOfMonth(1)).toInt() + 1
                if (count <= MAX_BARS) months(start, count)
                else (first.year..today.year).toList().takeLast(MAX_BARS).map { y ->
                    range(LocalDate.of(y, 1, 1), LocalDate.of(y, 12, 31), "$y", "$y")
                }
            }
        }
    }
}

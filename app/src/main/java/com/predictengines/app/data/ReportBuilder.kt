package com.predictengines.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class Breakdown(val name: String, val correct: Int, val wrong: Int) {
    val total: Int get() = correct + wrong
    val hitRatePercent: Int get() = if (total == 0) 0 else Math.round(correct * 100.0 / total).toInt()
}

/**
 * One Monday-Sunday week. [weekStart] is null for fixtures with no usable date.
 * [pending] = played fixtures' consensus picks that haven't been ticked or crossed yet (current league only).
 */
data class WeekReport(
    val weekStart: LocalDate?,
    val correct: Int,
    val wrong: Int,
    val pending: Int,
    val bySource: List<Breakdown>,
    val byMarket: List<Breakdown>,
    val records: List<PredictionRecord>
) {
    val total: Int get() = correct + wrong
    val hitRatePercent: Int get() = if (total == 0) 0 else Math.round(correct * 100.0 / total).toInt()
}

object ReportBuilder {

    private val SOURCE_ORDER = listOf("Consensus", "Brymo", "Poisson", "Stats")

    /** The weekly lists repeat picks that are already counted under the models, so they stay out of the totals. */
    private val LIST_SOURCES = setOf("Top 20", "Goals mix", "Handicap", "Over 1.5", "Loki", "Corners", "1H Under 1.5", "1H Under 2.5", "1H Over 0.5", "2H Over 0.5", "Team 1-3 goals", "Corners Over", "Under 3.5", "Over 2.5", "Under 2.5", "GG", "Win or Draw", "Korners", "Cards", "Booking points", "Team corners U6.5", "Trends")

    fun weekStartOf(date: String): LocalDate? =
        DateUtils.parse(date)?.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    /** Played fixtures' consensus picks still waiting for a tick or cross, per week. */
    fun pending(
        fixtures: List<FixtureItem>,
        marks: Map<String, PredictionRecord>,
        leagueId: String,
        now: LocalDateTime = LocalDateTime.now(),
        postponed: Set<String> = emptySet()
    ): Map<LocalDate?, Int> {
        val out = HashMap<LocalDate?, Int>()
        for (fx in fixtures) {
            val summary = fx.summary ?: continue
            val home = fx.home ?: continue
            val away = fx.away ?: continue
            if (!DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now)) continue
            if (fixtureKey(leagueId, fx.fixture.date, home, away) in postponed) continue
            val open = summary.consensus.picks.count {
                PredictionRecord.idOf(leagueId, fx.fixture.date, home, away, "Consensus", it.key) !in marks
            }
            if (open > 0) out.merge(weekStartOf(fx.fixture.date), open, Int::plus)
        }
        return out
    }

    /** Newest week first; the "no date" group last. */
    fun weeks(all: Collection<PredictionRecord>, pending: Map<LocalDate?, Int> = emptyMap()): List<WeekReport> {
        // the weekly lists have their own reports; picks a Kryptonite held back are only judged for the performance cards
        val records = all.filter { it.source !in LIST_SOURCES && !it.source.endsWith(PerformanceReport.HIDDEN_SUFFIX) }
        val byWeek = records.groupBy { weekStartOf(it.date) }
        val keys = (byWeek.keys + pending.keys).distinct()
        return keys.map { start ->
            val recs = (byWeek[start] ?: emptyList()).sortedWith(compareBy({ it.date }, { it.home }, { it.source }))
            val counted = recs.filter { it.source !in LIST_SOURCES }
            WeekReport(
                weekStart = start,
                correct = counted.count { it.correct },
                wrong = counted.count { !it.correct },
                pending = pending[start] ?: 0,
                bySource = breakdown(recs, { it.source }, SOURCE_ORDER),
                byMarket = breakdown(counted, { it.group }, emptyList()),
                records = recs
            )
        }.sortedWith(compareByDescending<WeekReport> { it.weekStart != null }.thenByDescending { it.weekStart })
    }

    private fun breakdown(
        recs: List<PredictionRecord>,
        keyOf: (PredictionRecord) -> String,
        order: List<String>
    ): List<Breakdown> =
        recs.groupBy(keyOf).map { (name, rs) -> Breakdown(name, rs.count { it.correct }, rs.count { !it.correct }) }
            .sortedWith(compareBy({ order.indexOf(it.name).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { -it.total }))

    fun weekLabel(start: LocalDate?): String {
        if (start == null) return "No date"
        val end = start.plusDays(6)
        val day = DateTimeFormatter.ofPattern("d", Locale.getDefault())
        val dayMonth = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
        val full = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
        return if (start.month == end.month && start.year == end.year) {
            "${start.format(day)} – ${end.format(full)}"
        } else if (start.year == end.year) {
            "${start.format(dayMonth)} – ${end.format(full)}"
        } else {
            "${start.format(full)} – ${end.format(full)}"
        }
    }

    /** One Monday-Sunday week of one weekly list (Top 20 / Handicap / Over 1.5). */
    data class ListWeek(
        val weekStart: LocalDate?,
        val correct: Int,
        val wrong: Int,
        /** Recorded picks whose game hasn't been settled yet. */
        val waiting: Int,
        val records: List<PredictionRecord>,
        /** Recorded picks of the week without a result yet (played and awaiting, or still to be played). */
        val pending: List<ListPicksStore.Entry> = emptyList()
    ) {
        val total: Int get() = correct + wrong
        val hitRatePercent: Int get() = if (total == 0) 0 else Math.round(correct * 100.0 / total).toInt()
    }

    /** The settled picks of one weekly list grouped by week (newest first), plus how many are still waiting. */
    fun listWeeks(
        source: String,
        marks: Collection<PredictionRecord>,
        recorded: Collection<ListPicksStore.Entry>,
        marked: Set<String>,
        thisWeek: LocalDate = weekStartOf(LocalDate.now().toString()) ?: LocalDate.now()
    ): List<ListWeek> {
        val recs = marks.filter { it.source == source }.groupBy { weekStartOf(it.date) }
        val pendingBy = recorded.filter { it.source == source && it.id !in marked }.groupBy { weekStartOf(it.date) }
        val waiting = pendingBy.mapValues { it.value.size }
        return (recs.keys + waiting.keys).distinct().map { start ->
            val rs = (recs[start] ?: emptyList()).sortedWith(compareBy({ it.date }, { it.home }))
            ListWeek(
                start, rs.count { it.correct }, rs.count { !it.correct }, waiting[start] ?: 0, rs,
                pendingBy[start].orEmpty().sortedBy { DateUtils.sortKey(it.date, it.time) }
            )
        }.sortedWith(
            // This week first, then the upcoming weeks in date order, then older weeks (most recent first), undated last.
            compareBy<ListWeek> { w ->
                val ws = w.weekStart
                when {
                    ws == null -> 2
                    ws >= thisWeek -> 0
                    else -> 1
                }
            }.thenComparator { x, y ->
                val a = x.weekStart; val b = y.weekStart
                when {
                    a == null || b == null -> 0
                    a >= thisWeek -> a.compareTo(b)
                    else -> b.compareTo(a)
                }
            }
        )
    }

    fun listText(source: String, w: ListWeek): String {
        val sb = StringBuilder()
        sb.append("Priwin · ").append(source).append(" · week ").append(weekLabel(w.weekStart)).append('\n')
        sb.append("Correct: ").append(w.correct).append(" · Wrong: ").append(w.wrong)
        if (w.total > 0) sb.append(" · Hit rate: ").append(w.hitRatePercent).append('%')
        if (w.waiting > 0) sb.append(" · Waiting: ").append(w.waiting)
        sb.append('\n')
        w.records.forEach {
            sb.append(if (it.correct) "  ✓ " else "  ✗ ")
                .append(it.home).append(" v ").append(it.away)
                .append(" (").append(it.leagueName).append("): ").append(it.label).append('\n')
        }
        return sb.toString().trimEnd()
    }

    /** Plain-text report for sharing. */
    fun toText(week: WeekReport): String {
        val sb = StringBuilder()
        sb.append("Priwin · week ").append(weekLabel(week.weekStart)).append('\n')
        sb.append("Marked: ").append(week.total)
            .append(" · Correct: ").append(week.correct)
            .append(" · Wrong: ").append(week.wrong)
        if (week.total > 0) sb.append(" · Hit rate: ").append(week.hitRatePercent).append('%')
        if (week.pending > 0) sb.append("\nStill to mark: ").append(week.pending)
        sb.append('\n')
        if (week.bySource.isNotEmpty()) {
            sb.append("\nBy model\n")
            week.bySource.forEach { sb.append("  ").append(line(it)).append('\n') }
        }
        if (week.byMarket.isNotEmpty()) {
            sb.append("\nBy market\n")
            week.byMarket.forEach { sb.append("  ").append(line(it)).append('\n') }
        }
        if (week.records.isNotEmpty()) {
            sb.append("\nPredictions\n")
            week.records.forEach {
                sb.append(if (it.correct) "  ✓ " else "  ✗ ")
                    .append(it.home).append(" v ").append(it.away)
                    .append(" (").append(it.leagueName).append("): ")
                    .append(it.label).append(" [").append(it.source).append("]\n")
            }
        }
        return sb.toString().trimEnd()
    }

    private fun line(b: Breakdown) = "${b.name}: ${b.correct}/${b.total} (${b.hitRatePercent}%)"
}

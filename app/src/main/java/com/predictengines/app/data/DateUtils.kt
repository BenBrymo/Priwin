package com.predictengines.app.data

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

/** Date helpers for fixture sorting and display. Day-first formats are assumed for dd/MM/yy styles. */
object DateUtils {

    private val formatters = listOf(
        "dd/MM/yyyy", "d/M/yyyy", "dd/MM/yy", "d/M/yy",
        "yyyy-MM-dd", "yyyy/MM/dd",
        "dd-MM-yyyy", "d-M-yyyy",
        "dd.MM.yyyy", "d.M.yyyy", "dd.MM.yy"
    ).map { DateTimeFormatter.ofPattern(it, Locale.ROOT) }

    // Every format that does not fit throws, which is slow; dates repeat a lot, so each text is parsed once.
    private val memo = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<LocalDate>>()

    fun parse(raw: String): LocalDate? {
        val s = raw.trim().take(10)
        if (s.isEmpty()) return null
        memo[s]?.let { return it.orElse(null) }
        val r = parseSlow(s)
        if (memo.size > 20000) memo.clear()
        memo[s] = java.util.Optional.ofNullable(r)
        return r
    }

    private fun parseSlow(s: String): LocalDate? {
        for (f in formatters) {
            try {
                return LocalDate.parse(s, f)
            } catch (e: DateTimeParseException) {
                // try next format
            }
        }
        return null
    }

    private fun minutesOf(time: String): Int? {
        val p = time.trim().split(":")
        if (p.size < 2) return null
        val h = p[0].toIntOrNull() ?: return null
        val m = p[1].take(2).toIntOrNull() ?: return null
        // 00:00 is what a fixtures file gives when it does not know the time: treated as no time (not ended until the day is over)
        if (h == 0 && m == 0) return null
        return h * 60 + m
    }

    /** Roughly how long a match lasts, used to decide when a fixture counts as played. */
    private const val MATCH_MINUTES = 120L

    /**
     * True once a fixture is over: kickoff + ~2h has passed, or, when there's no time, the day has passed.
     * Unparseable dates are never "played".
     */
    fun isPlayed(date: String, time: String, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val d = parse(date) ?: return false
        val m = minutesOf(time) ?: return d.isBefore(now.toLocalDate())
        return d.atTime(m / 60 % 24, m % 60).plusMinutes(MATCH_MINUTES).isBefore(now)
    }

    /** True once the kickoff time has passed (or is within [graceMinutes] of passing). It says nothing about whether the game has finished. */
    fun hasStarted(date: String, time: String, graceMinutes: Long = 0, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val d = parse(date) ?: return false
        val m = minutesOf(time) ?: return d.isBefore(now.toLocalDate())
        return !d.atTime(m / 60 % 24, m % 60).minusMinutes(graceMinutes).isAfter(now)
    }

    /** Sort key: unparseable dates go last, original order is preserved by the stable sort. */
    fun sortKey(date: String, time: String): Long {
        val d = parse(date) ?: return Long.MAX_VALUE
        return d.toEpochDay() * 2000L + (minutesOf(time) ?: 0)
    }

    /** Heading for a group of fixtures, e.g. "Sat, 17 Oct 2026". */
    fun dayLabel(date: String): String {
        val d = parse(date) ?: return if (date.isBlank()) "Date TBC" else date
        return d.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()))
    }

    /** Kickoff label with the year, e.g. "Sat 17 Oct 2026 · 15:00". */
    fun kickoffLabelWithYear(date: String, time: String): String {
        val d = parse(date)
        val day = d?.format(DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault())) ?: date
        return listOf(day, shownTime(time)).filter { it.isNotBlank() }.joinToString(" · ")
    }

    private fun shownTime(time: String) = if (FixtureTimes.unknown(time)) "" else if (time.isNotBlank() && minutesOf(time) == null) "time TBC" else time

    /** Short kickoff label, e.g. "Sat 17 Oct · 15:00". */
    fun kickoffLabel(date: String, time: String): String {
        val d = parse(date)
        val day = d?.format(DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())) ?: date
        return listOf(day, shownTime(time)).filter { it.isNotBlank() }.joinToString(" · ")
    }
}

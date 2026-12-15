package com.predictengines.app.data

import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale

/** How near a kickoff is. [RED] = today (or on now), [ORANGE] = tomorrow, [AMBER] = within 3 days, [GREY] = later. */
enum class Urgency { GREY, AMBER, ORANGE, RED }

data class Countdown(val text: String, val urgency: Urgency, val withinHours: Boolean) {

    companion object {
        private fun kickoff(date: String, time: String): Pair<LocalDate, LocalDateTime?>? {
            val d = DateUtils.parse(date) ?: return null
            val p = time.trim().split(":")
            val h = p.getOrNull(0)?.toIntOrNull()
            val m = p.getOrNull(1)?.take(2)?.toIntOrNull()
            return d to if (h != null && m != null) d.atTime(h % 24, m) else null
        }

        /** The countdown for a fixture, or null when it is already played (no chip) or has no usable date. */
        fun of(date: String, time: String, now: LocalDateTime = LocalDateTime.now()): Countdown? {
            if (DateUtils.isPlayed(date, time, now)) return null
            val (d, at) = kickoff(date, time) ?: return null
            val days = ChronoUnit.DAYS.between(now.toLocalDate(), d)
            val clock = time.trim().take(5)
            return when {
                days <= 0L -> {
                    if (at == null) return Countdown("Today", Urgency.RED, false)
                    val mins = Duration.between(now, at).toMinutes()
                    when {
                        mins <= 0 -> Countdown("Live now", Urgency.RED, true)
                        mins < 60 -> Countdown("In ${mins}m", Urgency.RED, true)
                        mins < 6 * 60 -> Countdown(
                            String.format(Locale.ROOT, "In %dh %02dm", mins / 60, mins % 60), Urgency.RED, mins <= 180
                        )
                        else -> Countdown("Today $clock", Urgency.RED, false)
                    }
                }
                days == 1L -> Countdown(if (clock.isNotBlank()) "Tomorrow $clock" else "Tomorrow", Urgency.ORANGE, false)
                days <= 3L -> Countdown("In $days days", Urgency.AMBER, false)
                else -> Countdown("In $days days", Urgency.GREY, false)
            }
        }

        /** True when any of these (date, time) games kicks off today and isn't played yet. */
        fun anyToday(games: Collection<Pair<String, String>>, now: LocalDateTime = LocalDateTime.now()): Boolean =
            games.any { (d, t) -> of(d, t, now)?.urgency == Urgency.RED }

        /** One line for a week header, e.g. "Next kickoff in 2 days · 3 today"; null when nothing is still to be played. */
        fun summary(games: Collection<Pair<String, String>>, now: LocalDateTime = LocalDateTime.now()): Pair<String, Urgency>? =
            summaryWith(games.map { Triple(it.first, it.second, "") }, now)

        /** Like [summary] but with the kick-off time and the first game(s) named: "Kicking off today 16:00 · Man U v Arsenal, Man City v Leeds". Each triple is (date, time, "Home v Away"). */
        fun summaryWith(games: Collection<Triple<String, String, String>>, now: LocalDateTime = LocalDateTime.now()): Pair<String, Urgency>? {
            val upcoming = games.mapNotNull { (d, t, n) -> of(d, t, now)?.let { c -> listOf(DateUtils.sortKey(d, t), c, d, t, n) } }
            if (upcoming.isEmpty()) return null
            val nextKey = upcoming.minOf { it[0] as Long }
            val firstOnes = upcoming.filter { it[0] as Long == nextKey }
            val next = firstOnes.first()
            val c = next[1] as Countdown
            val clock = (next[3] as String).trim().take(5)
            val today = upcoming.count { (it[1] as Countdown).urgency == Urgency.RED }
            val dow = DateUtils.parse(next[2] as String)?.dayOfWeek?.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()).orEmpty()
            val head = when (c.urgency) {
                Urgency.RED -> "Kicking off today" + if (clock.isNotBlank()) " $clock" else ""
                Urgency.ORANGE -> "Next kickoff: " + c.text.replaceFirstChar { it.lowercase(Locale.ROOT) }
                else -> "Next kickoff: " + c.text.replaceFirstChar { it.lowercase(Locale.ROOT) } + if (clock.isNotBlank()) " ($dow $clock)" else ""
            }
            val names = firstOnes.map { it[4] as String }.filter { it.isNotBlank() }
            val namesText = if (names.isEmpty()) "" else " · " + names.take(3).joinToString(", ") + if (names.size > 3) " +${names.size - 3} more" else ""
            val tail = if (today > 0 && c.urgency == Urgency.RED) " · $today today" else ""
            return (head + namesText + tail) to c.urgency
        }
    }
}

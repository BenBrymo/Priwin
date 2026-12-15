package com.predictengines.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/** Upcoming games across every league, read straight from each league's fixtures file. */
object FixtureOverview {

    /** Set by the view model. */
    var fixtures: (League) -> List<Fixture> = { emptyList() }

    data class Game(val leagueId: String, val league: String, val day: LocalDate, val time: String, val home: String, val away: String) {
        val sortKey: Long get() = DateUtils.sortKey(day.toString(), time)
        val clock: String get() = time.trim().take(5)
    }

    fun upcoming(leagues: List<League>, now: LocalDateTime = LocalDateTime.now()): List<Game> =
        leagues.flatMap { l ->
            try {
                fixtures(l).mapNotNull { f ->
                    val d = DateUtils.parse(f.date) ?: return@mapNotNull null
                    if (f.homeGoals != null || DateUtils.isPlayed(f.date, f.time, now)) null
                    else Game(l.id, l.name, d, f.time, f.homeTeam, f.awayTeam)
                }
            } catch (e: Exception) { emptyList() }
        }

    /** Each league's first game still to be played, earliest first. */
    fun firstPerLeague(games: List<Game>): List<Game> =
        games.groupBy { it.leagueId }.values.mapNotNull { g -> g.minByOrNull { it.sortKey } }.sortedBy { it.sortKey }

    /** Today to Thursday on Monday to Thursday; the coming Monday to Thursday on Friday to Sunday. */
    fun weekWindow(today: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> {
        val start = if (today.dayOfWeek.value >= DayOfWeek.FRIDAY.value) today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)) else today
        return start to start.with(TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY))
    }
}

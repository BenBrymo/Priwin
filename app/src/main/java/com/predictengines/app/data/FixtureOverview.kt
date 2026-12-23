package com.predictengines.app.data

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.TemporalAdjusters

/** Upcoming games across every league, read straight from each league's fixtures file. */
object FixtureOverview {

    /** Set by the view model. */
    var fixtures: (League) -> List<Fixture> = { emptyList() }
    /** Changes when a league's fixtures file changes; lets each league be read only once. */
    var stamp: (League) -> String = { "" }
    private val cache = HashMap<String, Pair<String, List<Game>>>()

    data class Game(val leagueId: String, val league: String, val day: LocalDate, val time: String, val home: String, val away: String) {
        val sortKey: Long get() = DateUtils.sortKey(day.toString(), time)
        val clock: String get() = time.trim().take(5)
    }

    @Synchronized
    private fun gamesOf(l: League): List<Game> {
        val st = try { stamp(l) } catch (e: Exception) { "" }
        cache[l.id]?.let { if (it.first == st) return it.second }
        val list = read(l)
        cache[l.id] = st to list
        return list
    }

    private fun read(l: League): List<Game> = try {
        fixtures(l).mapNotNull { f ->
            val d = DateUtils.parse(f.date) ?: return@mapNotNull null
            if (f.homeGoals != null) null else Game(l.id, l.name, d, f.time, f.homeTeam, f.awayTeam)
        }
    } catch (e: Exception) { emptyList() }

    /**
     * The games still to be played on exactly [days] calendar dates, starting today, each game once, in kick-off order.
     */
    fun window(games: List<Game>, now: LocalDateTime, days: Long): List<Game> {
        val first = now.toLocalDate()
        val last = first.plusDays(days - 1)
        return games
            .filter { it.day >= first && it.day <= last && !DateUtils.isPlayed(it.day.toString(), it.time, now) }
            .distinctBy { "${it.leagueId}|${it.day}|${it.home}|${it.away}" }
            .sortedBy { it.sortKey }
    }

    fun upcoming(leagues: List<League>, now: LocalDateTime = LocalDateTime.now()): List<Game> =
        leagues.flatMap { l -> gamesOf(l).filter { !DateUtils.isPlayed(it.day.toString(), it.time, now) } }

    /**
     * Like [upcoming], but reads every league's file now: it neither uses nor changes what was read before. A refresh can
     * change dates and times without changing a fixtures file, and a read that started earlier must leave nothing behind.
     */
    fun readUpcoming(leagues: List<League>, now: LocalDateTime = LocalDateTime.now()): List<Game> =
        leagues.flatMap { l -> read(l).filter { !DateUtils.isPlayed(it.day.toString(), it.time, now) } }

    /** Each league's first game still to be played, earliest first. */
    fun firstPerLeague(games: List<Game>): List<Game> =
        games.groupBy { it.leagueId }.values.mapNotNull { g -> g.minByOrNull { it.sortKey } }.sortedBy { it.sortKey }

    /** Today to Thursday on Monday to Thursday; the coming Monday to Thursday on Friday to Sunday. */
    fun weekWindow(today: LocalDate = LocalDate.now()): Pair<LocalDate, LocalDate> {
        val start = if (today.dayOfWeek.value >= DayOfWeek.FRIDAY.value) today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)) else today
        return start to start.with(TemporalAdjusters.nextOrSame(DayOfWeek.THURSDAY))
    }
}

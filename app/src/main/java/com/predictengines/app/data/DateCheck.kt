package com.predictengines.app.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Compares a league's fixtures file with its matches file and lists the games where they disagree.
 * (The matches file's kick-off time is not kept by the app, so only dates are compared.)
 */
object DateCheck {
    const val DATE = 0      // same game in both files, on different dates
    const val NO_RESULT = 2 // fixture date has passed but the matches file has no such game
    const val DOUBLE = 3    // the same two teams twice in one fixtures file

    class Item(
        val leagueId: String, val leagueName: String, val kind: Int,
        val shownDate: String, val shownTime: String, val home: String, val away: String,
        val mHome: String, val mAway: String, val fileDate: String
    ) {
        val id = "$leagueId|$shownDate|$home|$away|$kind"
        val week: String = runCatching { EarlyPack.weekId(LocalDate.parse(shownDate)) }.getOrDefault("Date unknown")
    }

    /** Set by the view model. */
    var fix: ((List<Item>) -> Unit)? = null
    var scanNow: (() -> Unit)? = null

    private fun kept(): Set<String> = SlipLayout.load("flex_dckeep").orEmpty().split('\n').filter { it.isNotBlank() }.toSet()

    fun keep(items: List<Item>) {
        val all = kept().toMutableSet()
        items.forEach { all += it.id }
        SlipLayout.save("flex_dckeep", all.joinToString("\n"))
    }

    fun scan(league: League, fixtures: List<FixtureItem>, matches: List<Match>, postponed: Set<String>): List<Item> {
        if (fixtures.isEmpty() || matches.isEmpty()) return emptyList()
        val exact = HashSet<String>()
        val byPair = HashMap<String, MutableList<Match>>()
        for (m in matches) { exact += scoreKey(m.date, m.homeTeam, m.awayTeam); byPair.getOrPut(m.homeTeam + "|" + m.awayTeam) { ArrayList() } += m }
        val out = ArrayList<Item>()
        for (fx in fixtures) {
            val h = fx.home; val a = fx.away
            val f = fx.fixture
            if (h == null || a == null || f.date.isBlank()) continue
            if (scoreKey(f.date, h, a) in exact) continue
            val fd = DateUtils.parse(f.date)
            val near = if (fd == null) null else byPair["$h|$a"].orEmpty().mapNotNull { m ->
                val md = DateUtils.parse(m.date) ?: return@mapNotNull null
                val d = Math.abs(ChronoUnit.DAYS.between(md, fd))
                if (d <= 3) m to d else null
            }.minByOrNull { it.second }?.first
            if (near != null) out += Item(league.id, league.name, DATE, f.date, f.time, f.homeTeam, f.awayTeam, h, a, near.date)
            else if (DateUtils.isPlayed(f.date, f.time) && fixtureKey(league.id, f.date, h, a) !in postponed)
                out += Item(league.id, league.name, NO_RESULT, f.date, f.time, f.homeTeam, f.awayTeam, h, a, "")
        }
        fixtures.groupBy { it.fixture.homeTeam + "|" + it.fixture.awayTeam }.values.filter { it.size > 1 }.forEach { list ->
            list.forEach { fx -> out += Item(league.id, league.name, DOUBLE, fx.fixture.date, fx.fixture.time, fx.fixture.homeTeam, fx.fixture.awayTeam, fx.home ?: fx.fixture.homeTeam, fx.away ?: fx.fixture.awayTeam, "") }
        }
        val k = kept()
        return out.filter { it.id !in k }
    }
}

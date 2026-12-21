package com.predictengines.app.engine

import com.predictengines.app.data.ConsensusPick
import com.predictengines.app.data.ConsensusVote
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.KryptoMode
import com.predictengines.app.data.Kryptonites
import com.predictengines.app.data.FixtureItem
import com.predictengines.app.data.League
import com.predictengines.app.data.ReportBuilder
import com.predictengines.app.data.TopPick
import java.time.LocalDateTime

/**
 * Ranks the strongest consensus picks across every league's upcoming fixtures.
 * Each fixture contributes at most its single best pick, so the list is spread over many games
 * instead of five markets of the same match; played fixtures and fixtures that can't be predicted are skipped.
 */
object TopPicksEngine {

    const val DEFAULT_LIMIT = 20

    /** The best pick of each upcoming, predictable fixture of one league. */
    fun candidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now(), banned: Set<String> = emptySet()): List<TopPick> =
        items.mapNotNull { fx ->
            val home = fx.home ?: return@mapNotNull null
            val away = fx.away ?: return@mapNotNull null
            if (DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now)) return@mapNotNull null
            val best = fx.summary?.consensus?.picks?.filter { !com.predictengines.app.data.CaptainPlanet.isBanned(it.key, it.group, banned, league.id) }?.maxByOrNull { it.strength } ?: return@mapNotNull null
            TopPick(
                leagueId = league.id, leagueName = league.name,
                date = fx.fixture.date, time = fx.fixture.time,
                homeDisplay = fx.fixture.homeTeam, awayDisplay = fx.fixture.awayTeam,
                home = home, away = away, pick = best,
                flags = fx.summary?.flags.orEmpty()
            )
        }

    private fun upcoming(league: League, items: List<FixtureItem>, now: LocalDateTime, make: (FixtureItem) -> ConsensusPick?): List<TopPick> =
        items.mapNotNull { fx ->
            val home = fx.home ?: return@mapNotNull null
            val away = fx.away ?: return@mapNotNull null
            if (DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now)) return@mapNotNull null
            val pick = make(fx) ?: return@mapNotNull null
            TopPick(
                leagueId = league.id, leagueName = league.name,
                date = fx.fixture.date, time = fx.fixture.time,
                homeDisplay = fx.fixture.homeTeam, awayDisplay = fx.fixture.awayTeam,
                home = home, away = away, pick = pick,
                flags = fx.summary?.flags.orEmpty()
            )
        }

    /** The Loki picks (see [Lokis]) of each upcoming fixture of one league; a game can have several. */
    fun lokiCandidates(
        league: League, items: List<FixtureItem>, matches: List<com.predictengines.app.data.Match>,
        now: LocalDateTime = LocalDateTime.now()
    ): List<TopPick> =
        items.flatMap { fx ->
            val home = fx.home ?: return@flatMap emptyList()
            val away = fx.away ?: return@flatMap emptyList()
            if (DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now)) return@flatMap emptyList()
            val flags = fx.summary?.flags.orEmpty()
            com.predictengines.app.data.Lokis.forFixture(home, away, fx.fixture.date, matches, flags).map { lp ->
                TopPick(
                    leagueId = league.id, leagueName = league.name,
                    date = fx.fixture.date, time = fx.fixture.time,
                    homeDisplay = fx.fixture.homeTeam, awayDisplay = fx.fixture.awayTeam,
                    home = home, away = away,
                    pick = ConsensusPick(
                        key = lp.key, label = lp.label, group = lp.group,
                        backers = lp.lokis.map { ConsensusVote(it, lp.strength) },
                        against = emptyList(), abstain = emptyList(), modelCount = lp.lokis.size, strength = lp.strength
                    ),
                    flags = flags
                )
            }
        }

    /** Brymo's "+2 Handicap Likely" pick (at most one per game), ranked by Brymo's confidence. */
    fun handicapCandidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val h = fx.summary?.handicap ?: return@upcoming null
            ConsensusPick(
                key = "B:${h.label}", label = h.label, group = "Handicap / other",
                backers = listOf(ConsensusVote("Brymo", h.confidencePercent)),
                against = emptyList(), abstain = emptyList(), modelCount = 3, strength = h.confidencePercent
            )
        }

    /** "Over 1.5 goals" where Poisson and/or Stats back it. Two backers rank above one; then average confidence. */
    fun over15Candidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val votes = fx.summary?.over15?.takeIf { it.isNotEmpty() } ?: return@upcoming null
            val avg = votes.map { it.confidence }.average()
            ConsensusPick(
                key = "O1.5", label = "Over 1.5 goals", group = "Over/Under",
                backers = votes, against = emptyList(), abstain = emptyList(), modelCount = 3,
                strength = avg + 100.0 * (votes.size - 1) // only used for ordering: more backers first
            )
        }

    /** Brymo's goals line lists: "Over 2.5 goals" and "Under 2.5 goals" (one line per game, see BrymoEngine.goalLine). */
    fun over25Candidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val votes = fx.summary?.over25?.takeIf { it.isNotEmpty() } ?: return@upcoming null
            ConsensusPick(key = "O2.5", label = "Over 2.5 goals", group = "Over/Under", backers = votes, against = emptyList(), abstain = emptyList(), modelCount = 3, strength = votes.map { it.confidence }.average())
        }

    /** GG: both teams GG-prone (see BrymoEngine.gg). */
    fun ggCandidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val votes = fx.summary?.gg?.takeIf { it.isNotEmpty() } ?: return@upcoming null
            ConsensusPick(key = "BTTS_Y", label = "GG (both teams score)", group = "BTTS", backers = votes, against = emptyList(), abstain = emptyList(), modelCount = 3, strength = votes.map { it.confidence }.average())
        }

    fun under25Candidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val votes = fx.summary?.under25?.takeIf { it.isNotEmpty() } ?: return@upcoming null
            ConsensusPick(key = "U2.5", label = "Under 2.5 goals", group = "Over/Under", backers = votes, against = emptyList(), abstain = emptyList(), modelCount = 3, strength = votes.map { it.confidence }.average())
        }

    /** "Under 3.5 goals" where Poisson and/or Stats give it 75%+. Two backers rank above one; then average confidence. */
    fun under35Candidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val votes = fx.summary?.under35?.takeIf { it.isNotEmpty() } ?: return@upcoming null
            val avg = votes.map { it.confidence }.average()
            ConsensusPick(
                key = "U3.5", label = "Under 3.5 goals", group = "Over/Under",
                backers = votes, against = emptyList(), abstain = emptyList(), modelCount = 3,
                strength = avg + 100.0 * (votes.size - 1)
            )
        }

    /**
     * Everything a game could be picked for, for the Trends list: its consensus picks, Over 1.5 where backed, and its best
     * corner line. The Trends list keeps the ones that fall in a league-and-market spot the data backs.
     */
    fun trendCandidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> {
        val out = ArrayList<TopPick>()
        val seen = HashSet<String>()
        fun add(tp: TopPick) { if (seen.add("${tp.date}|${tp.home}|${tp.away}|${tp.pick.key}")) out.add(tp) }
        items.forEach { fx ->
            val home = fx.home ?: return@forEach
            val away = fx.away ?: return@forEach
            if (DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now)) return@forEach
            fx.summary?.consensus?.picks?.forEach { p ->
                add(TopPick(league.id, league.name, fx.fixture.date, fx.fixture.time, fx.fixture.homeTeam, fx.fixture.awayTeam, home, away, p, fx.summary?.flags.orEmpty()))
            }
        }
        over15Candidates(league, items, now).forEach { add(it) }
        under35Candidates(league, items, now).forEach { add(it) }
        over25Candidates(league, items, now).forEach { add(it) }
        under25Candidates(league, items, now).forEach { add(it) }
        ggCandidates(league, items, now).forEach { add(it) }
        return out
    }

    /** The best corner line (Poisson and/or Stats) of each upcoming game. Two backers rank above one; then average confidence. */
    fun cornerCandidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val cp = fx.summary?.corner ?: return@upcoming null
            val avg = cp.votes.map { it.confidence }.average()
            ConsensusPick(
                key = cp.key, label = cp.label, group = com.predictengines.app.engine.ConsensusEngine.category(cp.key),
                backers = cp.votes, against = emptyList(), abstain = emptyList(), modelCount = 3,
                strength = avg + 100.0 * (cp.votes.size - 1)
            )
        }

    /** One of the lifted corner lists ([team] true: Corners Over; false: Korners, the venue-trend model). */
    fun cornerLineCandidates(league: League, items: List<FixtureItem>, team: Boolean, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val cp = (if (team) fx.summary?.cornerTeam else fx.summary?.cornerTotal) ?: return@upcoming null
            val avg = cp.votes.map { it.confidence }.average()
            ConsensusPick(
                key = cp.key, label = cp.label, group = com.predictengines.app.engine.ConsensusEngine.category(cp.key),
                backers = cp.votes, against = emptyList(), abstain = emptyList(), modelCount = 3,
                strength = avg + 100.0 * (cp.votes.size - 1),
                trends = if (team) emptyList() else fx.summary?.kornerTrends.orEmpty()
            )
        }

    /** The Cards (points = false) and Booking points (points = true) lists: each game's best card-trend selection, with all its lines. */
    fun cardLineCandidates(league: League, items: List<FixtureItem>, points: Boolean, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val cp = (if (points) fx.summary?.bookPick else fx.summary?.cardPick) ?: return@upcoming null
            val avg = cp.votes.map { it.confidence }.average()
            ConsensusPick(
                key = cp.key, label = cp.label, group = com.predictengines.app.engine.ConsensusEngine.category(cp.key),
                backers = cp.votes, against = emptyList(), abstain = emptyList(), modelCount = 3,
                strength = avg + 100.0 * (cp.votes.size - 1),
                trends = (if (points) fx.summary?.bookTrends else fx.summary?.cardTrends).orEmpty()
            )
        }

    /** The "team scores 1-3 goals" list: each upcoming game's likelier side, when it cleared the cut-off. */
    fun teamGoalsCandidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val sm = fx.summary
            val key = sm?.tgKey ?: return@upcoming null
            val p = sm.tgPct ?: return@upcoming null
            val side = if (key == TeamGoalsEngine.KEY_HOME) fx.fixture.homeTeam else fx.fixture.awayTeam
            ConsensusPick(
                key = key, label = "$side to score 1-3 goals", group = TeamGoalsEngine.GROUP,
                backers = listOf(ConsensusVote("Brymo", p)), against = emptyList(), abstain = emptyList(), modelCount = 3, strength = p
            )
        }

    /** The "Win or Draw" list: each upcoming game's likelier side (home win or draw, or away win or draw), when Brymo's share cleared the bar. */
    fun winDrawCandidates(league: League, items: List<FixtureItem>, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val sm = fx.summary
            val key = sm?.wdKey ?: return@upcoming null
            val p = sm.wdPct ?: return@upcoming null
            val side = if (key == "1X") fx.fixture.homeTeam else fx.fixture.awayTeam
            ConsensusPick(
                key = key, label = "$side to win or draw", group = "Double chance",
                backers = listOf(ConsensusVote("Brymo", p)), against = emptyList(), abstain = emptyList(), modelCount = 3, strength = p
            )
        }

    /** One of the two first-half lists: every upcoming game whose chance of [key] (1H Under 1.5 / 2.5) cleared the cut-off. */
    fun firstHalfCandidates(league: League, items: List<FixtureItem>, key: String, now: LocalDateTime = LocalDateTime.now()): List<TopPick> =
        upcoming(league, items, now) { fx ->
            val sm = fx.summary
            val p = when (key) {
                com.predictengines.app.engine.FirstHalfEngine.KEY_U15 -> sm?.h1u15
                com.predictengines.app.engine.FirstHalfEngine.KEY_U25 -> sm?.h1u25
                com.predictengines.app.engine.FirstHalfEngine.KEY_O05 -> sm?.h1o05
                else -> sm?.h2o05
            } ?: return@upcoming null
            ConsensusPick(
                key = key, label = com.predictengines.app.engine.ConsensusEngine.label(key, "", ""),
                group = com.predictengines.app.engine.ConsensusEngine.category(key),
                backers = listOf(ConsensusVote(if (key == com.predictengines.app.engine.FirstHalfEngine.KEY_U25) "Brymo" else com.predictengines.app.engine.FirstHalfEngine.MODEL, p)),
                against = emptyList(), abstain = emptyList(), modelCount = 3, strength = p
            )
        }

    /**
     * Adds the picks whose games are already played to a ranked list of upcoming picks. Played picks keep their
     * week; each week then shows its played picks plus as many upcoming ones as fit in [limit], strongest first.
     */
    fun withPlayed(
        upcoming: List<TopPick>, played: List<TopPick>, limit: Int = DEFAULT_LIMIT,
        modes: Map<String, KryptoMode> = emptyMap(), keep: (TopPick) -> Boolean = { false }
    ): List<TopPick> {
        val strongestFirst = compareBy<TopPick> { Kryptonites.effect(it.flags, modes, it.pick.group, it.leagueId) == KryptoMode.BOTTOM }
            .thenByDescending { it.pick.strength }
            .thenByDescending { it.pick.backers.size }
            .thenBy { DateUtils.sortKey(it.date, it.time) }
        val up = upcoming.groupBy { ReportBuilder.weekStartOf(it.date) }
        val pl = played.groupBy { ReportBuilder.weekStartOf(it.date) }
        return (up.keys + pl.keys).distinct()
            .sortedBy { it?.toEpochDay() ?: Long.MAX_VALUE }
            .flatMap { week ->
                val past = pl[week].orEmpty()
                val room = (limit - past.size).coerceAtLeast(0)
                val sortedUp = oneGamePerTeam(up[week].orEmpty(), past).sortedWith(strongestFirst)
                val ahead = sortedUp.take(room) + sortedUp.drop(room).filter(keep)
                (past + ahead).sortedWith(strongestFirst)
            }
    }

    /**
     * Picks the Kryptonite switches kept off the list: those on the list as it would be with every switch on Warn only,
     * but not on the list as shown. They are written down (and judged later) so the reports can say if holding them back paid.
     */
    fun heldBack(all: List<TopPick>, shown: List<TopPick>, limit: Int = DEFAULT_LIMIT): List<TopPick> {
        fun id(t: TopPick) = "${t.leagueId}|${t.date}|${t.home}|${t.away}|${t.pick.key}"
        val shownIds = shown.mapTo(HashSet()) { id(it) }
        return rank(all, limit, emptyMap()).filter { id(it) !in shownIds && Kryptonites.relevant(it.flags, it.pick.group).isNotEmpty() }
    }

    /**
     * The [limit] strongest picks of EACH Monday-Sunday week, across all leagues. Weeks run earliest first;
     * inside a week the strongest comes first (more backers, then earlier kickoff, break ties).
     */
    /**
     * One game per team in a week: a team's later game in the same week is left out. [fixed] are games already played
     * (they stay in the list and use up their teams first). Picks of the same game stay together (Loki can have several).
     */
    fun oneGamePerTeam(week: List<TopPick>, fixed: List<TopPick> = emptyList()): List<TopPick> {
        val used = HashSet<String>()
        for (f in fixed) { used += f.leagueId + "|" + f.home; used += f.leagueId + "|" + f.away }
        val okGames = HashSet<String>()
        val badGames = HashSet<String>()
        for (f in fixed) okGames += "${f.leagueId}|${f.date}|${f.home}|${f.away}"
        for (p in week.sortedBy { DateUtils.sortKey(it.date, it.time) }) {
            val g = "${p.leagueId}|${p.date}|${p.home}|${p.away}"
            if (g in okGames || g in badGames) continue
            val h = p.leagueId + "|" + p.home; val a = p.leagueId + "|" + p.away
            if (h in used || a in used) badGames += g else { used += h; used += a; okGames += g }
        }
        return week.filter { "${it.leagueId}|${it.date}|${it.home}|${it.away}" !in badGames }
    }

    fun rank(all: List<TopPick>, limit: Int = DEFAULT_LIMIT, modes: Map<String, KryptoMode> = emptyMap(), keep: (TopPick) -> Boolean = { false }): List<TopPick> {
        val strongestFirst = compareBy<TopPick> { Kryptonites.effect(it.flags, modes, it.pick.group, it.leagueId) == KryptoMode.BOTTOM }
            .thenByDescending { it.pick.strength }
            .thenByDescending { it.pick.backers.size }
            .thenBy { DateUtils.sortKey(it.date, it.time) }
        return all.filter { Kryptonites.effect(it.flags, modes, it.pick.group, it.leagueId) != KryptoMode.HIDE }.groupBy { ReportBuilder.weekStartOf(it.date) }
            .entries.sortedBy { it.key?.toEpochDay() ?: Long.MAX_VALUE }
            .flatMap { (_, weekPicks) ->
                val picks = oneGamePerTeam(weekPicks)
                // picks of a league above 80% in that list's Report stay in even past the limit
                val sorted = picks.sortedWith(strongestFirst)
                sorted.take(limit) + sorted.drop(limit).filter(keep)
            }
    }
}

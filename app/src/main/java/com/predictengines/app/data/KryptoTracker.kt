package com.predictengines.app.data

/** Data for the Kryptonite tracker: the flagged games with the model's pick and how the game ended. */
object KryptoTracker {
    /** Set by the view model: a league's scores, mute / bring back one team's tag, and switch a rule on / off for one league. */
    var scores: ((String) -> List<Match>)? = null
    var mute: ((String, String, Boolean) -> Unit)? = null
    var leagueRule: ((String, String, Boolean) -> Unit)? = null

    class Game(
        val leagueId: String, val leagueName: String, val date: String,
        val home: String, val away: String, val homeShown: String, val awayShown: String,
        /** Rules that flagged the game; empty = nothing was flagged. */
        val rules: List<String>,
        /** "rule|team" pairs; null = flagged before teams were recorded. */
        val teams: List<String>?,
        val recorded: Boolean,
        val pick: String, val right: Boolean?,
        val homeGoals: Int?, val awayGoals: Int?
    ) {
        fun involves(team: String) = team == home || team == away || team == homeShown || team == awayShown
        fun flaggedTeam(team: String) = teams?.any { it.substringAfter('|') == team } == true
        fun rulesOf(team: String) = teams.orEmpty().filter { it.substringAfter('|') == team }.map { it.substringBefore('|') }.distinct()
        /** The team's own result: "W", "D", "L" or null while unplayed. */
        fun resultOf(team: String): String? {
            val h = homeGoals ?: return null; val a = awayGoals ?: return null
            val mine = if (team == home || team == homeShown) h to a else a to h
            return if (mine.first > mine.second) "W" else if (mine.first == mine.second) "D" else "L"
        }
    }

    /** [all] true = every game with a pick (flagged or not); false = only games whose flags were recorded. */
    fun build(entries: Collection<ListPicksStore.Entry>, marks: Map<String, PredictionRecord>, all: Boolean = false): List<Game> {
        val byGame = entries.filter { !it.source.endsWith(ListChoices.MODEL) && (all || it.krypto != null) }
            .groupBy { "${it.leagueId}|${it.date}|${it.home}|${it.away}" }
        val cache = HashMap<String, Map<String, Match>>()
        return byGame.values.map { list ->
            val e = list.maxByOrNull { it.strength } ?: list.first()
            val scoreMap = cache.getOrPut(e.leagueId) {
                (scores?.invoke(e.leagueId) ?: emptyList()).associateBy { "${it.date}|${it.homeTeam}|${it.awayTeam}" }
            }
            val m = scoreMap["${e.date}|${e.home}|${e.away}"]
            Game(
                e.leagueId, e.leagueName, e.date, e.home, e.away, e.homeDisplay.ifBlank { e.home }, e.awayDisplay.ifBlank { e.away },
                e.krypto.orEmpty(), e.kryptoTeams, e.krypto != null, e.label.substringBefore(" · "),
                marks[e.id]?.correct, m?.homeGoals, m?.awayGoals
            )
        }.sortedByDescending { it.date }
    }

    fun ruleName(id: String): String = Kryptonites.RULES.firstOrNull { it.id == id }?.name ?: id

    /** (right, settled) over [games]. */
    fun record(games: List<Game>): Pair<Int, Int> {
        val settled = games.filter { it.right != null }
        return settled.count { it.right == true } to settled.size
    }

    fun percent(r: Pair<Int, Int>): String = if (r.second == 0) "–" else "${Math.round(r.first * 100.0 / r.second)}%"

    /** The day the Kryptonite feature came into the app: every team is measured before and since this day. */
    const val START = "2026-10-31"
    const val MIN_AFTER = 5
    const val BEFORE_GAMES = 10
    /** A team that changed by less than this many points a game, or got better, is not hurt by its tag. */
    const val WORSE_BY = 0.4

    /** How one flagged team did before it was flagged and since: points a game and the model's picks. */
    class Fare(
        val leagueId: String, val leagueName: String, val team: String, val rules: List<String>, val flagDate: String,
        val beforeGames: Int, val afterGames: Int, val beforePpg: Double, val afterPpg: Double,
        val beforePicks: Pair<Int, Int>, val afterPicks: Pair<Int, Int>
    ) {
        val enough get() = afterGames >= MIN_AFTER && beforeGames >= MIN_AFTER
        /** The tag shows no harm: the team did not get clearly worse after it was flagged. */
        val noEffect get() = enough && afterPpg - beforePpg > -WORSE_BY
    }

    /**
     * For every flagged team: the day the feature started ([START]), then its last [BEFORE_GAMES] games before that day
     * against all its games since (up to now), in points a game (win 3, draw 1) and in the model's picks right.
     * [flagged] = games with recorded flags, [everything] = every game with a pick. Needs [scores].
     */
    fun fares(flagged: List<Game>, everything: List<Game>, muted: Set<String>): List<Fare> {
        val matchCache = HashMap<String, List<Match>>()
        fun matches(id: String) = matchCache.getOrPut(id) { (scores?.invoke(id) ?: emptyList()).sortedBy { it.date } }
        val pairs = flagged.filter { it.teams != null }.flatMap { g -> g.teams.orEmpty().map { Triple(g.leagueId, it.substringAfter('|'), g) } }
            .groupBy { it.first to it.second }
        return pairs.mapNotNull { (key, list) ->
            val (leagueId, team) = key
            val games = list.map { it.third }
            val rules = games.flatMap { it.rulesOf(team) }.distinct().filter { "$it|$team" !in muted }
            if (rules.isEmpty()) return@mapNotNull null
            val flagDate = START
            val mine = matches(leagueId).filter { it.homeTeam == team || it.awayTeam == team }
            fun pts(m: Match): Int {
                val a = if (m.homeTeam == team) m.homeGoals - m.awayGoals else m.awayGoals - m.homeGoals
                return if (a > 0) 3 else if (a == 0) 1 else 0
            }
            val before = mine.filter { it.date < flagDate }.takeLast(BEFORE_GAMES)
            val after = mine.filter { it.date >= flagDate }
            val picks = everything.filter { it.leagueId == leagueId && it.involves(team) }
            Fare(
                leagueId, games.first().leagueName, team, rules, flagDate,
                before.size, after.size,
                if (before.isEmpty()) 0.0 else before.sumOf { pts(it) } / before.size.toDouble(),
                if (after.isEmpty()) 0.0 else after.sumOf { pts(it) } / after.size.toDouble(),
                record(picks.filter { it.date < flagDate }), record(picks.filter { it.date >= flagDate })
            )
        }.sortedBy { it.afterPpg - it.beforePpg }.sortedByDescending { it.enough }
    }
}

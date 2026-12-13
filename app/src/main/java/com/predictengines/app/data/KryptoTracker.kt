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

    fun build(entries: Collection<ListPicksStore.Entry>, marks: Map<String, PredictionRecord>): List<Game> {
        val byGame = entries.filter { !it.source.endsWith(ListChoices.MODEL) && it.krypto != null }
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
                e.krypto.orEmpty(), e.kryptoTeams, true, e.label.substringBefore(" · "),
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
}

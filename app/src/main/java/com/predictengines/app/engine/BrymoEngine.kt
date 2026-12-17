package com.predictengines.app.engine

import com.predictengines.app.data.BrymoResult
import com.predictengines.app.data.Match
import com.predictengines.app.data.Prediction
import kotlin.math.max

/**
 * Tag-based heuristic engine, ported from the original "Brymo's Model" desktop tool
 * (analyzeTeam + predictMatch). Each team is tagged from its historical record
 * (Wins/Draws/Losses/Balanced, scoring tendencies, BTTS, +2 handicap), and matchups
 * between tag combinations are translated into labeled, confidence-scored predictions.
 */
object BrymoEngine {

    private data class TeamTags(
        val teamName: String,
        val tags: MutableList<String> = mutableListOf(),
        val confidence: MutableMap<String, Double> = mutableMapOf()
    )

    private fun analyzeTeam(team: String, matches: List<Match>): TeamTags {
        val relevant = matches.filter { it.homeTeam == team || it.awayTeam == team }
        val tags = TeamTags(team)
        val totalMatches = relevant.size.toDouble().coerceAtLeast(1.0)
        val goals = relevant.map {
            if (it.homeTeam == team) it.homeGoals + it.awayGoals else it.awayGoals + it.homeGoals
        }

        var wins = 0
        var draws = 0
        var losses = 0

        for (m in relevant) {
            val (scored, conceded) =
                if (m.homeTeam == team) m.homeGoals to m.awayGoals else m.awayGoals to m.homeGoals
            when {
                scored > conceded -> wins++
                scored == conceded -> draws++
                else -> losses++
            }
        }

        val winRate = wins / totalMatches
        val drawRate = draws / totalMatches
        val lossRate = losses / totalMatches

        when {
            winRate > 0.5 -> {
                tags.tags.add("Wins"); tags.confidence["Wins"] = winRate * 100
            }
            drawRate > 0.5 -> {
                tags.tags.add("Draws"); tags.confidence["Draws"] = drawRate * 100
            }
            lossRate > 0.5 -> {
                tags.tags.add("Losses"); tags.confidence["Losses"] = lossRate * 100
            }
            else -> {
                tags.tags.add("Balanced")
                tags.confidence["Balanced"] = maxOf(winRate, drawRate, lossRate) * 100
            }
        }

        val over25 = goals.count { it >= 3 }
        val under35 = goals.count { it < 3 }
        val over15 = goals.count { it > 1 }

        if (over25 > 0) tags.tags.add("Over 2.5").also { tags.confidence["Over 2.5"] = (over25 / totalMatches) * 100 }
        if (under35 > 0) tags.tags.add("Under 3.5").also { tags.confidence["Under 3.5"] = (under35 / totalMatches) * 100 }
        if (over15 > 0) tags.tags.add("Over 1.5").also { tags.confidence["Over 1.5"] = (over15 / totalMatches) * 100 }

        val avgGoals = if (goals.isNotEmpty()) goals.average() else 0.0
        if (avgGoals >= 3.0) {
            tags.tags.add("High Scoring")
            tags.confidence["High Scoring"] = (over25 / totalMatches) * 100
        } else {
            tags.tags.add("Low Scoring")
            tags.confidence["Low Scoring"] = (under35 / totalMatches) * 100
        }

        val handicapWin = relevant.count {
            val scored = if (it.homeTeam == team) it.homeGoals else it.awayGoals
            val conceded = if (it.homeTeam == team) it.awayGoals else it.homeGoals
            scored + 2 > conceded
        }
        if (handicapWin > 0) {
            tags.tags.add("+2 Handicap Wins")
            tags.confidence["+2 Handicap Wins"] = (handicapWin / totalMatches) * 100
        }

        val bttsYes = relevant.count { it.homeGoals > 0 && it.awayGoals > 0 }
        val bttsNo = relevant.count { it.homeGoals == 0 || it.awayGoals == 0 }
        if (bttsYes > 0) {
            tags.tags.add("BTTS Yes")
            tags.confidence["BTTS Yes"] = (bttsYes / totalMatches) * 100
        }
        if (bttsNo > 0) {
            tags.tags.add("BTTS No")
            tags.confidence["BTTS No"] = (bttsNo / totalMatches) * 100
        }

        return tags
    }

    private fun predictMatch(home: TeamTags, away: TeamTags, homeTeam: String, awayTeam: String): BrymoResult {
        val predictions = mutableMapOf<String, Double>()

        when {
            "Wins" in home.tags && ("Losses" in away.tags || "Balanced" in away.tags) ->
                predictions["$homeTeam Win"] = home.confidence["Wins"] ?: 0.0

            "Wins" in away.tags && ("Losses" in home.tags || "Balanced" in home.tags) ->
                predictions["$awayTeam Win"] = away.confidence["Wins"] ?: 0.0

            "Draws" in home.tags && "Draws" in away.tags ->
                predictions["Draw Likely"] = ((home.confidence["Draws"] ?: 0.0) + (away.confidence["Draws"] ?: 0.0)) / 2

            "Balanced" in home.tags && "Balanced" in away.tags ->
                predictions["Too Close to Call"] = maxOf(
                    home.confidence["Balanced"] ?: 0.0,
                    away.confidence["Balanced"] ?: 0.0
                )

            "Balanced" in home.tags && ("Losses" in away.tags || "Draws" in away.tags) ->
                predictions["$homeTeam Likely"] = home.confidence["Balanced"] ?: 0.0

            "Balanced" in away.tags && ("Losses" in home.tags || "Draws" in home.tags) ->
                predictions["$awayTeam Likely"] = away.confidence["Balanced"] ?: 0.0
        }

        if ("High Scoring" in home.tags && "High Scoring" in away.tags)
            predictions["Goals Market Likely (Over 2.5)"] = max(
                home.confidence["High Scoring"] ?: 0.0,
                away.confidence["High Scoring"] ?: 0.0
            )

        if ("Low Scoring" in home.tags && "Low Scoring" in away.tags)
            predictions["Defensive Market Likely (Under 3.5)"] = max(
                home.confidence["Low Scoring"] ?: 0.0,
                away.confidence["Low Scoring"] ?: 0.0
            )

        if ("+2 Handicap Wins" in home.tags)
            predictions["$homeTeam +2 Handicap Likely"] = home.confidence["+2 Handicap Wins"] ?: 0.0

        if ("+2 Handicap Wins" in away.tags)
            predictions["$awayTeam +2 Handicap Likely"] = away.confidence["+2 Handicap Wins"] ?: 0.0

        if ("BTTS Yes" in home.tags && "BTTS Yes" in away.tags)
            predictions["BTTS Yes Likely"] = max(
                home.confidence["BTTS Yes"] ?: 0.0,
                away.confidence["BTTS Yes"] ?: 0.0
            )

        if ("BTTS No" in home.tags && "BTTS No" in away.tags)
            predictions["BTTS No Likely"] = max(
                home.confidence["BTTS No"] ?: 0.0,
                away.confidence["BTTS No"] ?: 0.0
            )

        val all = predictions.entries
            .sortedByDescending { it.value }
            .map { Prediction(it.key, it.value) }

        val maxConf = predictions.values.maxOrNull() ?: 0.0
        val best = predictions.filterValues { it == maxConf }
            .map { Prediction(it.key, it.value) }

        return BrymoResult(home.tags.toList(), away.tags.toList(), all, best)
    }

    private class GoalRates(val avg: Double, val o15: Double, val o25: Double, val u25: Double, val u35: Double)

    private fun goalRates(team: String, matches: List<Match>): GoalRates? {
        val goals = matches.filter { it.homeTeam == team || it.awayTeam == team }.map { it.homeGoals + it.awayGoals }
        if (goals.isEmpty()) return null
        val n = goals.size.toDouble()
        return GoalRates(
            goals.average(), goals.count { it > 1 } * 100 / n, goals.count { it >= 3 } * 100 / n,
            goals.count { it < 3 } * 100 / n, goals.count { it < 4 } * 100 / n
        )
    }

    /**
     * The goals line for a game, the Brymo way: a team averaging 3.0+ goals is High Scoring, any other is Low Scoring.
     * Two High Scoring teams = Over 2.5 (their best over-2.5 rate). Two Low Scoring teams = Under 2.5 when both stay under
     * 2.5 in most games, else Under 3.5 (their best rate). A mix = Over 1.5 (their best over-1.5 rate). Each game gets one line.
     * Returns the key and the confidence (%), or null without a record for both teams.
     */
    fun goalLine(homeTeam: String, awayTeam: String, matches: List<Match>): Pair<String, Double>? {
        val h = goalRates(homeTeam, matches) ?: return null
        val a = goalRates(awayTeam, matches) ?: return null
        val hHigh = h.avg >= 3.0
        val aHigh = a.avg >= 3.0
        return when {
            hHigh && aHigh -> "O2.5" to max(h.o25, a.o25)
            !hHigh && !aHigh ->
                if (h.u25 > 50 && a.u25 > 50) "U2.5" to max(h.u25, a.u25) else "U3.5" to max(h.u35, a.u35)
            else -> "O1.5" to max(h.o15, a.o15)
        }
    }

    /**
     * GG (both teams score), the Brymo way: a team is GG-prone when both teams scored in more than half of its games
     * (5+ games needed). Two GG-prone teams = a GG pick, with the higher team's GG rate as the confidence (%). Null otherwise.
     */
    fun gg(homeTeam: String, awayTeam: String, matches: List<Match>): Double? {
        fun rate(team: String): Double? {
            val g = matches.filter { it.homeTeam == team || it.awayTeam == team }
            if (g.size < 5) return null
            val r = g.count { it.homeGoals > 0 && it.awayGoals > 0 } * 100.0 / g.size
            return r.takeIf { it > 50 }
        }
        val h = rate(homeTeam) ?: return null
        val a = rate(awayTeam) ?: return null
        return max(h, a)
    }

    /**
     * "A team scores 1 to 3 goals", the Brymo way: from each side's own games at its venue (the home side's home games, the
     * away side's away games; all its games when it has fewer than 5 there), how often it scored 1, 2 or 3 goals (not none,
     * not 4+). Each game offers the likelier side when that share reaches [TeamGoalsEngine.BAR]. Needs 5+ games.
     * Returns the key and the chance (%), or null.
     */
    fun teamGoals(homeTeam: String, awayTeam: String, matches: List<Match>): Pair<String, Double>? {
        fun rate(team: String, home: Boolean): Double? {
            val venue = matches.filter { if (home) it.homeTeam == team else it.awayTeam == team }
            val goals = (if (venue.size >= 5) venue else matches.filter { it.homeTeam == team || it.awayTeam == team })
                .map { if (it.homeTeam == team) it.homeGoals else it.awayGoals }
            if (goals.size < 5) return null
            return goals.count { it in 1..3 } * 100.0 / goals.size
        }
        val h = rate(homeTeam, true)
        val a = rate(awayTeam, false)
        val best = when {
            h == null && a == null -> return null
            a == null || (h != null && h >= a) -> TeamGoalsEngine.KEY_HOME to h!!
            else -> TeamGoalsEngine.KEY_AWAY to a!!
        }
        return if (best.second >= TeamGoalsEngine.BAR) best else null
    }

    /**
     * Win or Draw: how often each side did not lose its own games at its venue (home team at home, away team away; all its games when
     * it has fewer than 5 there; 5+ games needed). The likelier side is the pick, when that share reaches the same bar as the other
     * Brymo lists ([TeamGoalsEngine.BAR]). Returns key ("1X" home or "X2" away) and the chance (%), or null.
     */
    fun winOrDraw(homeTeam: String, awayTeam: String, matches: List<Match>): Pair<String, Double>? {
        fun rate(team: String, home: Boolean): Double? {
            val venue = matches.filter { if (home) it.homeTeam == team else it.awayTeam == team }
            val games = if (venue.size >= 5) venue else matches.filter { it.homeTeam == team || it.awayTeam == team }
            if (games.size < 5) return null
            val kept = games.count { if (it.homeTeam == team) it.homeGoals >= it.awayGoals else it.awayGoals >= it.homeGoals }
            return kept * 100.0 / games.size
        }
        val h = rate(homeTeam, true)
        val a = rate(awayTeam, false)
        val best = when {
            h == null && a == null -> return null
            a == null || (h != null && h >= a) -> "1X" to h!!
            else -> "X2" to a
        }
        return if (best.second >= TeamGoalsEngine.BAR) best else null
    }

    fun predict(homeTeam: String, awayTeam: String, matches: List<Match>): BrymoResult {
        val homeTags = analyzeTeam(homeTeam, matches)
        val awayTags = analyzeTeam(awayTeam, matches)
        return predictMatch(homeTags, awayTags, homeTeam, awayTeam)
    }
}

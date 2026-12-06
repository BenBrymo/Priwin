package com.predictengines.app.engine

import com.predictengines.app.data.ConsensusPick
import com.predictengines.app.data.ConsensusVote
import com.predictengines.app.data.Match
import kotlin.math.exp

/**
 * First-half goals markets ("1H Under 1.5" and "1H Under 2.5"), worked out from the half-time scores (HTHG / HTAG) of the
 * matches file. Leagues whose file has no half-time columns, or too few rows with them, simply get no first-half pick.
 *
 * Each team's first-half attack and defence is its first-half goals relative to the league average (shrunk towards 1 for
 * few games), which gives the expected first-half goals of the game. Real first halves are a little more clustered than a
 * plain Poisson, so for each line the expectation is scaled until the model's average over this league's own past games
 * equals how often that line really landed. The pick is made only when the game's chance clears a bar that is above the
 * league's own base rate, so it is not a pick for every game.
 */
object FirstHalfEngine {

    const val KEY_U15 = "H1_U1.5"
    const val KEY_U25 = "H1_U2.5"
    const val GROUP = "First half goals"
    const val MODEL = "Poisson"

    const val MIN_LEAGUE_GAMES = 60
    const val MIN_TEAM_GAMES = 5
    private const val PRIOR_GAMES = 4.0
    /** Chance (0-100) a line must clear to be offered. */
    const val BAR_U15 = 72.0
    const val BAR_U25 = 90.0

    data class Result(val u15: Double, val u25: Double, val expected: Double)

    fun hasHalfTime(m: Match): Boolean = m.extras?.htHome != null && m.extras?.htAway != null

    private fun cdf(lambda: Double, k: Int): Double {
        var term = exp(-lambda)
        var sum = term
        for (i in 1..k) { term *= lambda / i; sum += term }
        return sum.coerceIn(0.0, 1.0)
    }

    /** Scale for the expected goals so the league's own average chance of "k goals or fewer" equals how often it happened. */
    private fun calibrate(lambdas: List<Double>, goals: List<Int>, k: Int): Double {
        val observed = goals.count { it <= k }.toDouble() / goals.size
        var lo = 0.3; var hi = 3.0
        repeat(24) {
            val mid = (lo + hi) / 2
            val predicted = lambdas.map { cdf(it * mid, k) }.average()
            if (predicted > observed) lo = mid else hi = mid
        }
        return (lo + hi) / 2
    }

    /** Chances (in %) of 1H total <= 1 and <= 2 for this game, or null when there isn't enough half-time data. */
    fun predict(home: String, away: String, matches: List<Match>): Result? {
        val ms = matches.filter { hasHalfTime(it) }
        if (ms.size < MIN_LEAGUE_GAMES) return null
        val muH = ms.map { it.extras!!.htHome!! }.average()
        val muA = ms.map { it.extras!!.htAway!! }.average()
        if (muH <= 0.0 || muA <= 0.0) return null

        class Acc(var att: Double = 0.0, var def: Double = 0.0, var games: Int = 0)
        val acc = HashMap<String, Acc>()
        for (m in ms) {
            val h = m.extras!!.htHome!!; val a = m.extras!!.htAway!!
            acc.getOrPut(m.homeTeam) { Acc() }.also { it.att += h / muH; it.def += a / muA; it.games++ }
            acc.getOrPut(m.awayTeam) { Acc() }.also { it.att += a / muA; it.def += h / muH; it.games++ }
        }
        val hAcc = acc[home] ?: return null
        val aAcc = acc[away] ?: return null
        if (hAcc.games < MIN_TEAM_GAMES || aAcc.games < MIN_TEAM_GAMES) return null
        fun att(t: String) = acc[t]?.let { (it.att + PRIOR_GAMES) / (it.games + PRIOR_GAMES) } ?: 1.0
        fun def(t: String) = acc[t]?.let { (it.def + PRIOR_GAMES) / (it.games + PRIOR_GAMES) } ?: 1.0

        fun expected(h: String, a: String) =
            (muH * att(h) * def(a) + muA * att(a) * def(h)).coerceIn(0.2, 3.5)
        val lambdas = ms.map { expected(it.homeTeam, it.awayTeam) }
        val goals = ms.map { it.extras!!.htHome!! + it.extras!!.htAway!! }
        val lam = expected(home, away)
        val c1 = calibrate(lambdas, goals, 1)
        val c2 = calibrate(lambdas, goals, 2)
        return Result(cdf(lam * c1, 1) * 100.0, cdf(lam * c2, 2) * 100.0, lam)
    }

    /** The first-half picks (0-2) this game clears the bar for, as consensus-style picks. Strength sits where two of three models backing would. */
    fun picks(home: String, away: String, matches: List<Match>): List<ConsensusPick> {
        val r = predict(home, away, matches) ?: return emptyList()
        val out = ArrayList<ConsensusPick>()
        fun add(key: String, label: String, p: Double) =
            out.add(
                ConsensusPick(
                    key, label, GROUP, listOf(ConsensusVote(MODEL, p)), emptyList(), emptyList(), 3,
                    p / 100.0 * 2.0 / 3.0
                )
            )
        if (r.u25 >= BAR_U25) add(KEY_U25, "1st half Under 2.5 goals", r.u25)
        if (r.u15 >= BAR_U15) add(KEY_U15, "1st half Under 1.5 goals", r.u15)
        return out
    }

    /** Judges a first-half key against the half-time total; null when the half-time score is unknown. */
    fun judge(key: String, htHome: Int?, htAway: Int?): Boolean? {
        if (htHome == null || htAway == null) return null
        val total = htHome + htAway
        return when (key) { KEY_U15 -> total < 2; KEY_U25 -> total < 3; else -> null }
    }
}

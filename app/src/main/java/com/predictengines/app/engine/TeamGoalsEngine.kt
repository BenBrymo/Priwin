package com.predictengines.app.engine

import kotlin.math.exp

/**
 * "A team scores 1 to 3 goals" (1, 2 or 3: not nothing and not four or more), from Brymo: how often each side scored 1 to 3 goals in its own recent games at its venue.
 * Each game offers whichever side is likelier. A single Poisson tops out near 73% (at about 1.8 expected goals), so the
 * cut-off sits just under that.
 */
object TeamGoalsEngine {

    const val KEY_HOME = "TG_H"
    const val KEY_AWAY = "TG_A"
    const val GROUP = "Team goals"
    const val BAR = 70.0

    /** Chance (0-100) that a side with [lambda] expected goals scores 1, 2 or 3. */
    fun oneToThree(lambda: Double): Double {
        val e = exp(-lambda)
        return 100.0 * e * (lambda + lambda * lambda / 2 + lambda * lambda * lambda / 6)
    }

    /** The likelier side's key and chance when it clears [BAR]; null otherwise. */
    fun best(expectedHome: Double, expectedAway: Double): Pair<String, Double>? {
        val h = oneToThree(expectedHome)
        val a = oneToThree(expectedAway)
        val (key, p) = if (h >= a) KEY_HOME to h else KEY_AWAY to a
        return if (p >= BAR) key to p else null
    }

    /** Judged on the final score. */
    fun judge(key: String, hg: Int, ag: Int): Boolean? = when (key) {
        KEY_HOME -> hg in 1..3
        KEY_AWAY -> ag in 1..3
        else -> null
    }
}

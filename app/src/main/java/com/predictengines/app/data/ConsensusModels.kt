package com.predictengines.app.data

/** One model backing a consensus pick, with how confident it is (scales differ per model). */
data class ConsensusVote(val model: String, val confidence: Double)

/**
 * A bet the models agree on (or, when no bet has two backers, the strongest single-model pick).
 * [key] is stable ("O2.5", "1X", "C_O9.5"...), [group] is the market type used by reports.
 */
data class ConsensusPick(
    val key: String,
    val label: String,
    val group: String,
    val backers: List<ConsensusVote>,
    val against: List<String>,
    val abstain: List<String>,
    val modelCount: Int,
    val strength: Double,
    /** Trend picks: how often the strongest place behind the pick has hit (0-100, 0 = unknown), and that rate corrected for few picks. */
    val hit: Double = 0.0,
    val hitSafe: Double = 0.0,
    /** Korners picks: every corner line of the game that passed (more than half of 5+ games), for the options shown on the card. */
    val trends: List<KornerTrend> = emptyList()
) {
    val averageConfidence: Double get() = backers.map { it.confidence }.average()
    val isSingleModel: Boolean get() = backers.size == 1
}

data class ConsensusResult(val models: List<String>, val picks: List<ConsensusPick>)

/** A prediction the user can tick or cross: the consensus or one model's own pick. */
data class TrackablePick(
    /** "Consensus", "Brymo", "Poisson" or "Stats". */
    val source: String,
    val key: String,
    val label: String,
    val group: String,
    val confidence: Double
)

/** One entry in the cross-league "Top picks" list: the best consensus pick of an upcoming fixture. */
data class TopPick(
    val leagueId: String,
    val leagueName: String,
    /** Fixture date (yyyy-MM-dd) and time, as shown in the fixtures list. */
    val date: String,
    val time: String,
    /** Names as written in the fixtures file (for display). */
    val homeDisplay: String,
    val awayDisplay: String,
    /** Names resolved to the matches file (used to find the fixture again). */
    val home: String,
    val away: String,
    val pick: ConsensusPick,
    val flags: List<KryptoFlag> = emptyList()
)

/** One corner line that held in more than half of a team's recorded games at its venue ([k] of [n]); [near] = the line sits near the team's average. */
data class KornerTrend(
    val key: String, val label: String, val k: Int, val n: Int, val note: String, val near: Boolean,
    /** The metric's average over the n games, its average in the last [recentN] games and in the games before them ([recentN] = 0: too few games to tell). */
    val avg: Double = 0.0, val recent: Double = 0.0, val early: Double = 0.0, val recentN: Int = 0
)

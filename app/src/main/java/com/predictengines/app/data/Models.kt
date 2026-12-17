package com.predictengines.app.data

/** A single played result, used to derive both prediction engines. */
data class Match(
    val date: String,
    val homeTeam: String,
    val awayTeam: String,
    val homeGoals: Int,
    val awayGoals: Int,
    /** Corners and cards from the matches file's HC/AC/HY/AY/HR/AR columns, when it has them. */
    val extras: MatchExtras? = null
)

/** An upcoming (not yet played) fixture loaded from a fixtures file. */
data class Fixture(
    val date: String,
    val time: String,
    val homeTeam: String,
    val awayTeam: String,
    /** Final score when the fixtures file has a Result column filled in for this game. */
    val homeGoals: Int? = null,
    val awayGoals: Int? = null
)

/**
 * A league. Built-in leagues are detected from the files in assets (see [LeagueCatalog]) and usually ship
 * with a historical results file ([assetFile]); custom leagues are created by the user and get all their
 * data from imported files.
 */
data class League(
    val id: String,
    val name: String,
    val assetFile: String? = null,
    val isCustom: Boolean = false
)

enum class DataKind { MATCHES, FIXTURES, STATS }

/** Bookkeeping for a file the user imported from phone storage. */
data class ImportInfo(
    val fileName: String,
    val rows: Int,
    val skipped: Int,
    val importedAtMillis: Long
)

/** One labeled outcome + confidence, produced by the Brymo engine. */
data class Prediction(
    val label: String,
    val confidencePercent: Double
)

/** A cell in the Poisson correct-score list. */
data class ScoreCell(
    val homeGoals: Int,
    val awayGoals: Int,
    val probabilityPercent: Double
)

data class BrymoResult(
    val homeTags: List<String>,
    val awayTags: List<String>,
    val all: List<Prediction>,
    val best: List<Prediction>
)

data class PoissonResult(
    val expectedHomeGoals: Double,
    val expectedAwayGoals: Double,
    val homeWinPercent: Double,
    val drawPercent: Double,
    val awayWinPercent: Double,
    val homeOrDrawPercent: Double,
    val awayOrDrawPercent: Double,
    val homeOrAwayPercent: Double,
    val over15Percent: Double,
    val over25Percent: Double,
    val over35Percent: Double,
    val under25Percent: Double,
    val bttsYesPercent: Double,
    val bttsNoPercent: Double,
    val topScores: List<ScoreCell>,
    /** scoreGrid[homeGoals][awayGoals] as percentages, 0..4 goals each. */
    val scoreGrid: List<List<Double>>,
    val homeGamesUsed: Int,
    val awayGamesUsed: Int,
    /** Corner expectations and line probabilities; null when the matches file has too few corner counts. */
    val corners: PoissonCorners? = null
)

/**
 * Poisson's corner model. Each side's corners get their own expected count (venue-adjusted attack and defence
 * strength, like goals) and are spread with a negative binomial, because corners vary more than goals.
 * All percentages are 0..100. Total lines are 8.5/9.5/10.5/11.5, team lines 5.5/6.5.
 */
data class PoissonCorners(
    val expectedHome: Double,
    val expectedAway: Double,
    /** Over probability of the match total, by line. */
    val totalOver: Map<Double, Double>,
    val homeOver: Map<Double, Double>,
    val awayOver: Map<Double, Double>,
    val homeGamesUsed: Int,
    val awayGamesUsed: Int,
    /** Spread factor used (1.0 = plain Poisson; corners are usually 1.1-1.5). */
    val dispersion: Double
) {
    val expectedTotal: Double get() = expectedHome + expectedAway
}

data class TeamStats(
    val teamName: String,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val avgGoalsFor: Double,
    val avgGoalsAgainst: Double,
    val bttsRatePercent: Double
)

/** Everything the UI needs to show both models for one matchup. */
data class Analysis(
    val homeTeam: String,
    val awayTeam: String,
    val kickoff: String?,
    val brymo: BrymoResult,
    val poisson: PoissonResult?,
    val homeStats: TeamStats,
    val awayStats: TeamStats,
    /** Null when no stats file has been loaded. */
    val stats: StatsResult? = null,
    val consensus: ConsensusResult = ConsensusResult(emptyList(), emptyList()),
    /** Fixture date (yyyy-MM-dd) when this analysis is for a fixture; blank for a manual matchup. */
    val date: String = "",
    /** What the user can tick or cross. Empty for a manual matchup. */
    val trackable: List<TrackablePick> = emptyList(),
    /** Each model's three best calls (Brymo / Stats: 80%+; Poisson: highest probability), keyed by model name. */
    val modelBest: Map<String, List<Prediction>> = emptyMap()
)

/** What a fixture card in the list shows: only the consensus pick(s) across the models. */
data class FixtureSummary(
    val consensus: ConsensusResult,
    /** Brymo's strongest "+2 Handicap Likely" pick for this game (label, confidence), if it has one. */
    val handicap: Prediction? = null,
    /** Poisson and/or Stats backing "Over 1.5 goals" (model, confidence). Empty when neither does. */
    val over15: List<ConsensusVote> = emptyList(),
    /** Kryptonite warnings for the two teams, as of this game's date. */
    val flags: List<KryptoFlag> = emptyList(),
    /** The best corner line Poisson and/or Stats back for this game, for the Corners list; null when neither backs one. */
    val corner: CornerListPick? = null,
    /** Chance (%) of at most 1 / at most 2 first-half goals, only when it clears the 1st-half lists' cut-off; null otherwise. */
    val h1u15: Double? = null,
    val h1u25: Double? = null,
    /** Chance (%) of a goal in the first half / in the second half, when it clears the 1H / 2H Over 0.5 lists' cut-off. */
    val h1o05: Double? = null,
    val h2o05: Double? = null,
    /** The likelier side to score 1-3 goals (key TG_H / TG_A) and its chance (%), when it clears the cut-off. */
    val tgKey: String? = null,
    val tgPct: Double? = null,
    /** The lifted corner lists: a team's corners under 6.5 (the likelier side) and total corners under 11.5. */
    val cornerTeam: CornerListPick? = null,
    val cornerTotal: CornerListPick? = null,
    /** Poisson and/or Stats backing "Under 3.5 goals" at 75%+. Empty when neither does. */
    val under35: List<ConsensusVote> = emptyList(),
    /** Every Korners line that passed for this game (see [KornerTrend]). */
    val kornerTrends: List<KornerTrend> = emptyList(),
    /** The Cards and Booking points lists: the tracked selection and every line that passed (see [KornerTrend]). */
    val cardPick: CornerListPick? = null,
    val cardTrends: List<KornerTrend> = emptyList(),
    val bookPick: CornerListPick? = null,
    val bookTrends: List<KornerTrend> = emptyList(),
    /** Brymo's goals line for the game (one of Over 1.5, Over 2.5, Under 2.5, Under 3.5 holds a vote; the rest are empty). */
    val over25: List<ConsensusVote> = emptyList(),
    val under25: List<ConsensusVote> = emptyList(),
    /** Brymo-style GG (both teams score) vote; empty when the game doesn't qualify. */
    val gg: List<ConsensusVote> = emptyList(),
    /** Brymo's Win or Draw side (key 1X = home, X2 = away) and its chance (%), when it clears the cut-off. */
    val wdKey: String? = null,
    val wdPct: Double? = null
)

/** One corner selection on the Corners list: [key] is e.g. "C_U10.5" or "TC_H_O5.5", [votes] who backs it. */
data class CornerListPick(val key: String, val label: String, val votes: List<ConsensusVote>)

/**
 * A fixture from the fixtures file, with its team names resolved to the names used
 * in the matches file ([home]/[away] are null when no match could be found).
 */
data class FixtureItem(
    val id: Int,
    val fixture: Fixture,
    val home: String?,
    val away: String?,
    val summary: FixtureSummary?
)

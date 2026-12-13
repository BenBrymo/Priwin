package com.predictengines.app.engine

import com.predictengines.app.data.Analysis
import com.predictengines.app.data.BrymoResult
import com.predictengines.app.data.ConsensusPick
import com.predictengines.app.data.ConsensusResult
import com.predictengines.app.data.ConsensusVote
import com.predictengines.app.data.CornerListPick
import com.predictengines.app.data.Outcome
import com.predictengines.app.data.Prediction
import com.predictengines.app.data.PoissonCorners
import com.predictengines.app.data.PoissonResult
import com.predictengines.app.data.StatsResult
import com.predictengines.app.data.TrackablePick

/**
 * Finds the best bets across Brymo, Poisson and Stats, in ANY market (not just 1X2).
 *
 * Every model is mapped onto shared selections (1, X, 2, 1X, X2, 12, Over/Under 1.5 / 2.5 / 3.5, BTTS).
 * A model BACKS a selection when it makes that call:
 *  - Brymo: it produced that label (for 1X2, its single strongest 1X2 label).
 *  - Poisson: probability >= 55% (double chance >= 72%); for 1X2 its top outcome.
 *  - Stats: it produced that pick (1X2 pick, goals, BTTS, double chance...).
 * A model that says nothing ABSTAINS; one that backs something ruling the selection out is AGAINST.
 *
 * Ranking: a selection needs at least two backers and more backers than opponents.
 *   strength = average confidence of backers * (backers - 0.75 * against) / models available
 *
 * If NO selection has two backers, the strongest single-model pick (any market, including corners,
 * cards, first to score and win to nil, which only the Stats model covers) is returned instead, so a
 * fixture is never left without a pick. Such a pick has one backer, see [ConsensusPick.isSingleModel].
 * Confidence scales differ between models, so the average is a rough guide.
 */
object ConsensusEngine {

    private const val BINARY_THRESHOLD = 55.0
    private const val DOUBLE_CHANCE_THRESHOLD = 72.0
    /** Corners are noisier than goals, so Poisson needs a bit more before it backs a corner line. */
    private const val CORNER_THRESHOLD = 58.0
    const val DEFAULT_MAX_PICKS = 3

    val ALL_KEYS = listOf(
        "1", "X", "2", "1X", "X2", "12",
        "O1.5", "O2.5", "O3.5", "U1.5", "U2.5", "U3.5", "BTTS_Y", "BTTS_N"
    ) + listOf("C_O", "C_U", "TC_H_O", "TC_H_U", "TC_A_O", "TC_A_U").flatMap { p ->
        // corner lines (match total 8.5-11.5, each team 5.5/6.5): they compete on the same strength as everything else
        (if (p.startsWith("C_")) PoissonEngine.TOTAL_CORNER_LINES else PoissonEngine.TEAM_CORNER_LINES)
            .map { p + String.format(java.util.Locale.US, "%.1f", it) }
    }
    private val OUTCOME_KEYS = setOf("1", "X", "2")

    private class Opinion(val label: String, val confidence: Double)

    fun compute(a: Analysis, maxPicks: Int = DEFAULT_MAX_PICKS): ConsensusResult =
        compute(a.homeTeam, a.awayTeam, a.brymo, a.poisson, a.stats, maxPicks)

    fun compute(
        home: String,
        away: String,
        brymo: BrymoResult,
        poisson: PoissonResult?,
        stats: StatsResult?,
        maxPicks: Int = DEFAULT_MAX_PICKS
    ): ConsensusResult {
        val opinions = opinionsOf(home, away, brymo, poisson, stats)
        val models = opinions.keys.toList()

        val picks = ArrayList<ConsensusPick>()
        if (models.size >= 2) {
            for (key in ALL_KEYS) {
                val backers = models.filter { opinions.getValue(it).containsKey(key) }
                if (backers.size < 2) continue
                val against = againstOf(key, backers, models, opinions)
                if (backers.size <= against.size) continue
                val abstain = models.filter { it !in backers && it !in against }
                val votes = backers.map { ConsensusVote(it, opinions.getValue(it).getValue(key).confidence) }
                val strength = votes.map { it.confidence }.average() / 100.0 *
                    (backers.size - 0.75 * against.size) / models.size
                picks.add(
                    ConsensusPick(
                        key, label(key, home, away), category(key), votes, against, abstain, models.size, strength
                    )
                )
            }
            picks.sortByDescending { it.strength }
            // Corner lines of one market and direction say nearly the same thing (Under 9.5 / 10.5 / 11.5): keep the strongest.
            val seenCorner = HashSet<String>()
            picks.removeAll { pk ->
                val m = CORNER_KEY.matchEntire(pk.key)
                m != null && !seenCorner.add(m.groupValues[1] + m.groupValues[2])
            }
        }
        if (picks.isNotEmpty()) return ConsensusResult(models, picks.take(maxPicks))

        // Fallback: the strongest single-model pick, from any market.
        var best: Triple<String, String, Opinion>? = null
        for ((model, ops) in opinions) {
            for ((key, op) in ops) {
                if (best == null || op.confidence > best.third.confidence) best = Triple(model, key, op)
            }
        }
        val single = best?.let { (model, key, op) ->
            val against = againstOf(key, listOf(model), models, opinions)
            ConsensusPick(
                key, op.label, category(key),
                listOf(ConsensusVote(model, op.confidence)),
                against, models.filter { it != model && it !in against }, models.size,
                op.confidence / 100.0 / models.size
            )
        }
        return ConsensusResult(models, listOfNotNull(single))
    }

    private fun againstOf(
        key: String,
        backers: List<String>,
        models: List<String>,
        opinions: Map<String, Map<String, Opinion>>
    ) = models.filter { m -> m !in backers && opinions.getValue(m).keys.any { exclusive(key, it) } }

    /**
     * Everything the user can tick or cross for a fixture: the consensus picks, then the best picks each model
     * shows on its card (so reports can compare the models).
     */
    fun trackable(
        home: String,
        away: String,
        brymo: BrymoResult,
        poisson: PoissonResult?,
        stats: StatsResult?,
        consensus: ConsensusResult
    ): List<TrackablePick> {
        val out = ArrayList<TrackablePick>()
        consensus.picks.forEach { out.add(TrackablePick("Consensus", it.key, it.label, it.group, it.averageConfidence)) }
        // only the best picks each model shows on its card (Brymo 3, Poisson 5, Stats 3)
        for ((model, picks) in bestKeyed(home, away, brymo, poisson, stats)) {
            picks.forEach { (key, op) -> out.add(TrackablePick(model, key, op.label, category(key), op.confidence)) }
        }
        return out
    }

    const val BEST_PICKS_PER_MODEL = 3

    /** Brymo's strongest "+2 Handicap Likely" pick for the game, if it has one. */
    fun handicapPick(home: String, away: String, brymo: BrymoResult): Prediction? =
        brymoOpinions(home, away, brymo).entries
            .filter { it.key.startsWith("B:") && it.value.label.contains("Handicap") }
            .maxByOrNull { it.value.confidence }
            ?.let { Prediction(it.value.label, it.value.confidence) }

    /** Which of Poisson / Stats back "Over 1.5 goals" (each only when it clears its own bar). */
    fun over15Backers(home: String, away: String, poisson: PoissonResult?, stats: StatsResult?): List<ConsensusVote> {
        val out = ArrayList<ConsensusVote>()
        poisson?.let { poissonOpinions(home, away, it)["O1.5"] }?.let { out.add(ConsensusVote("Poisson", it.confidence)) }
        stats?.takeIf { it.hasPrediction }?.let { statsOpinions(home, away, it)["O1.5"] }
            ?.let { out.add(ConsensusVote("Stats", it.confidence)) }
        return out
    }

    /** Minimum chance (%) a model must give "Under 3.5 goals" to back it on the Under 3.5 list. */
    const val UNDER35_MIN = 75.0

    /** Poisson and/or Stats backing "Under 3.5 goals" at [UNDER35_MIN] or more. */
    fun under35Backers(home: String, away: String, poisson: PoissonResult?, stats: StatsResult?): List<ConsensusVote> {
        val out = ArrayList<ConsensusVote>()
        poisson?.let { 100 - it.over35Percent }?.takeIf { it >= UNDER35_MIN }?.let { out.add(ConsensusVote("Poisson", it)) }
        stats?.takeIf { it.hasPrediction }?.let { statsOpinions(home, away, it)["U3.5"] }
            ?.takeIf { it.confidence >= UNDER35_MIN }?.let { out.add(ConsensusVote("Stats", it.confidence)) }
        return out
    }

    /**
     * The best corner line for the Corners list: every corner selection Poisson (58%+) and/or Stats backs, the one with
     * the most backers first, then the highest average confidence. Lines of one market and direction (Under 9.5 / 10.5)
     * are one idea, so only the strongest of them can win. Null when neither model backs any corner line.
     */
    /** Corner lines with their own lists: a team's corners under 6.5 and the game's total corners under 11.5. */
    const val KEY_TOTAL_U115 = "C_U11.5"
    val TEAM_U65_KEYS = listOf("TC_H_U6.5", "TC_A_U6.5")
    private val LIFTED_CORNER_KEYS = TEAM_U65_KEYS.toSet() + KEY_TOTAL_U115

    /** Every corner line (key to who backs it, and its label) Poisson and/or Stats back for the game. */
    private fun cornerVotes(home: String, away: String, poisson: PoissonResult?, stats: StatsResult?): Pair<Map<String, List<ConsensusVote>>, Map<String, String>> {
        val votes = LinkedHashMap<String, MutableList<ConsensusVote>>()
        val labels = HashMap<String, String>()
        fun add(model: String, ops: Map<String, Opinion>) {
            for ((k, op) in ops) {
                if (CORNER_KEY.matchEntire(k)?.groupValues?.get(1)?.let { it == "C_" || it.startsWith("TC_") } != true) continue
                votes.getOrPut(k) { ArrayList() }.add(ConsensusVote(model, op.confidence))
                labels[k] = op.label
            }
        }
        poisson?.let { add("Poisson", poissonOpinions(home, away, it)) }
        stats?.takeIf { it.hasPrediction }?.let { add("Stats", statsOpinions(home, away, it)) }
        return votes to labels
    }

    private fun cornerScore(v: List<ConsensusVote>) = 100.0 * (v.size - 1) + v.map { it.confidence }.average()

    /**
     * The best corner line for the Corners list: the most backers first, then the highest average confidence. The lines that
     * have their own lists (a team under 6.5, total under 11.5) are not offered here, so the next-best line stands in.
     * Null when neither model backs any other corner line.
     */
    fun cornerBest(home: String, away: String, poisson: PoissonResult?, stats: StatsResult?): CornerListPick? {
        val (votes, labels) = cornerVotes(home, away, poisson, stats)
        val best = votes.entries.filter { isUnderCorner(it.key) }.maxByOrNull { cornerScore(it.value) } ?: return null
        return CornerListPick(best.key, labels.getValue(best.key), best.value)
    }

    /** Every "under" corner line (a game's total or a team's own, any line) is one list; every "over" line is the other. */
    private fun isUnderCorner(key: String) = key.startsWith("C_U") || (key.startsWith("TC_") && key.getOrNull(5) == 'U')

    /** The best "over" corner line for the Corners Over list: the most backers first, then the highest average confidence. */
    fun cornerOver(home: String, away: String, poisson: PoissonResult?, stats: StatsResult?): CornerListPick? {
        val (votes, labels) = cornerVotes(home, away, poisson, stats)
        val best = votes.entries.filter { !isUnderCorner(it.key) }.maxByOrNull { cornerScore(it.value) } ?: return null
        return CornerListPick(best.key, labels.getValue(best.key), best.value)
    }

    /** The pick for one of the lifted lists: the best backed line among [keys] (the likelier team side for the team list). */
    fun cornerLine(home: String, away: String, poisson: PoissonResult?, stats: StatsResult?, keys: List<String>): CornerListPick? {
        val (votes, labels) = cornerVotes(home, away, poisson, stats)
        val best = votes.entries.filter { it.key in keys }.maxByOrNull { cornerScore(it.value) } ?: return null
        return CornerListPick(best.key, labels.getValue(best.key), best.value)
    }

    const val POISSON_BEST_PICKS = 5

    /** Every market Poisson has a probability for (no cut-off), so it can always fill its best five. */
    private fun poissonAllOpinions(home: String, away: String, p: PoissonResult): Map<String, Opinion> {
        val out = LinkedHashMap<String, Opinion>()
        out.putAll(poissonOpinions(home, away, p)) // its 1X2 call comes first
        listOf(
            "O1.5" to p.over15Percent, "U1.5" to 100 - p.over15Percent,
            "O2.5" to p.over25Percent, "U2.5" to p.under25Percent,
            "O3.5" to p.over35Percent, "U3.5" to 100 - p.over35Percent,
            "BTTS_Y" to p.bttsYesPercent, "BTTS_N" to p.bttsNoPercent,
            "1X" to p.homeOrDrawPercent, "X2" to p.awayOrDrawPercent, "12" to p.homeOrAwayPercent
        ).forEach { (k, v) -> if (k !in out) out[k] = Opinion(label(k, home, away), v) }
        return out
    }

    /** Each model's highest-percentage picks for the fixture, whatever the level: Poisson five, the others three. */
    fun modelBest(
        home: String,
        away: String,
        brymo: BrymoResult,
        poisson: PoissonResult?,
        stats: StatsResult?
    ): Map<String, List<Prediction>> {
        val out = LinkedHashMap<String, List<Prediction>>()
        for ((model, picks) in bestKeyed(home, away, brymo, poisson, stats)) {
            out[model] = picks.map { (_, op) -> Prediction(op.label, op.confidence) }
        }
        return out
    }

    /** The same best picks with their selection keys (needed to tick them). */
    private fun bestKeyed(
        home: String,
        away: String,
        brymo: BrymoResult,
        poisson: PoissonResult?,
        stats: StatsResult?
    ): Map<String, List<Pair<String, Opinion>>> {
        val out = LinkedHashMap<String, List<Pair<String, Opinion>>>()
        for ((model, ops) in opinionsOf(home, away, brymo, poisson, stats)) {
            val all = if (model == "Poisson" && poisson != null) poissonAllOpinions(home, away, poisson) else ops
            val count = if (model == "Poisson") POISSON_BEST_PICKS else BEST_PICKS_PER_MODEL
            out[model] = all.entries.sortedByDescending { it.value.confidence }.take(count).map { it.key to it.value }
        }
        return out
    }

    // ---- what each model backs -------------------------------------------------------------

    private fun opinionsOf(
        home: String,
        away: String,
        brymo: BrymoResult,
        poisson: PoissonResult?,
        stats: StatsResult?
    ): Map<String, Map<String, Opinion>> {
        val out = LinkedHashMap<String, Map<String, Opinion>>()
        out["Brymo"] = brymoOpinions(home, away, brymo)
        poisson?.let { out["Poisson"] = poissonOpinions(home, away, it) }
        stats?.takeIf { it.hasPrediction }?.let { out["Stats"] = statsOpinions(home, away, it) }
        return out
    }

    private fun brymoOpinions(home: String, away: String, b: BrymoResult): Map<String, Opinion> {
        val out = LinkedHashMap<String, Opinion>()
        for (p in b.all) { // sorted by confidence, highest first
            val key = when (p.label) {
                "$home Win", "$home Likely" -> "1"
                "$away Win", "$away Likely" -> "2"
                "Draw Likely" -> "X"
                "Goals Market Likely (Over 2.5)" -> "O2.5"
                "Defensive Market Likely (Under 3.5)" -> "U3.5"
                "BTTS Yes Likely" -> "BTTS_Y"
                "BTTS No Likely" -> "BTTS_N"
                "Too Close to Call" -> continue
                else -> "B:${p.label}" // e.g. a +2 handicap pick: Brymo-only
            }
            if (key in OUTCOME_KEYS && out.keys.any { it in OUTCOME_KEYS }) continue
            if (key !in out) {
                val label = if (key.startsWith("B:")) p.label else label(key, home, away)
                out[key] = Opinion(label, p.confidencePercent)
            }
        }
        return out
    }

    private fun poissonOpinions(home: String, away: String, p: PoissonResult): Map<String, Opinion> {
        val out = LinkedHashMap<String, Opinion>()
        val top = when {
            p.homeWinPercent >= p.drawPercent && p.homeWinPercent >= p.awayWinPercent -> "1" to p.homeWinPercent
            p.awayWinPercent >= p.drawPercent -> "2" to p.awayWinPercent
            else -> "X" to p.drawPercent
        }
        out[top.first] = Opinion(label(top.first, home, away), top.second)
        listOf(
            "O1.5" to p.over15Percent, "U1.5" to 100 - p.over15Percent,
            "O2.5" to p.over25Percent, "U2.5" to p.under25Percent,
            "O3.5" to p.over35Percent, "U3.5" to 100 - p.over35Percent,
            "BTTS_Y" to p.bttsYesPercent, "BTTS_N" to p.bttsNoPercent
        ).forEach { (k, v) -> if (v >= BINARY_THRESHOLD) out[k] = Opinion(label(k, home, away), v) }
        listOf("1X" to p.homeOrDrawPercent, "X2" to p.awayOrDrawPercent, "12" to p.homeOrAwayPercent)
            .forEach { (k, v) -> if (v >= DOUBLE_CHANCE_THRESHOLD) out[k] = Opinion(label(k, home, away), v) }
        p.corners?.let { c ->
            for ((k, v) in cornerChoices(home, away, c)) if (v.confidence >= CORNER_THRESHOLD) out[k] = v
        }
        return out
    }

    /** Every corner selection Poisson has a probability for: match total over/under and each team's own corners. */
    private fun cornerChoices(home: String, away: String, c: PoissonCorners): List<Pair<String, Opinion>> {
        val out = ArrayList<Pair<String, Opinion>>()
        fun f(l: Double) = String.format(java.util.Locale.US, "%.1f", l)
        for ((line, over) in c.totalOver) {
            out.add("C_O${f(line)}" to Opinion("Corners Over ${f(line)}", over))
            out.add("C_U${f(line)}" to Opinion("Corners Under ${f(line)}", 100 - over))
        }
        for ((line, over) in c.homeOver) {
            out.add("TC_H_O${f(line)}" to Opinion("$home corners over ${f(line)}", over))
            out.add("TC_H_U${f(line)}" to Opinion("$home corners under ${f(line)}", 100 - over))
        }
        for ((line, over) in c.awayOver) {
            out.add("TC_A_O${f(line)}" to Opinion("$away corners over ${f(line)}", over))
            out.add("TC_A_U${f(line)}" to Opinion("$away corners under ${f(line)}", 100 - over))
        }
        return out
    }

    private fun statsOpinions(home: String, away: String, s: StatsResult): Map<String, Opinion> {
        val out = LinkedHashMap<String, Opinion>()
        val o = s.outcome
        val pick = s.pick
        if (o != null && pick != null) {
            val k = when (o) { Outcome.HOME -> "1"; Outcome.DRAW -> "X"; Outcome.AWAY -> "2" }
            out[k] = Opinion(label(k, home, away), pick.confidencePercent)
        }
        s.markets.forEach { out[it.key] = Opinion(it.label, it.confidencePercent) }
        return out
    }

    // ---- logic -----------------------------------------------------------------------------

    private val CORNER_KEY = Regex("^(C_|K_|TC_H_|TC_A_)([OU])(\\d+\\.\\d+)$")

    /** True if [a] and [b] cannot both come true. */
    internal fun exclusive(a: String, b: String): Boolean {
        if (a == b) return false
        if (a in OUTCOME_KEYS && b in OUTCOME_KEYS) return true
        val rulesOut = mapOf("1X" to "2", "X2" to "1", "12" to "X")
        if (rulesOut[a] == b || rulesOut[b] == a) return true
        if ((a == "BTTS_Y" && b == "BTTS_N") || (a == "BTTS_N" && b == "BTTS_Y")) return true
        val ca = CORNER_KEY.matchEntire(a)
        val cb = CORNER_KEY.matchEntire(b)
        if (ca != null && cb != null) {
            // same market (match corners, cards, or one team's corners): Over 9.5 rules out Under 9.5 and Under 8.5
            if (ca.groupValues[1] != cb.groupValues[1] || ca.groupValues[2] == cb.groupValues[2]) return false
            val (over, under) = if (ca.groupValues[2] == "O") ca to cb else cb to ca
            val overLine = over.groupValues[3].toDoubleOrNull() ?: return false
            val underLine = under.groupValues[3].toDoubleOrNull() ?: return false
            return underLine <= overLine
        }
        if (a.length > 1 && b.length > 1 && a[0] != b[0] && a[0] in "OU" && b[0] in "OU") {
            val (over, under) = if (a[0] == 'O') a to b else b to a
            val overLine = over.drop(1).toDoubleOrNull() ?: return false
            val underLine = under.drop(1).toDoubleOrNull() ?: return false
            return underLine <= overLine // Over 2.5 rules out Under 2.5 and Under 1.5, not Under 3.5
        }
        return false
    }

    /** Market type for a selection key, used to group results in reports. */
    fun category(key: String): String = when {
        key in OUTCOME_KEYS -> "1X2"
        key == "1X" || key == "X2" || key == "12" -> "Double chance"
        key.startsWith("BTTS") -> "BTTS"
        key.startsWith("H1_") -> FirstHalfEngine.GROUP
        key.startsWith("H2_") -> FirstHalfEngine.GROUP_2H
        key.startsWith("TG_") -> TeamGoalsEngine.GROUP
        key.startsWith("C_") -> "Corners"
        key.startsWith("K_") || key.startsWith("KC_") -> "Cards"
        key.startsWith("P_") || key.startsWith("PC_") -> "Booking points"
        key.startsWith("TC_") -> "Team corners"
        key.startsWith("FTS") -> "First to score"
        key.startsWith("WTN") -> "Win to nil"
        key.startsWith("B:") -> "Handicap / other"
        key.length > 1 && key[0] in "OU" -> "Goals"
        else -> "Other"
    }

    fun label(key: String, home: String, away: String): String = when (key) {
        "1" -> "$home win"
        "X" -> "Draw"
        "2" -> "$away win"
        "1X" -> "$home or draw (1X)"
        "X2" -> "$away or draw (X2)"
        "12" -> "Either team wins (12)"
        "BTTS_Y" -> "BTTS Yes"
        "BTTS_N" -> "BTTS No"
        FirstHalfEngine.KEY_U15 -> "1st half Under 1.5 goals"
        FirstHalfEngine.KEY_U25 -> "1st half Under 2.5 goals"
        FirstHalfEngine.KEY_O05 -> "1st half Over 0.5 goals"
        FirstHalfEngine.KEY_2H_O05 -> "2nd half Over 0.5 goals"
        else -> CORNER_KEY.matchEntire(key)?.let { m ->
            val dir = if (m.groupValues[2] == "O") "over" else "under"
            val line = m.groupValues[3]
            when (m.groupValues[1]) {
                "C_" -> "Corners ${dir.replaceFirstChar { it.uppercase() }} $line"
                "TC_H_" -> "$home corners $dir $line"
                "TC_A_" -> "$away corners $dir $line"
                else -> key
            }
        } ?: if (key.length > 1 && key[0] == 'O') "Over ${key.drop(1)} goals"
        else if (key.length > 1 && key[0] == 'U') "Under ${key.drop(1)} goals" else key
    }
}

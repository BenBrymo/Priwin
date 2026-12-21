package com.predictengines.app.data

/**
 * A prediction the user marked as correct or wrong. Stored with everything needed to report on it later,
 * so reports still work after the fixtures file is replaced.
 */
data class PredictionRecord(
    val id: String,
    val leagueId: String,
    val leagueName: String,
    /** Fixture date, yyyy-MM-dd (blank if the fixtures file had none). */
    val date: String,
    val home: String,
    val away: String,
    /** "Consensus", "Brymo", "Poisson" or "Stats". */
    val source: String,
    val key: String,
    val label: String,
    /** Market type: 1X2, Goals, Corners... */
    val group: String,
    val correct: Boolean,
    val markedAtMillis: Long,
    /** True when the app settled it from the score; false when the user ticked it. A user's own tick is never overwritten. */
    val auto: Boolean = false
) {
    companion object {
        /**
         * The verdict mark of a list pick. The Goals mix shows the strongest of Over 1.5, Over 2.5 and Under 2.5, and that
         * choice can change after the game was written down, so when no Goals mix mark fits, the mark of the same pick in
         * its own list is used.
         */
        fun markOf(marks: Map<String, PredictionRecord>, leagueId: String, date: String, home: String, away: String, source: String, key: String): PredictionRecord? {
            marks[idOf(leagueId, date, home, away, source, key)]?.let { return it }
            if (source != ListPicksStore.GOALSMIX) return null
            for (s in listOf(ListPicksStore.OVER15, ListPicksStore.OVER25, ListPicksStore.UNDER25)) marks[idOf(leagueId, date, home, away, s, key)]?.let { return it }
            return null
        }

        fun idOf(leagueId: String, date: String, home: String, away: String, source: String, key: String) =
            "$leagueId|$date|$home|$away|$source|$key"
    }
}

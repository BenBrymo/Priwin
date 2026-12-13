package com.predictengines.app.data

import com.predictengines.app.engine.KornersEngine

/**
 * The line the user picked for a game of the Korners, Cards or Booking points list when the model's first pick is not on their
 * bet app. The choice replaces the model's pick for that game everywhere (list, slips, Priwin Picks); the model's own pick is kept
 * under "<list> · model" so the two can be compared. Saved as "choice_<list>|<league>|<date>|<home>|<away>" = selection key.
 */
object ListChoices {
    const val MODEL = " · model"
    val SOURCES = setOf(ListPicksStore.KORNERS, ListPicksStore.CARDS, ListPicksStore.BOOKINGS)

    /** Set by the view model: (list, game, chosen selection key or null for "back to the model's pick"). */
    var onChoose: ((String, TopPick, String?) -> Unit)? = null

    fun id(source: String, tp: TopPick) = "$source|${tp.leagueId}|${tp.date}|${tp.home}|${tp.away}"

    fun unitOf(source: String) = if (source == ListPicksStore.BOOKINGS) 5.0 else 1.0

    /** The pick rebuilt for the chosen selection, or null when the game has no such line. */
    fun apply(source: String, tp: TopPick, key: String): TopPick? {
        val o = KornersEngine.options(tp.pick.trends, emptySet(), 0, unitOf(source)).all.firstOrNull { it.key == key } ?: return null
        val votes = o.trends.map { ConsensusVote("$source ${it.k}/${it.n}", it.k * 100.0 / it.n) }
        return tp.copy(pick = tp.pick.copy(
            key = o.key, label = o.label + " · " + o.reasons.joinToString("; "), backers = votes,
            strength = o.rate + 100.0 * (votes.size - 1)
        ))
    }

    /** (right, settled) of the user's choices in [source], and of the model's own picks in the same games. */
    fun record(source: String, choices: Map<String, String>, entries: List<ListPicksStore.Entry>, marks: Map<String, PredictionRecord>): Pair<Pair<Int, Int>, Pair<Int, Int>> {
        var yr = 0; var ys = 0; var mr = 0; var ms = 0
        val modelBy = entries.filter { it.source == source + MODEL }.groupBy { "${it.leagueId}|${it.date}|${it.home}|${it.away}" }
        for ((id, key) in choices) {
            val parts = id.split("|")
            if (parts.size < 5 || parts[0] != source) continue
            val game = "${parts[1]}|${parts[2]}|${parts[3]}|${parts[4]}"
            marks[PredictionRecord.idOf(parts[1], parts[2], parts[3], parts[4], source, key)]?.let { ys++; if (it.correct) yr++ }
            modelBy[game]?.firstNotNullOfOrNull { marks[it.id] }?.let { ms++; if (it.correct) mr++ }
        }
        return (yr to ys) to (mr to ms)
    }
}

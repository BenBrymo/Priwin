package com.predictengines.app.data

import com.predictengines.app.engine.KornersEngine
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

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

    /** Why the user chose a line: label to meaning. A game can have several; "Other" carries the user's own words ("Other: ..."). */
    val REASONS = listOf(
        "Home ground boost" to "The home team is stronger at home.",
        "Away team travels badly" to "The away team does worse away.",
        "Rising form" to "Recent games are better than the earlier ones.",
        "Falling form" to "Recent games are worse than the earlier ones.",
        "Clear room" to "The average sits well clear of the line.",
        "Narrow window" to "The clashing trend leaves too little room, so I picked a safer line.",
        "Opponent style" to "The opponent attacks or defends in a way that fits the line.",
        "Derby or big game" to "Rivalry or a big match changes the game.",
        "Strict or lenient referee" to "For the Cards and Booking points lists.",
        "Lineup news" to "An injury, suspension or rotation.",
        "Needs a result" to "Relegation, title or cup pressure.",
        "Tired team" to "A congested fixture list.",
        "Better price" to "The line pays better at my bookmaker.",
        "Gut feeling" to "No data reason.",
        "Other" to "Your own reason, typed in."
    )

    /** Set by the view model: (game id, reasons). */
    var onNotes: ((String, List<String>) -> Unit)? = null

    /** How each reason did: reason -> (right, settled) over the user's settled choices that carry it. */
    fun reasonRecord(choices: Map<String, String>, notes: Map<String, List<String>>, marks: Map<String, PredictionRecord>): Map<String, Pair<Int, Int>> {
        val out = LinkedHashMap<String, Pair<Int, Int>>()
        for ((id, key) in choices) {
            val reasons = notes[id].orEmpty()
            if (reasons.isEmpty()) continue
            val parts = id.split("|")
            if (parts.size < 5) continue
            val m = marks[PredictionRecord.idOf(parts[1], parts[2], parts[3], parts[4], parts[0], key)] ?: continue
            for (r in reasons.map { if (it.startsWith("Other")) "Other" else it }.distinct()) {
                val o = out[r] ?: (0 to 0)
                out[r] = (o.first + if (m.correct) 1 else 0) to (o.second + 1)
            }
        }
        return out
    }

    fun id(source: String, tp: TopPick) = "$source|${tp.leagueId}|${tp.date}|${tp.home}|${tp.away}"

    /** Games edited while the list's ranking is paused (Korners, Cards, Booking points). The list re-ranks when the edit is finished. */
    var pending by androidx.compose.runtime.mutableStateOf(setOf<String>())
    var onFinish: (() -> Unit)? = null
    fun paused(source: String) = source == ListPicksStore.KORNERS || source == ListPicksStore.CARDS || source == ListPicksStore.BOOKINGS

    fun unitOf(source: String) = if (source == ListPicksStore.BOOKINGS) 5.0 else 1.0

    /** Lines the user picked by hand (not offered by the model): game id -> how often each team's games passed the line when it was picked. */
    val custom = java.util.concurrent.ConcurrentHashMap<String, List<KornerTrend>>()
    /** Set by the view model: (list, game, selection key) for a line of the user's own. */
    var onChooseCustom: ((String, TopPick, String) -> Unit)? = null

    fun encode(l: List<KornerTrend>): String = org.json.JSONArray().also { a -> l.forEach { t ->
        a.put(org.json.JSONObject().put("k", t.key).put("l", t.label).put("h", t.k).put("n", t.n).put("t", t.note).put("e", t.near).put("a", t.avg).put("r", t.recent).put("b", t.early).put("c", t.recentN))
    } }.toString()

    fun decode(s: String): List<KornerTrend> = try {
        val a = org.json.JSONArray(s)
        (0 until a.length()).map { i -> a.getJSONObject(i).let { KornerTrend(it.getString("k"), it.getString("l"), it.getInt("h"), it.getInt("n"), it.getString("t"), it.getBoolean("e"), it.getDouble("a"), it.getDouble("r"), it.getDouble("b"), it.getInt("c")) } }
    } catch (e: Exception) { emptyList() }

    /** The pick rebuilt for the chosen selection, or null when the game has no such line. */
    fun apply(source: String, tp: TopPick, key: String): TopPick? {
        val own = custom[id(source, tp)]?.takeIf { l -> l.isNotEmpty() && l.all { it.key == key } }
        val o = KornersEngine.options(own ?: tp.pick.trends, emptySet(), 0, unitOf(source)).all.firstOrNull { it.key == key } ?: return null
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

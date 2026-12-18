package com.predictengines.app.data

import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * Kick-off times set by hand (Priwin). A fixtures file sometimes gives a whole round the time 00:00, which would make
 * the games look ended a couple of hours into the day. Only the time is changed: the game keeps its league, date and teams,
 * so its picks and results are never touched. Kept in the "flex_times" setting (in the backup and in the data pack).
 *
 * Keys: "league|date|home|away" for one game, "league|date|*" for every game of that league on that date that has no real time.
 */
object FixtureTimes {
    private val map = ConcurrentHashMap<String, String>()
    /** Set by the view model: reloads the lists after a change. */
    var onChanged: (() -> Unit)? = null

    fun loadSaved() {
        map.clear()
        try {
            val o = JSONObject(SlipLayout.load("flex_times").orEmpty().ifBlank { "{}" })
            for (k in o.keys()) map[k] = o.getString(k)
        } catch (e: Exception) { map.clear() }
    }

    /** A time that tells nothing: blank or 00:00. */
    fun unknown(time: String) = time.isBlank() || time.trim().let { it == "00:00" || it == "0:00" || it == "00:00:00" }

    private fun key(league: String, date: String, home: String, away: String) = "$league|$date|$home|$away"

    fun apply(league: String, f: Fixture): Fixture {
        if (map.isEmpty()) return f
        val t = map[key(league, f.date, f.homeTeam, f.awayTeam)]
            ?: (if (unknown(f.time)) map["$league|${f.date}|*"] else null)
            ?: return f
        return f.copy(time = t)
    }

    fun isEdited(league: String, date: String, home: String, away: String) = map.containsKey(key(league, date, home, away))

    fun valid(t: String) = Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(t.trim())

    private fun persist() {
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        SlipLayout.save("flex_times", o.toString())
    }

    /** Sets one game's time, or (wholeDay) the time of every game of the league on that date that has none. */
    fun set(league: String, date: String, home: String, away: String, time: String, wholeDay: Boolean) {
        val t = time.trim().let { if (it.length == 4) "0$it" else it }
        if (!valid(t)) return
        map[if (wholeDay) "$league|$date|*" else key(league, date, home, away)] = t
        persist()
        onChanged?.invoke()
    }

    fun reset(league: String, date: String, home: String, away: String) {
        map.remove(key(league, date, home, away))
        persist()
        onChanged?.invoke()
    }
}

package com.predictengines.app.data

import org.json.JSONObject
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/**
 * Date and kick-off time set by hand (Priwin). What the user types is the final answer for that game, like a typed score.
 * Each edit is kept against the game's date in the fixtures FILE, so it survives file updates; when the file shows the game
 * on the typed date, the edit simply agrees with it. Results are then found in the matches file by the usual
 * teams-within-3-days rule, counted from the typed date. Kept in "flex_times" (in the backup and the data pack).
 *
 * Keys: "league|fileDate|home|away" (raw fixtures-file names). Values: "date|time" (either part may be empty = unchanged).
 * Older values without "|" are a time. Older keys "league|date|*" set the time of games on that date that have none.
 */
object FixtureTimes {
    private val map = ConcurrentHashMap<String, String>()
    /** Set by the view model: reloads the lists after a change. */
    var onChanged: (() -> Unit)? = null
    /** The league whose dates were changed last (read by [onChanged]). */
    @Volatile var lastLeague: String = ""
    /** Set by the view model: shows a short message when a background save finishes. */
    var onSaved: ((Int) -> Unit)? = null
    /** Set by the view model: moves a game's picks, ticks and choices when its date changes (league, old date, new date, home, away as in the matches file). */
    var onMoved: ((String, String, String, String, String) -> Unit)? = null

    /** Set by the view model: the league open in the fixtures screen, and "move every game of it on a date". */
    var selectedLeagueId: () -> String? = { null }
    var moveWhole: ((String, String, String, String) -> Unit)? = null

    fun loadSaved() {
        map.clear()
        try {
            val o = JSONObject(SlipLayout.load("flex_times").orEmpty().ifBlank { "{}" })
            for (k in o.keys()) map[k] = o.getString(k)
        } catch (e: Exception) { map.clear() }
    }

    /** Changes whenever an edit changes: part of the league data's fingerprint, so saved league data is rebuilt. */
    fun stamp(): String = map.entries.sortedBy { it.key }.joinToString(";") { it.key + "=" + it.value }.hashCode().toString()

    /** A time that tells nothing: blank or 00:00. */
    fun unknown(time: String) = time.isBlank() || time.trim().let { it == "00:00" || it == "0:00" || it == "00:00:00" }

    private const val DROPPED = "!"

    /** A copy of a game that you removed in the Date check (a double in the fixtures file). */
    fun isDropped(league: String, f: Fixture) = map[key(league, f.date, f.homeTeam, f.awayTeam)] == DROPPED

    /** Leaves this copy out of the app; the file itself is not touched. [shownDate] is the date the app shows. */
    fun drop(league: String, shownDate: String, home: String, away: String) {
        val file = fileDateOf(league, shownDate, home, away)
        map[key(league, file, home, away)] = DROPPED
        persist()
        lastLeague = league
        onChanged?.invoke()
    }

    private fun key(league: String, date: String, home: String, away: String) = "$league|$date|$home|$away"
    private fun split(v: String): Pair<String, String> = if ('|' in v) v.substringBefore('|') to v.substringAfter('|') else "" to v

    /** The fixture as the app should see it: the typed date and time in place of the file's. */
    fun apply(league: String, f: Fixture): Fixture {
        if (map.isEmpty()) return f
        val own = map[key(league, f.date, f.homeTeam, f.awayTeam)]
        if (own == DROPPED) return f
        if (own != null) {
            val (d, t) = split(own)
            return f.copy(date = d.ifBlank { f.date }, time = t.ifBlank { f.time })
        }
        val grp = map["$league|${f.date}|*"]
        if (grp != null && unknown(f.time)) return f.copy(time = split(grp).second.ifBlank { f.time })
        return f
    }

    /** The game's date in the fixtures file, given the date the app shows (which may be a typed one). */
    fun fileDateOf(league: String, shownDate: String, home: String, away: String): String {
        if (map.containsKey(key(league, shownDate, home, away))) return shownDate
        val prefix = "$league|"
        for ((k, v) in map) {
            if (!k.startsWith(prefix) || !k.endsWith("|$home|$away")) continue
            if (split(v).first == shownDate) return k.removePrefix(prefix).substringBefore('|')
        }
        return shownDate
    }

    fun isEdited(league: String, shownDate: String, home: String, away: String) =
        map.containsKey(key(league, fileDateOf(league, shownDate, home, away), home, away))

    fun valid(t: String) = Regex("^([01]?\\d|2[0-3]):[0-5]\\d$").matches(t.trim())

    /** "2026-12-13" or "13/12/2026" (also 13-12-2026) as yyyy-MM-dd, or null. */
    fun parseDate(s: String): String? {
        val t = s.trim()
        return try {
            when {
                Regex("^\\d{4}-\\d{1,2}-\\d{1,2}$").matches(t) -> t.split('-').let { LocalDate.of(it[0].toInt(), it[1].toInt(), it[2].toInt()) }.toString()
                Regex("^\\d{1,2}[/.-]\\d{1,2}[/.-]\\d{4}$").matches(t) -> t.split('/', '.', '-').let { LocalDate.of(it[2].toInt(), it[1].toInt(), it[0].toInt()) }.toString()
                else -> null
            }
        } catch (e: Exception) { null }
    }

    private fun persist() {
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        SlipLayout.save("flex_times", o.toString())
    }

    private fun normTime(t: String) = t.trim().let { if (it.length == 4 && it[1] == ':') "0$it" else it }

    /** One game: [date] and [time] as typed (blank = leave as the file has it). [home]/[away] are the fixtures-file names; [mHome]/[mAway] the names in the matches file. */
    fun set(league: String, shownDate: String, home: String, away: String, mHome: String, mAway: String, date: String, time: String) {
        setMany(league, listOf(Game(shownDate, home, away, mHome, mAway)), date, time, onlyUnknownTime = false)
    }

    class Game(val shownDate: String, val home: String, val away: String, val mHome: String, val mAway: String, val shownTime: String = "")

    /** Several games at once (a whole round). The time is only given to games that have none when [onlyUnknownTime]. */
    fun setMany(league: String, games: List<Game>, date: String, time: String, onlyUnknownTime: Boolean) {
        val nd = date.trim().let { if (it.isBlank()) "" else parseDate(it) ?: return }
        val nt = normTime(time).let { if (it.isBlank()) "" else if (valid(it)) it else return }
        val moves = ArrayList<Pair<Game, String>>()
        for (g in games) {
            val file = fileDateOf(league, g.shownDate, g.home, g.away)
            val k = key(league, file, g.home, g.away)
            val old = map[k]?.let { split(it) } ?: ("" to "")
            val t = if (onlyUnknownTime && !unknown(g.shownTime)) old.second else nt.ifBlank { old.second }
            val d = nd.ifBlank { old.first }
            // an edit that says what the file says is no edit
            map[k] = "$d|$t"
            if (d.isNotBlank() && d != g.shownDate) moves += (g to d)
        }
        persist()
        for ((g, d) in moves) onMoved?.invoke(league, g.shownDate, d, g.mHome, g.mAway)
        lastLeague = league
        onChanged?.invoke()
    }

    fun reset(league: String, shownDate: String, home: String, away: String, mHome: String, mAway: String) {
        val file = fileDateOf(league, shownDate, home, away)
        val had = map.remove(key(league, file, home, away))
        persist()
        if (had != null && file != shownDate) onMoved?.invoke(league, shownDate, file, mHome, mAway)
        lastLeague = league
        onChanged?.invoke()
    }

    /** Same as [setMany] but off the main thread, so the screen never freezes while many games move. */
    fun setManyAsync(league: String, games: List<Game>, date: String, time: String, onlyUnknownTime: Boolean) {
        val list = games.toList()
        kotlin.concurrent.thread(name = "fixture-times") {
            try { setMany(league, list, date, time, onlyUnknownTime) } catch (e: Exception) { }
            onSaved?.invoke(list.size)
        }
    }

    fun setAsync(league: String, shownDate: String, home: String, away: String, mHome: String, mAway: String, date: String, time: String) =
        setManyAsync(league, listOf(Game(shownDate, home, away, mHome, mAway)), date, time, onlyUnknownTime = false)

    fun resetAsync(league: String, shownDate: String, home: String, away: String, mHome: String, mAway: String) {
        kotlin.concurrent.thread(name = "fixture-times") {
            try { reset(league, shownDate, home, away, mHome, mAway) } catch (e: Exception) { }
            onSaved?.invoke(1)
        }
    }

    /** Gives each game its own new date (and time when not blank), then saves and refreshes once. */
    fun setEach(league: String, items: List<Triple<Game, String, String>>, notify: Boolean = true) {
        val moves = ArrayList<Pair<Game, String>>()
        for ((g, date, time) in items) {
            val nd = parseDate(date) ?: continue
            val nt = normTime(time).let { if (it.isNotBlank() && valid(it)) it else "" }
            val file = fileDateOf(league, g.shownDate, g.home, g.away)
            val k = key(league, file, g.home, g.away)
            val oldTime = map[k]?.let { split(it).second } ?: ""
            map[k] = "$nd|${nt.ifBlank { oldTime }}"
            if (nd != g.shownDate) moves += (g to nd)
        }
        persist()
        for ((g, d) in moves) onMoved?.invoke(league, g.shownDate, d, g.mHome, g.mAway)
        lastLeague = league
        if (notify) onChanged?.invoke()
    }

    fun setEachAsync(league: String, items: List<Triple<Game, String, String>>) {
        val list = items.toList()
        kotlin.concurrent.thread(name = "fixture-times") {
            try { setEach(league, list) } catch (e: Exception) { }
            onSaved?.invoke(list.size)
        }
    }
}

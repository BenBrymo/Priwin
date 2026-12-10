package com.predictengines.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The picks that were on the weekly lists (Top 20 picks, Handicap, Over 1.5) while their game was still to be
 * played. They are written down the moment a list is built, so each one can be judged and reported after the game
 * even if the list changes later. Kept in list_picks.json (included in Backup & Restore).
 */
class ListPicksStore(context: Context) {

    data class Entry(
        val source: String,       // "Top 20", "Handicap" or "Over 1.5"
        val leagueId: String,
        val leagueName: String,
        val date: String,
        val home: String,
        val away: String,
        val key: String,
        val label: String,
        val group: String,
        val time: String = "",
        val homeDisplay: String = "",
        val awayDisplay: String = "",
        val strength: Double = 0.0,
        /** Who backed the pick and how confident each was, as (model, percent). */
        val backers: List<Pair<String, Double>> = emptyList(),
        val modelCount: Int = 3,
        /** Ids of the Kryptonite rules that flagged the fixture when the pick was written down; null = not recorded (older picks). */
        val krypto: List<String>? = null
    ) {
        val id: String get() = PredictionRecord.idOf(leagueId, date, home, away, source, key)
    }

    private val file = File(context.applicationContext.filesDir, "list_picks.json")

    // The file only changes when a pick is added (or a backup is restored), so it is parsed once and kept; its size and
    // time stamp tell when it changed. It used to be read and parsed again by every list that was composed.
    @Volatile private var memo: Pair<Pair<Long, Long>, Map<String, Entry>>? = null

    fun load(): Map<String, Entry> {
        val stamp = if (file.exists()) file.lastModified() to file.length() else -1L to -1L
        memo?.let { if (it.first == stamp) return it.second }
        val fresh = readFile()
        memo = stamp to fresh
        return fresh
    }

    private fun readFile(): Map<String, Entry> = try {
        if (!file.exists()) emptyMap() else {
            val arr = JSONArray(file.readText(Charsets.UTF_8))
            val out = LinkedHashMap<String, Entry>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val e = Entry(
                    o.getString("s"), o.getString("l"), o.getString("ln"), o.getString("d"),
                    o.getString("h"), o.getString("a"), o.getString("k"), o.getString("lb"), o.getString("g"),
                    o.optString("tm", ""),
                    o.optString("hd", ""), o.optString("ad", ""), o.optDouble("st", 0.0),
                    o.optJSONArray("bk")?.let { b ->
                        (0 until b.length()).map { i -> b.getJSONArray(i).let { x -> x.getString(0) to x.getDouble(1) } }
                    } ?: emptyList(),
                    o.optInt("mc", 3),
                    o.optJSONArray("kr")?.let { k -> (0 until k.length()).map { i -> k.getString(i) } }
                )
                out[e.id] = e
            }
            out
        }
    } catch (e: Exception) {
        emptyMap()
    }

    /** Adds [entries] to what is already written down. Returns true when something new was added. */
    fun add(entries: Collection<Entry>): Boolean {
        val all = LinkedHashMap(load())
        var changed = false
        for (e in entries) {
            val old = all[e.id]
            // A pick already written down is only filled in (time, names, strength) and never moved or removed.
            if (old == null || (old.time.isBlank() && e.time.isNotBlank()) || (old.backers.isEmpty() && e.backers.isNotEmpty()) ||
                (old.krypto == null && e.krypto != null)
            ) {
                all[e.id] = e; changed = true
            }
        }
        if (!changed) return false
        val arr = JSONArray()
        for (e in all.values) {
            arr.put(
                JSONObject().put("s", e.source).put("l", e.leagueId).put("ln", e.leagueName).put("d", e.date)
                    .put("h", e.home).put("a", e.away).put("k", e.key).put("lb", e.label).put("g", e.group).put("tm", e.time)
                    .put("hd", e.homeDisplay).put("ad", e.awayDisplay).put("st", e.strength).put("mc", e.modelCount)
                    .put("bk", JSONArray().also { b -> e.backers.forEach { (m, c) -> b.put(JSONArray().put(m).put(c)) } })
                    .also { j -> e.krypto?.let { k -> j.put("kr", JSONArray(k)) } }
            )
        }
        try {
            file.writeText(arr.toString(), Charsets.UTF_8)
        } catch (e: Exception) {
            return false
        }
        memo = (file.lastModified() to file.length()) to all
        return true
    }

    /** The recorded list picks of one game. */
    fun forGame(all: Map<String, Entry>, leagueId: String, date: String, home: String, away: String): List<Entry> {
        val prefix = "$leagueId|$date|$home|$away|"
        return all.values.filter { it.id.startsWith(prefix) }
    }

    companion object {
        const val TOP = "Top 20"
        const val HANDICAP = "Handicap"
        const val OVER15 = "Over 1.5"
        const val LOKI = "Loki"
        const val CORNERS = "Corners"
        /** What the list is called on screen: the Corners list holds the "under" lines, so it shows as Corners Under (its saved name stays "Corners" so past results keep counting). */
        fun label(source: String): String = if (source == CORNERS) "Corners Under" else source
        const val H1U15 = "1H Under 1.5"
        const val H1U25 = "1H Under 2.5"
        const val H1O05 = "1H Over 0.5"
        const val H2O05 = "2H Over 0.5"
        const val TEAM13 = "Team 1-3 goals"
        const val TEAMC65 = "Corners Over"
        const val TOTC115 = "Total corners U11.5"
        const val TRENDS = "Trends"
        val SOURCES = listOf(TOP, HANDICAP, OVER15, LOKI, CORNERS, H1U15, H1U25, H1O05, H2O05, TEAM13, TEAMC65, TRENDS)
        /** The lists the Trends tab groups its picks under, in the order they are shown. */
        val GROUPS = listOf(TOP, HANDICAP, OVER15, LOKI, CORNERS, H1U15, H1U25, H1O05, H2O05, TEAM13, TEAMC65)
    }
}

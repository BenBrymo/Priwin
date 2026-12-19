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
        val krypto: List<String>? = null,
        /** The flagged teams behind [krypto], as "ruleId|team"; null = not recorded. */
        val kryptoTeams: List<String>? = null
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

    /**
     * Read piece by piece (not as one big JSON tree) so a large file never fills the phone's memory; text that repeats
     * (list, league, market names) is shared between entries.
     */
    private fun readFile(): Map<String, Entry> = try {
        if (!file.exists()) emptyMap() else {
            val out = LinkedHashMap<String, Entry>()
            val pool = HashMap<String, String>()
            fun sh(v: String): String = pool.getOrPut(v) { v }
            android.util.JsonReader(java.io.InputStreamReader(java.io.FileInputStream(file), Charsets.UTF_8).buffered(64 * 1024)).use { r ->
                r.beginArray()
                while (r.hasNext()) {
                    var s = ""; var l = ""; var ln = ""; var d = ""; var h = ""; var a = ""; var k = ""; var lb = ""; var g = ""
                    var tm = ""; var hd = ""; var ad = ""; var st = 0.0; var mc = 3
                    var bk: MutableList<Pair<String, Double>>? = null
                    var kr: MutableList<String>? = null
                    var kt: MutableList<String>? = null
                    r.beginObject()
                    while (r.hasNext()) {
                        when (r.nextName()) {
                            "s" -> s = sh(r.nextString())
                            "l" -> l = sh(r.nextString())
                            "ln" -> ln = sh(r.nextString())
                            "d" -> d = sh(r.nextString())
                            "h" -> h = sh(r.nextString())
                            "a" -> a = sh(r.nextString())
                            "k" -> k = sh(r.nextString())
                            "lb" -> lb = sh(r.nextString())
                            "g" -> g = sh(r.nextString())
                            "tm" -> tm = sh(r.nextString())
                            "hd" -> hd = sh(r.nextString())
                            "ad" -> ad = sh(r.nextString())
                            "st" -> st = r.nextDouble()
                            "mc" -> mc = r.nextInt()
                            "bk" -> {
                                val list = ArrayList<Pair<String, Double>>()
                                r.beginArray()
                                while (r.hasNext()) { r.beginArray(); val m = sh(r.nextString()); val c = r.nextDouble(); r.endArray(); list += m to c }
                                r.endArray()
                                bk = list
                            }
                            "kr" -> {
                                val list = ArrayList<String>()
                                r.beginArray()
                                while (r.hasNext()) list += sh(r.nextString())
                                r.endArray()
                                kr = list
                            }
                            "kt" -> {
                                val list = ArrayList<String>()
                                r.beginArray()
                                while (r.hasNext()) list += sh(r.nextString())
                                r.endArray()
                                kt = list
                            }
                            else -> r.skipValue()
                        }
                    }
                    r.endObject()
                    val e = Entry(s, l, ln, d, h, a, k, lb, g, tm, hd, ad, st, bk ?: emptyList(), mc, kr, kt)
                    out[e.id] = e
                }
                r.endArray()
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
                (old.krypto == null && e.krypto != null) || (old.kryptoTeams == null && e.kryptoTeams != null)
            ) {
                all[e.id] = e; changed = true
            }
        }
        if (!changed) return false
        return save(all)
    }

    /** Removes every pick of the given lists from what is written down (used once, when a list is replaced). */
    fun removeSources(sources: Set<String>): Boolean {
        val all = load()
        val kept = all.filterValues { it.source !in sources }
        if (kept.size == all.size) return false
        return save(kept)
    }

    private fun save(all: Map<String, Entry>): Boolean {
        try {
            val tmp = File(file.parentFile, "list_picks.tmp")
            android.util.JsonWriter(java.io.OutputStreamWriter(java.io.FileOutputStream(tmp), Charsets.UTF_8).buffered(64 * 1024)).use { w ->
                w.beginArray()
                for (e in all.values) {
                    w.beginObject()
                    w.name("s").value(e.source).name("l").value(e.leagueId).name("ln").value(e.leagueName).name("d").value(e.date)
                    w.name("h").value(e.home).name("a").value(e.away).name("k").value(e.key).name("lb").value(e.label).name("g").value(e.group)
                    w.name("tm").value(e.time).name("hd").value(e.homeDisplay).name("ad").value(e.awayDisplay).name("st").value(e.strength).name("mc").value(e.modelCount.toLong())
                    w.name("bk").beginArray()
                    e.backers.forEach { (m, c) -> w.beginArray(); w.value(m); w.value(c); w.endArray() }
                    w.endArray()
                    e.krypto?.let { k -> w.name("kr").beginArray(); k.forEach { x -> w.value(x) }; w.endArray() }
                    e.kryptoTeams?.let { k -> w.name("kt").beginArray(); k.forEach { x -> w.value(x) }; w.endArray() }
                    w.endObject()
                }
                w.endArray()
            }
            if (!tmp.renameTo(file)) { file.delete(); if (!tmp.renameTo(file)) return false }
        } catch (e: Exception) {
            return false
        }
        memo = (file.lastModified() to file.length()) to all
        return true
    }

    /**
     * Moves one game's recorded picks of [from] to [to] (those whose key passes [only]). Used when the user picks another line
     * for a game: the model's own pick is kept under "<list> · model" so both can be compared. Returns true when something moved.
     */
    fun relabel(leagueId: String, date: String, home: String, away: String, from: String, to: String, only: (String) -> Boolean): Boolean {
        val all = LinkedHashMap(load())
        val prefix = "$leagueId|$date|$home|$away|$from|"
        val moving = all.values.filter { it.id.startsWith(prefix) && only(it.key) }
        if (moving.isEmpty()) return false
        for (e in moving) { all.remove(e.id); val m = e.copy(source = to); all[m.id] = m }
        return save(all)
    }

    /** The game moved to another date: its recorded picks follow it. Returns true when something moved. */
    fun rekey(leagueId: String, oldDate: String, newDate: String, home: String, away: String): Boolean {
        val all = LinkedHashMap(load())
        val prefix = "$leagueId|$oldDate|$home|$away|"
        val moving = all.values.filter { it.id.startsWith(prefix) }
        if (moving.isEmpty()) return false
        for (e in moving) { all.remove(e.id); val m = e.copy(date = newDate); all[m.id] = m }
        return save(all)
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
        const val UNDER35 = "Under 3.5"
        const val GOALSMIX = "Goals mix"
        const val OVER25 = "Over 2.5"
        const val UNDER25 = "Under 2.5"
        const val GG = "GG"
        const val WINDRAW = "Win or Draw"
        const val KORNERS = "Korners"
        const val CARDS = "Cards"
        const val BOOKINGS = "Booking points"
        const val TRENDS = "Trends"
        val SOURCES = listOf(TOP, HANDICAP, OVER15, LOKI, CORNERS, H1U15, H1U25, H1O05, H2O05, TEAM13, TEAMC65, UNDER35, OVER25, UNDER25, GOALSMIX, GG, WINDRAW, KORNERS, CARDS, BOOKINGS, TRENDS)
        /** The lists the Trends tab groups its picks under, in the order they are shown. */
        val GROUPS = listOf(TOP, HANDICAP, OVER15, LOKI, H1U25, TEAM13, UNDER35, OVER25, UNDER25, GG, WINDRAW, KORNERS, CARDS, BOOKINGS)
    }
}

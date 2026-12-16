package com.predictengines.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** A slip the user added to track: its games and picks as they were when added, plus an optional stake and odds. */
data class Bet(
    val id: String,
    val title: String,
    val source: String,
    val addedAt: Long,
    val legs: List<Leg>,
    val stake: Double? = null,
    val odds: Double? = null,
    /** How many lost picks the slip can take and still win (a flex win is paid like a normal win). */
    val flex: Int = 0
) {
    data class Leg(
        val leagueId: String, val leagueName: String, val date: String, val time: String,
        val home: String, val away: String, val homeDisplay: String, val awayDisplay: String,
        val key: String, val label: String,
        /** The list this pick was recorded under; blank = the bet's own list (combined bets hold picks from several lists). */
        val src: String = ""
    ) {
        /** The id the results are filed under. */
        fun markId(source: String) = PredictionRecord.idOf(leagueId, date, home, away, src.ifBlank { source }, key)
    }

    /** Right, lost and still waiting, from what has been recorded. */
    class Progress(val right: Int, val wrong: Int, val waiting: Int)

    fun progress(marks: Map<String, PredictionRecord>): Progress {
        var r = 0; var w = 0
        legs.forEach { l ->
            when (marks[l.markId(source)]?.correct) { true -> r++; false -> w++; null -> {} }
        }
        return Progress(r, w, legs.size - r - w)
    }

    enum class Status(val label: String) { RUNNING("Running"), WON("Won"), CLOSE("Close"), LOST("Lost") }

    /** Won = every pick landed. Lost = 3 or more lost. Close = finished (or past the point of winning) with 1-2 lost. */
    fun status(marks: Map<String, PredictionRecord>): Status {
        val p = progress(marks)
        if (flex > 0) return when {
            p.wrong > flex -> Status.LOST
            p.waiting > 0 -> Status.RUNNING
            else -> Status.WON
        }
        return when {
            p.wrong >= Slips.BAD_LOSSES -> Status.LOST
            p.waiting > 0 -> Status.RUNNING
            p.wrong == 0 -> Status.WON
            else -> Status.CLOSE
        }
    }

    /** Money result once known: a win pays stake x odds minus the stake; any lost pick loses the stake. Null while running or without stake and odds. */
    fun profit(marks: Map<String, PredictionRecord>): Double? {
        val s = stake ?: return null
        val p = progress(marks)
        return when {
            p.wrong > flex -> -s
            p.waiting == 0 && odds != null -> s * odds - s
            else -> null
        }
    }
}

/** Saves the user's tracked bets on the phone. */
class BetStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("bets", Context.MODE_PRIVATE)

    fun load(): List<Bet> = try {
        val a = JSONArray(prefs.getString("bets", "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val l = o.getJSONArray("legs")
            Bet(
                id = o.getString("id"), title = o.getString("title"), source = o.getString("source"), addedAt = o.getLong("at"),
                legs = (0 until l.length()).map { j ->
                    val g = l.getJSONObject(j)
                    Bet.Leg(
                        g.getString("l"), g.getString("ln"), g.getString("d"), g.getString("t"), g.getString("h"), g.getString("a"),
                        g.getString("hd"), g.getString("ad"), g.getString("k"), g.getString("lb"), g.optString("s", "")
                    )
                },
                stake = if (o.has("stake")) o.getDouble("stake") else null,
                odds = if (o.has("odds")) o.getDouble("odds") else null,
                flex = o.optInt("fx", 0)
            )
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun save(bets: List<Bet>) {
        val a = JSONArray()
        bets.forEach { b ->
            val o = JSONObject().put("id", b.id).put("title", b.title).put("source", b.source).put("at", b.addedAt)
            b.stake?.let { o.put("stake", it) }
            b.odds?.let { o.put("odds", it) }
            if (b.flex > 0) o.put("fx", b.flex)
            o.put("legs", JSONArray().also { arr ->
                b.legs.forEach { g ->
                    arr.put(
                        JSONObject().put("l", g.leagueId).put("ln", g.leagueName).put("d", g.date).put("t", g.time).put("h", g.home).put("a", g.away)
                            .put("hd", g.homeDisplay).put("ad", g.awayDisplay).put("k", g.key).put("lb", g.label).put("s", g.src)
                    )
                }
            })
            a.put(o)
        }
        prefs.edit().putString("bets", a.toString()).apply()
    }
}

package com.predictengines.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The finished pick lists Priwin Picks shows, saved on the phone so the next start can show them at once while the
 * fresh ones are worked out behind the scenes. A damaged or missing file is ignored, never fatal.
 */
class PicksSnapshot(context: Context) {
    private val file = File(context.applicationContext.filesDir, "picks_snapshot.json")

    class Saved(
        val top: List<TopPick>, val handicap: List<TopPick>, val corners: List<TopPick>, val trend: List<TopPick>,
        val rates: Map<String, Map<String, PerformanceReport.Tally>>,
        /** The other lists (Priwin only), by short name. */
        val more: Map<String, List<TopPick>> = emptyMap()
    )

    fun save(top: List<TopPick>, handicap: List<TopPick>, corners: List<TopPick>, trend: List<TopPick>, rates: Map<String, Map<String, PerformanceReport.Tally>>, more: Map<String, List<TopPick>> = emptyMap()) {
        try {
            val o = JSONObject()
                .put("top", picks(top)).put("hcp", picks(handicap)).put("cor", picks(corners)).put("trend", picks(trend))
            val r = JSONObject()
            rates.forEach { (list, m) ->
                val mo = JSONObject()
                m.forEach { (name, t) -> mo.put(name, JSONArray().put(t.correct).put(t.wrong)) }
                r.put(list, mo)
            }
            o.put("rates", r)
            o.put("more", JSONObject().also { m -> more.forEach { (k, v) -> m.put(k, picks(v)) } })
            val tmp = File(file.parentFile, "picks_snapshot.tmp")
            tmp.writeText(o.toString(), Charsets.UTF_8)
            if (!tmp.renameTo(file)) tmp.delete()
        } catch (e: Throwable) {
            // only a speed-up
        }
    }

    fun load(): Saved? = try {
        if (!file.exists()) null else {
            val o = JSONObject(file.readText(Charsets.UTF_8))
            val r = o.getJSONObject("rates")
            val rates = HashMap<String, Map<String, PerformanceReport.Tally>>()
            r.keys().forEach { list ->
                val mo = r.getJSONObject(list)
                val m = HashMap<String, PerformanceReport.Tally>()
                mo.keys().forEach { name -> val a = mo.getJSONArray(name); m[name] = PerformanceReport.Tally(a.getInt(0), a.getInt(1)) }
                rates[list] = m
            }
            val more = HashMap<String, List<TopPick>>()
            o.optJSONObject("more")?.let { m -> m.keys().forEach { k -> more[k] = read(m.getJSONArray(k)) } }
            Saved(read(o.getJSONArray("top")), read(o.getJSONArray("hcp")), read(o.getJSONArray("cor")), read(o.getJSONArray("trend")), rates, more)
        }
    } catch (e: Throwable) {
        try { file.delete() } catch (x: Throwable) { }
        null
    }

    /** Only the last two weeks are kept in the snapshot (it is just a quick start), which keeps the file small. */
    private fun picks(list: List<TopPick>): JSONArray {
        val a = JSONArray()
        val from = java.time.LocalDate.now().minusDays(14)
        list.filter { t -> DateUtils.parse(t.date)?.let { d -> !d.isBefore(from) } == true }.forEach { t ->
            val p = t.pick
            a.put(
                JSONObject()
                    .put("l", t.leagueId).put("ln", t.leagueName).put("d", t.date).put("t", t.time)
                    .put("hd", t.homeDisplay).put("ad", t.awayDisplay).put("h", t.home).put("a", t.away)
                    .put("k", p.key).put("lb", p.label).put("g", p.group)
                    .put("b", JSONArray().also { b -> p.backers.forEach { v -> b.put(JSONArray().put(v.model).put(v.confidence)) } })
                    .put("ag", JSONArray(p.against)).put("ab", JSONArray(p.abstain))
                    .put("mc", p.modelCount).put("s", p.strength).put("hit", p.hit).put("hs", p.hitSafe)
            )
        }
        return a
    }

    private fun strings(a: JSONArray): List<String> = (0 until a.length()).map { a.getString(it) }

    private fun read(a: JSONArray): List<TopPick> = (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        val b = o.getJSONArray("b")
        TopPick(
            leagueId = o.getString("l"), leagueName = o.getString("ln"), date = o.getString("d"), time = o.getString("t"),
            homeDisplay = o.getString("hd"), awayDisplay = o.getString("ad"), home = o.getString("h"), away = o.getString("a"),
            pick = ConsensusPick(
                key = o.getString("k"), label = o.getString("lb"), group = o.getString("g"),
                backers = (0 until b.length()).map { j -> val v = b.getJSONArray(j); ConsensusVote(v.getString(0), v.getDouble(1)) },
                against = strings(o.getJSONArray("ag")), abstain = strings(o.getJSONArray("ab")),
                modelCount = o.getInt("mc"), strength = o.getDouble("s"), hit = o.getDouble("hit"), hitSafe = o.getDouble("hs")
            )
        )
    }
}

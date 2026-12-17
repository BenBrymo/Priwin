package com.predictengines.app.data

import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * Priwin: choose which slips of a list are shared with Priwin Picks (and in the early pack). When every slip is on, the usual
 * rule applies (the first 50 games). When some are off, only the games of the slips left on are shared, with no 50 limit,
 * and each keeps its original slip number.
 */
object SlipSharing {
    /** [slips] are (original slip number, game keys). */
    data class Pub(val week: String, val total: Int, val slips: List<Pair<Int, List<String>>>)
    private data class Off(val week: String, val nums: Set<Int>, val keys: Set<String>)

    /** What Priwin Picks (and Priwin) read: the slips being shared when a selection is active. */
    val pub = mutableStateMapOf<String, Pub>()
    private val off = mutableStateMapOf<String, Off>()
    private val latest = HashMap<String, Pair<String, List<List<String>>>>()

    fun loadSaved() {
        pub.clear(); off.clear()
        try {
            val o = JSONObject(SlipLayout.load("flex_pub_slips").orEmpty().ifBlank { "{}" })
            for (src in o.keys()) {
                val e = o.getJSONObject(src)
                val s = e.getJSONArray("s")
                pub[src] = Pub(e.getString("w"), e.getInt("t"), (0 until s.length()).map { i ->
                    val x = s.getJSONObject(i); val k = x.getJSONArray("k")
                    x.getInt("i") to (0 until k.length()).map { k.getString(it) }
                })
            }
        } catch (e: Exception) { pub.clear() }
        try {
            val o = JSONObject(SlipLayout.load("flex_share").orEmpty().ifBlank { "{}" })
            for (src in o.keys()) {
                val e = o.getJSONObject(src)
                val n = e.getJSONArray("n"); val k = e.getJSONArray("k")
                off[src] = Off(e.getString("w"), (0 until n.length()).map { n.getInt(it) }.toSet(), (0 until k.length()).map { k.getString(it) }.toSet())
            }
        } catch (e: Exception) { off.clear() }
    }

    fun current(source: String, week: String): Pub? = pub[source]?.takeIf { it.week == week }

    fun isOff(source: String, week: String, number: Int) = off[source]?.let { it.week == week && number in it.nums } == true
    fun anyOff(source: String, week: String) = off[source]?.let { it.week == week && it.nums.isNotEmpty() } == true

    /** Game keys of the slips switched off this week (used by the early pack). */
    fun offKeys(source: String, week: String): Set<String> = off[source]?.takeIf { it.week == week && it.nums.isNotEmpty() }?.keys ?: emptySet()

    fun setOff(source: String, week: String, number: Int, value: Boolean) {
        val cur = off[source]?.takeIf { it.week == week }
        val nums = (cur?.nums ?: emptySet()).let { if (value) it + number else it - number }
        off[source] = Off(week, nums, cur?.keys ?: emptySet())
        rebuild(source)
    }

    /** Called while a list's slips are on screen in Priwin, so the shared slips follow any change to the slips. */
    fun sync(source: String, week: String, parts: List<List<String>>) {
        if (latest[source] == (week to parts)) return
        latest[source] = week to parts
        rebuild(source)
    }

    private fun rebuild(source: String) {
        val (week, parts) = latest[source] ?: return
        val o = off[source]?.takeIf { it.week == week }
        val nums = o?.nums ?: emptySet()
        val offKeys = parts.withIndex().filter { (i, _) -> (i + 1) in nums }.flatMap { it.value }.toSet()
        val before = Triple(pub[source], off[source]?.keys, off[source]?.week)
        if (nums.isEmpty()) pub.remove(source)
        else pub[source] = Pub(week, parts.size, parts.withIndex().filter { (i, _) -> (i + 1) !in nums }.map { (i, p) -> (i + 1) to p })
        if (o != null) off[source] = Off(week, nums, offKeys) else off.remove(source)
        if (before == Triple(pub[source], off[source]?.keys, off[source]?.week)) return
        val p = JSONObject()
        pub.forEach { (src, v) ->
            p.put(src, JSONObject().put("w", v.week).put("t", v.total).put("s", JSONArray().also { a ->
                v.slips.forEach { (i, k) -> a.put(JSONObject().put("i", i).put("k", JSONArray(k))) }
            }))
        }
        SlipLayout.save("flex_pub_slips", p.toString())
        val f = JSONObject()
        off.forEach { (src, v) -> if (v.nums.isNotEmpty()) f.put(src, JSONObject().put("w", v.week).put("n", JSONArray(v.nums.toList())).put("k", JSONArray(v.keys.toList()))) }
        SlipLayout.save("flex_share", f.toString())
    }
}

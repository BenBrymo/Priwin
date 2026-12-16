package com.predictengines.app.data

import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONArray
import org.json.JSONObject

/**
 * A slip arrangement made by hand in Priwin: how many slips a list's week is cut into, which games are in each, in what order,
 * and which games are left out. It is saved per list and per week, goes out with the data pack, and Priwin Picks shows the same.
 */
object SlipLayout {
    /** [slips] and [out] hold game keys (see [keyOf]). */
    data class Layout(val week: String, val slips: List<List<String>>, val out: List<String>)

    val layouts = mutableStateMapOf<String, Layout>()
    /** Lists whose slips are being edited right now (Priwin only). */
    val editing = mutableStateMapOf<String, Boolean>()

    var load: (String) -> String? = { null }
    var save: (String, String) -> Unit = { _, _ -> }

    fun keyOf(tp: TopPick) = "${tp.leagueId}|${tp.date}|${tp.home}|${tp.away}"

    fun loadSaved() {
        layouts.clear()
        try {
            val o = JSONObject(load("flex_layout").orEmpty().ifBlank { "{}" })
            for (src in o.keys()) {
                val e = o.getJSONObject(src)
                val s = e.getJSONArray("s")
                layouts[src] = Layout(
                    e.getString("w"),
                    (0 until s.length()).map { i -> s.getJSONArray(i).let { a -> (0 until a.length()).map { a.getString(it) } } },
                    e.getJSONArray("o").let { a -> (0 until a.length()).map { a.getString(it) } }
                )
            }
        } catch (e: Exception) { layouts.clear() }
    }

    private fun persist() {
        val o = JSONObject()
        layouts.forEach { (src, l) ->
            o.put(src, JSONObject().put("w", l.week)
                .put("s", JSONArray().also { a -> l.slips.forEach { s -> a.put(JSONArray(s)) } })
                .put("o", JSONArray(l.out)))
        }
        save("flex_layout", o.toString())
    }

    /** The arrangement for this list, only when it was made for this week. */
    fun current(source: String, week: String): Layout? = layouts[source]?.takeIf { it.week == week }

    fun put(source: String, l: Layout) { layouts[source] = l; persist() }
    fun reset(source: String) { layouts.remove(source); persist() }

    /** The legs of each slip in the arranged order, and the legs left out. Games the arrangement doesn't know go on the last slip. */
    fun arrange(l: Layout, legs: List<Slips.Leg>): Pair<List<List<Slips.Leg>>, List<Slips.Leg>> {
        val byKey = legs.associateBy { keyOf(it.pick) }
        val used = HashSet<String>()
        val slips = l.slips.map { ks -> ks.mapNotNull { byKey[it] }.filter { used.add(keyOf(it.pick)) } }.toMutableList()
        val out = l.out.mapNotNull { byKey[it] }.filter { used.add(keyOf(it.pick)) }
        val rest = legs.filter { keyOf(it.pick) !in used }
        if (slips.isEmpty()) slips.add(rest) else slips[slips.lastIndex] = slips.last() + rest
        return slips to out
    }

    // ---- edits (each returns the new arrangement; the caller saves it with put) ----------------

    private fun without(l: Layout, key: String) = l.copy(slips = l.slips.map { it - key }, out = l.out - key)

    fun moveTo(l: Layout, key: String, toSlip: Int): Layout {
        val b = without(l, key)
        return if (toSlip < 0) b.copy(out = b.out + key)
        else b.copy(slips = b.slips.mapIndexed { i, s -> if (i == toSlip) s + key else s })
    }

    fun shift(l: Layout, slip: Int, key: String, delta: Int): Layout {
        val s = l.slips.getOrNull(slip)?.toMutableList() ?: return l
        val i = s.indexOf(key)
        val j = i + delta
        if (i < 0 || j < 0 || j > s.lastIndex) return l
        s[i] = s[j].also { s[j] = s[i] }
        return l.copy(slips = l.slips.mapIndexed { k, x -> if (k == slip) s else x })
    }

    /** Is this game removed from its list (for the week of its date)? */
    fun isOut(source: String, tp: TopPick): Boolean {
        val l = layouts[source] ?: return false
        return l.out.isNotEmpty() && keyOf(tp) in l.out && ReportBuilder.weekStartOf(tp.date)?.toString() == l.week
    }

    /** Cuts the games (in their order) into slips of the given sizes. */
    fun cut(keys: List<String>, counts: List<Int>): List<List<String>> {
        var i = 0
        return counts.map { n -> keys.subList(i, i + n).also { i += n } }
    }

    fun addSlip(l: Layout) = l.copy(slips = l.slips + listOf(emptyList<String>()))

    /** Removes a slip; its games join the slip before it (or after it, for the first slip). */
    fun removeSlip(l: Layout, slip: Int): Layout {
        if (l.slips.size <= 1 || slip !in l.slips.indices) return l
        val target = if (slip > 0) slip - 1 else 1
        val moved = l.slips[slip]
        val rest = l.slips.mapIndexed { i, s -> if (i == target) s + moved else s }.filterIndexed { i, _ -> i != slip }
        return l.copy(slips = rest)
    }
}

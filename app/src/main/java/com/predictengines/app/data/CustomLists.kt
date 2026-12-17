package com.predictengines.app.data

import androidx.compose.runtime.mutableStateMapOf
import com.predictengines.app.engine.ConsensusEngine
import com.predictengines.app.viewmodel.AppUiState
import org.json.JSONArray
import org.json.JSONObject

/**
 * Copies of a list's slips that are edited by hand in Priwin: each game can swap its market for another of the same kind
 * (an Over for another Over, an Under for another Under...). A copy is its own list: it can be split and flexed like any list,
 * it is written down and judged like any list, and it can be shared with Priwin Picks.
 */
object CustomLists {
    /** [picks] are (game key, market key) pairs in list order; [source] is the list it was copied from. */
    data class Copy(val id: String, val name: String, val source: String, val week: String, val shared: Boolean, val picks: List<Pair<String, String>>)

    val copies = mutableStateMapOf<String, Copy>()
    var onChange: () -> Unit = {}

    val NAME_IDEAS = listOf("Safer mix", "Brymo's edit", "Smart swap", "Benbrymo special", "Sure-ish slips")

    fun sourceOf(id: String) = "Copy:$id"
    fun isCopy(source: String) = source.startsWith("Copy:")
    fun byId(source: String): Copy? = copies[source.removePrefix("Copy:")]

    // ---- saving ------------------------------------------------------------------------------

    private fun json(list: Collection<Copy>): String {
        val o = JSONObject()
        list.forEach { c ->
            o.put(c.id, JSONObject().put("n", c.name).put("s", c.source).put("w", c.week).put("sh", c.shared)
                .put("p", JSONArray().also { a -> c.picks.forEach { (g, m) -> a.put(JSONArray().put(g).put(m)) } }))
        }
        return o.toString()
    }

    /** Priwin reads all copies; Priwin Picks reads only the shared ones that came in the data pack. */
    fun loadSaved() {
        copies.clear()
        try {
            val o = JSONObject(SlipLayout.load(if (com.predictengines.app.BuildConfig.LITE) "flex_copies_pub" else "flex_copies").orEmpty().ifBlank { "{}" })
            for (id in o.keys()) {
                val e = o.getJSONObject(id)
                val p = e.getJSONArray("p")
                copies[id] = Copy(id, e.getString("n"), e.getString("s"), e.getString("w"), e.optBoolean("sh", false),
                    (0 until p.length()).map { i -> p.getJSONArray(i).let { it.getString(0) to it.getString(1) } })
            }
        } catch (e: Exception) { copies.clear() }
    }

    private fun persist() { SlipLayout.save("flex_copies", json(copies.values)) }

    /** Writes the shared copies for the data pack (Priwin only). */
    fun publish() { SlipLayout.save("flex_copies_pub", json(copies.values.filter { it.shared })) }

    fun create(name: String, source: String, week: String, games: List<Pair<String, String>>): Copy {
        val c = Copy(System.currentTimeMillis().toString(36), name.trim().ifBlank { "My copy" }.take(30), source, week, false, games)
        copies[c.id] = c; persist(); onChange()
        return c
    }

    fun put(c: Copy) { copies[c.id] = c; persist(); onChange() }

    fun delete(id: String) {
        val src = sourceOf(id)
        copies.remove(id); persist()
        SlipLayout.reset(src)
        FlexPlan.setManual(src, null)
        for (i in 0..12) FlexPlan.setManual("$src#$i", null)
    }

    fun setMarket(c: Copy, gameKey: String, market: String) =
        put(c.copy(picks = c.picks.map { if (it.first == gameKey) it.first to market else it }))

    // ---- markets of the same kind ------------------------------------------------------------

    private val LINE = Regex("^([A-Z]+_(?:[HA]_)?)?([OU])([0-9]+(?:\\.[0-9]+)?)$")
    private val RESULT = listOf("1", "1X", "X", "X2", "2", "12")

    fun labelOf(key: String, home: String, away: String): String {
        val m = LINE.matchEntire(key)
        if (m != null && m.groupValues[1].isNotEmpty()) {
            val dir = if (m.groupValues[2] == "O") "over" else "under"
            val line = m.groupValues[3]
            when (m.groupValues[1]) {
                "K_" -> return "Cards $dir $line"
                "P_" -> return "Booking points $dir $line"
                "KC_H_" -> return "$home cards $dir $line"
                "KC_A_" -> return "$away cards $dir $line"
                "PC_H_" -> return "$home booking points $dir $line"
                "PC_A_" -> return "$away booking points $dir $line"
            }
        }
        return when (key) {
            "TG_H" -> "$home to score 1-3 goals"
            "TG_A" -> "$away to score 1-3 goals"
            else -> ConsensusEngine.label(key, home, away)
        }
    }

    /** The markets this game's pick can be swapped for: only ones of the same kind. Empty when it can't be changed (e.g. a handicap). */
    fun options(tp: TopPick): List<Pair<String, String>> {
        val key = tp.pick.key
        val h = tp.homeDisplay
        val a = tp.awayDisplay
        val keys: List<String> = when {
            key in RESULT -> RESULT
            key == "BTTS_Y" || key == "BTTS_N" -> listOf("BTTS_Y", "BTTS_N")
            key == "TG_H" || key == "TG_A" -> listOf("TG_H", "TG_A")
            else -> {
                val m = LINE.matchEntire(key) ?: return emptyList()
                val prefix = m.groupValues[1]
                val dir = m.groupValues[2]
                val raw = m.groupValues[3]
                val line = raw.toDouble()
                val lines = if (prefix.isEmpty()) (if (dir == "O") listOf(0.5, 1.5, 2.5, 3.5, 4.5) else listOf(1.5, 2.5, 3.5, 4.5, 5.5))
                else { val step = if (prefix.startsWith("P")) 10.0 else 1.0; (-3..3).map { line + it * step }.filter { it > 0 } }
                lines.map { l -> prefix + dir + (if (raw.contains('.')) l.toString() else l.toInt().toString()) }
            }
        }
        return keys.map { it to labelOf(it, h, a) }
    }

    // ---- the copy as picks -------------------------------------------------------------------

    /** The copy's games as picks, in its order. A game's changed market gets the percentage of any list that has that market for it, else 0 ("your pick"). */
    fun picksOf(state: AppUiState, c: Copy): List<TopPick> {
        val pool = (listOf(c.source) + LiteLists.ALL.map { it.second }.filter { it != c.source }).flatMap { LiteLists.picksOf(state, it) }
        val base = HashMap<String, TopPick>()
        for (tp in pool) base.putIfAbsent(SlipLayout.keyOf(tp), tp)
        return c.picks.mapNotNull { (g, market) ->
            val tp = base[g] ?: return@mapNotNull null
            if (market == tp.pick.key) tp
            else {
                val conf = pool.firstOrNull { SlipLayout.keyOf(it) == g && it.pick.key == market }?.pick?.backers?.map { it.confidence }?.average()?.takeIf { !it.isNaN() } ?: 0.0
                tp.copy(pick = ConsensusPick(
                    key = market, label = labelOf(market, tp.homeDisplay, tp.awayDisplay), group = ConsensusEngine.category(market),
                    backers = listOf(ConsensusVote("Your pick", conf)), against = emptyList(), abstain = emptyList(), modelCount = 1, strength = conf
                ))
            }
        }
    }
}

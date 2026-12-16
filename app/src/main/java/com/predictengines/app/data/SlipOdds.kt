package com.predictengines.app.data

import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONObject

/**
 * The total odds of a slip from Sportybet, entered in Priwin and shared with Priwin Picks in the data pack. Each is tied to the
 * slip's exact games, so rearranging a slip leaves its old odds behind instead of showing wrong ones.
 */
object SlipOdds {
    val odds = mutableStateMapOf<String, Double>()

    fun keyOf(source: String, games: List<TopPick>): String =
        source + "|" + games.map { SlipLayout.keyOf(it) }.sorted().joinToString("|").hashCode().toString(16)

    fun loadSaved() {
        odds.clear()
        try {
            val o = JSONObject(SlipLayout.load("flex_odds").orEmpty().ifBlank { "{}" })
            for (k in o.keys()) odds[k] = o.getDouble(k)
        } catch (e: Exception) { odds.clear() }
    }

    fun set(key: String, value: Double?) {
        if (value == null) odds.remove(key) else odds[key] = value
        val o = JSONObject()
        odds.forEach { (k, v) -> o.put(k, v) }
        SlipLayout.save("flex_odds", o.toString())
    }
}

package com.predictengines.app.data

import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONObject

/**
 * Sportybet booking codes entered in Priwin and shared with Priwin Picks in the data pack. Like the odds, each code is tied to the
 * slip's exact games, so it disappears when the slip changes instead of pointing at the wrong games.
 */
object SlipCodes {
    val codes = mutableStateMapOf<String, String>()

    fun loadSaved() {
        codes.clear()
        try {
            val o = JSONObject(SlipLayout.load("flex_codes").orEmpty().ifBlank { "{}" })
            for (k in o.keys()) codes[k] = o.getString(k)
        } catch (e: Exception) { codes.clear() }
    }

    fun set(key: String, value: String) {
        val v = value.trim().uppercase().filter { it.isLetterOrDigit() }.take(20)
        if (v.isEmpty()) codes.remove(key) else codes[key] = v
        val o = JSONObject()
        codes.forEach { (k, c) -> o.put(k, c) }
        SlipLayout.save("flex_codes", o.toString())
    }
}

package com.predictengines.app.ui.lite

import androidx.compose.runtime.mutableStateMapOf
import com.predictengines.app.data.LiteLists
import com.predictengines.app.data.SlipLayout
import com.predictengines.app.ui.lite.weekRanked
import com.predictengines.app.viewmodel.AppUiState
import org.json.JSONArray
import org.json.JSONObject

/** The games Priwin chose for each list's coming week (at most 50, in its order). Priwin Picks shows exactly these. */
object PublishedTop {
    data class Entry(val week: String, val keys: List<String>)

    val map = mutableStateMapOf<String, Entry>()

    fun loadSaved() {
        map.clear()
        try {
            val o = JSONObject(SlipLayout.load("flex_top50").orEmpty().ifBlank { "{}" })
            for (src in o.keys()) {
                val e = o.getJSONObject(src)
                map[src] = Entry(e.getString("w"), e.getJSONArray("k").let { a -> (0 until a.length()).map { a.getString(it) } })
            }
        } catch (e: Exception) { map.clear() }
    }

    fun current(source: String, week: String): Entry? = map[source]?.takeIf { it.week == week }

    /** Priwin: works out the 50 for every list from what it shows now, and saves them so the data pack carries them. */
    fun refresh(state: AppUiState) {
        val o = JSONObject()
        for ((_, source) in LiteLists.ALL) {
            val ranked = weekRanked(LiteLists.picksOf(state, source), source)
            if (ranked.isEmpty()) continue
            val week = com.predictengines.app.data.ReportBuilder.weekStartOf(ranked.first().second.date)?.toString() ?: continue
            o.put(source, JSONObject().put("w", week).put("k", JSONArray(ranked.map { SlipLayout.keyOf(it.second) })))
        }
        SlipLayout.save("flex_top50", o.toString())
    }
}

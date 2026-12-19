package com.predictengines.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONObject
import java.time.LocalDate

/**
 * Priwin stamps each data pack with the week it was made for and whether it is the Monday pack (part 1) or the Thursday pack
 * (part 2). Priwin Picks keeps the slips locked on Thursday until the part 2 pack of this week has really arrived,
 * so the countdown ending never shows last week's or half-made slips.
 */
object PackStamp {
    // watched by the screens, so the slips unlock the moment a new pack lands
    var week: String? by mutableStateOf(null)
    var part: Int by mutableIntStateOf(0)

    fun loadSaved() {
        week = null; part = 0
        try {
            val s = SlipLayout.load("flex_stamp").orEmpty()
            if (s.isNotBlank()) { val o = JSONObject(s); week = o.getString("w"); part = o.getInt("p") }
        } catch (e: Exception) { week = null; part = 0 }
    }

    /** Priwin: writes the stamp for a pack made today. */
    fun write(today: LocalDate = LocalDate.now()) {
        val p = if (thursdayOn(today)) 2 else 1
        SlipLayout.save("flex_stamp", JSONObject().put("w", EarlyPack.weekId(today)).put("p", p).toString())
    }

    /** Priwin: true once you pressed "Publish Thursday pack" for this week. It switches itself off in a new week. */
    fun thursdayOn(today: LocalDate = LocalDate.now()): Boolean = SlipLayout.load("flex_thu_on").orEmpty() == EarlyPack.weekId(today)

    fun setThursday(on: Boolean, today: LocalDate = LocalDate.now()) {
        SlipLayout.save("flex_thu_on", if (on) EarlyPack.weekId(today) else "")
    }

    /** True only when the pack in hand is the Thursday pack of [thisWeek]. A pack with no stamp stays locked. */
    fun thursdayReady(thisWeek: String): Boolean = week == thisWeek && part == 2
}

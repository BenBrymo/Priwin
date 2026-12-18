package com.predictengines.app.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.predictengines.app.ui.lite.weekRanked
import com.predictengines.app.viewmodel.AppUiState
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Priwin: copies of every list's slips, kept so Monday's early lists and Thursday's updated lists can be compared.
 * Saved automatically each time the data pack is published (part 1 = Monday, part 2 = Thursday), and by hand with "Save this slip"
 * (part 0). Kept in the "flex_saved" setting, which is part of the Priwin backup but not of the public data pack.
 */
object SlipSnapshots {
    data class Game(val league: String, val date: String, val home: String, val away: String, val homeShown: String, val awayShown: String, val key: String, val label: String) {
        val id get() = "$league|$date|$home|$away"
    }
    /** [part]: 1 Monday, 2 Thursday, 0 saved by hand. [slips] hold the games of each slip, in order. */
    data class Snap(val week: String, val part: Int, val source: String, val savedAt: String, val title: String, val slips: List<List<Game>>) {
        val id get() = "$week|$part|$source" + if (part == 0) "|$savedAt" else ""
        val games get() = slips.flatten()
    }

    var items by mutableStateOf(listOf<Snap>())
        private set

    private const val KEEP_WEEKS = 5
    private const val KEEP_MANUAL = 40

    fun loadSaved() {
        items = try {
            val a = JSONArray(SlipLayout.load("flex_saved").orEmpty().ifBlank { "[]" })
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val s = o.getJSONArray("s")
                Snap(o.getString("w"), o.getInt("p"), o.getString("src"), o.getString("t"), o.optString("n", ""),
                    (0 until s.length()).map { j ->
                        val g = s.getJSONArray(j)
                        (0 until g.length()).map { k -> g.getJSONArray(k).let { x -> Game(x.getString(0), x.getString(1), x.getString(2), x.getString(3), x.getString(4), x.getString(5), x.getString(6), x.getString(7)) } }
                    })
            }
        } catch (e: Exception) { emptyList() }
    }

    private fun persist(list: List<Snap>) {
        val a = JSONArray()
        list.forEach { s ->
            a.put(JSONObject().put("w", s.week).put("p", s.part).put("src", s.source).put("t", s.savedAt).put("n", s.title).put("s", JSONArray().also { sa ->
                s.slips.forEach { sl -> sa.put(JSONArray().also { ga -> sl.forEach { g -> ga.put(JSONArray(listOf(g.league, g.date, g.home, g.away, g.homeShown, g.awayShown, g.key, g.label))) } }) }
            }))
        }
        SlipLayout.save("flex_saved", a.toString())
    }

    private fun put(snaps: List<Snap>) {
        val ids = snaps.map { it.id }.toSet()
        var all = items.filter { it.id !in ids } + snaps
        val weeks = all.filter { it.part != 0 }.map { it.week }.distinct().sortedDescending().take(KEEP_WEEKS).toSet()
        val manual = all.filter { it.part == 0 }.sortedByDescending { it.savedAt }.take(KEEP_MANUAL).toSet()
        all = all.filter { if (it.part == 0) it in manual else it.week in weeks }
        items = all
        persist(all)
    }

    fun remove(id: String) { val all = items.filter { it.id != id }; items = all; persist(all) }

    private fun gameOf(tp: TopPick) = Game(tp.leagueId, tp.date, tp.home, tp.away, tp.homeDisplay, tp.awayDisplay, tp.pick.key, tp.pick.label.substringBefore(" · "))

    /** Called when the data pack is published: saves what every list's slips look like now, as Monday's or Thursday's copy. */
    fun autoSave(state: AppUiState, today: LocalDate = LocalDate.now()) {
        val part = if (today.dayOfWeek.value >= DayOfWeek.THURSDAY.value) 2 else 1
        val now = java.time.LocalDateTime.now().toString().take(16)
        val out = ArrayList<Snap>()
        for ((_, source) in LiteLists.ALL) {
            try {
                val ranked = weekRanked(LiteLists.picksOf(state, source), source)
                if (ranked.isEmpty()) continue
                val seen = HashSet<String>()
                val legs = ranked.filter { (_, tp) -> seen.add(SlipLayout.keyOf(tp)) }.map { (rank, tp) -> Slips.Leg(rank, tp, null, null) }
                val week = ReportBuilder.weekStartOf(legs.first().pick.date)?.toString() ?: continue
                val pub = SlipSharing.current(source, week)
                val parts: List<List<Slips.Leg>> = if (pub != null) {
                    val by = legs.associateBy { SlipLayout.keyOf(it.pick) }
                    pub.slips.map { (_, ks) -> ks.mapNotNull { by[it] } }
                } else {
                    var f = 0
                    val auto = FlexPlan.sizes(legs.size).map { n -> legs.subList(f, f + n).also { f += n } }
                    SlipLayout.current(source, week)?.let { SlipLayout.arrange(it, legs).first } ?: auto
                }
                val slips = parts.filter { it.isNotEmpty() }.map { p -> p.map { gameOf(it.pick) } }
                if (slips.isNotEmpty()) out += Snap(week, part, source, now, "", slips)
            } catch (e: Exception) { }
        }
        if (out.isNotEmpty()) put(out)
    }

    /** "Save this slip": keeps one slip as it is now. */
    fun saveSlip(source: String, number: Int, legs: List<TopPick>) {
        if (legs.isEmpty()) return
        val week = ReportBuilder.weekStartOf(legs.first().date)?.toString() ?: return
        val now = java.time.LocalDateTime.now().toString().take(19)
        put(listOf(Snap(week, 0, source, now, "Slip $number", listOf(legs.map { gameOf(it) }))))
    }

    // ---- reading ---------------------------------------------------------------------------------

    fun correct(state: AppUiState, source: String, g: Game): Boolean? =
        state.marks[PredictionRecord.idOf(g.league, g.date, g.home, g.away, source, g.key)]?.correct

    /** Right, wrong and still waiting. */
    fun tally(state: AppUiState, s: Snap): Triple<Int, Int, Int> {
        var r = 0; var w = 0; var p = 0
        s.games.forEach { g -> when (correct(state, s.source, g)) { true -> r++; false -> w++; null -> p++ } }
        return Triple(r, w, p)
    }

    class Diff(val removed: List<Game>, val added: List<Game>, val changed: List<Pair<Game, Game>>, val same: Int)

    /** Monday against Thursday: games only on Monday, only on Thursday, and games whose pick changed. */
    fun diff(mon: Snap, thu: Snap): Diff {
        val m = mon.games.associateBy { it.id }
        val t = thu.games.associateBy { it.id }
        val removed = m.filterKeys { it !in t }.values.toList()
        val added = t.filterKeys { it !in m }.values.toList()
        val changed = m.mapNotNull { (id, g) -> t[id]?.takeIf { it.key != g.key }?.let { g to it } }
        val same = m.count { (id, g) -> t[id]?.key == g.key }
        return Diff(removed, added, changed, same)
    }
}

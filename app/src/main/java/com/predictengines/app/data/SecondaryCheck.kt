package com.predictengines.app.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Checks a "secondary" results file (the early, reduced data) against the main matches file of a league.
 * It never changes either file. It only links team names, compares games, and remembers which score
 * you want when the two files disagree (the main file by default).
 */
object SecondaryCheck {

    /** Set by the view model. Small text settings, saved under the "sec_" prefix. */
    var load: (String) -> String? = { null }
    var save: (String, String) -> Unit = { _, _ -> }
    var mainMatches: (League) -> List<Match> = { emptyList() }

    /** Same game, dates this close (days) are treated as the same game with no warning. */
    const val SAME_DAYS = 2
    /** Same pairing further apart than this is not the same game (another season). */
    const val FAR_DAYS = 45
    /** Same teams and same score this close (days) is one game, even when the dates disagree. */
    const val SAME_SCORE_DAYS = 30

    enum class Kind(val label: String) {
        MATCH("Match"),
        SCORE("Score differs"),
        DATE("Date differs"),
        ONLY_SEC("Only in secondary"),
        DUP("Duplicate in main"),
        ONLY_MAIN("Only in main")
    }

    data class Row(
        val kind: Kind,
        val key: String,
        val home: String,
        val away: String,
        val mainDate: String?,
        val secDate: String?,
        val mainScore: String?,
        val secScore: String?,
        val days: Int = 0,
        /** The secondary file's game, with team names as the main file spells them. */
        val sec: Match? = null,
        /** Main date minus secondary date, in days (positive = the main file is later). */
        val shift: Int = 0
    )

    data class Result(
        val rows: List<Row>,
        /** Secondary names that still have no main team. */
        val unlinked: List<String>,
        /** Secondary name -> main name, auto and saved together. */
        val links: Map<String, String>,
        val autoLinks: Set<String>,
        val skippedGames: Int,
        val secFrom: String?,
        val secTo: String?,
        /** Set when many games are off by the same number of days. */
        val shiftNote: String? = null
    )

    // ---- saved links and choices -------------------------------------------------------------

    fun savedLinks(leagueId: String): Map<String, String> =
        load("sec_links_$leagueId").orEmpty().split('\n').mapNotNull { line ->
            val p = line.split('\t')
            if (p.size == 2 && p[0].isNotBlank() && p[1].isNotBlank()) p[0] to p[1] else null
        }.toMap()

    fun setLink(leagueId: String, sec: String, main: String?) {
        val m = savedLinks(leagueId).toMutableMap()
        if (main == null) m.remove(sec) else m[sec] = main
        save("sec_links_$leagueId", m.entries.joinToString("\n") { "${it.key}\t${it.value}" })
        if (enabled(leagueId)) onChanged(leagueId)
    }

    /** Games where you chose the secondary score. Everything else uses the main file. */
    fun secondaryChosen(leagueId: String): Set<String> =
        load("sec_pick_$leagueId").orEmpty().split('\n').filter { it.isNotBlank() }.toSet()

    fun setChoice(leagueId: String, key: String, useSecondary: Boolean) {
        val s = secondaryChosen(leagueId).toMutableSet()
        if (useSecondary) s.add(key) else s.remove(key)
        save("sec_pick_$leagueId", s.joinToString("\n"))
        if (enabled(leagueId)) onChanged(leagueId)
    }

    /** Called after a switch, link or choice changes, so the lists can be worked out again. */
    var onChanged: (String) -> Unit = {}

    /** Joins two spellings of one club everywhere in the app (the app's team-name links). Set by the view model. */
    var linkNames: (String, String) -> Unit = { _, _ -> }

    fun fileName(leagueId: String) = "secondary_${leagueId.filter { it.isLetterOrDigit() || it == '_' }}.csv"

    /** Forgets the secondary data of a league: switch off, your score choices cleared. Team links are kept. */
    fun forget(leagueId: String) {
        save("sec_pick_$leagueId", "")
        setEnabled(leagueId, false)
    }

    fun enabled(leagueId: String): Boolean = load("sec_on_$leagueId") == "1"

    fun setEnabled(leagueId: String, on: Boolean) {
        save("sec_on_$leagueId", if (on) "1" else "0")
        onChanged(leagueId)
    }

    /** Changes whenever anything that affects the merged games changes (used to refresh saved work). */
    fun stamp(leagueId: String): String =
        if (!enabled(leagueId)) "off" else "on" + load("sec_links_$leagueId").orEmpty().hashCode() + "/" + load("sec_pick_$leagueId").orEmpty().hashCode()

    /**
     * The league's games with the secondary file's extra games added. Your choice decides a game whose score differs
     * (main by default). Games only the main file has, inside the secondary file's dates, are left out.
     * The files themselves are not changed.
     */
    fun merge(leagueId: String, main: List<Match>, sec: List<Match>): List<Match> {
        val res = compare(leagueId, main, sec)
        val chosen = secondaryChosen(leagueId)
        val drop = res.rows.filter { it.kind == Kind.ONLY_MAIN || it.kind == Kind.DUP }.map { it.key }.toHashSet()
        val swap = res.rows.filter { it.kind == Kind.SCORE && it.key in chosen && it.sec != null }.associate { it.key to it.sec!! }
        // The secondary file's date is used for a game both files have (the main file's dates can be a day off).
        val redate = res.rows.filter {
            it.sec != null && it.mainDate != null && it.mainDate != it.sec.date &&
                (it.kind == Kind.MATCH || it.kind == Kind.SCORE || (it.kind == Kind.DATE && it.mainScore == it.secScore))
        }.associate { it.key to it.sec!!.date }
        val kept = main.mapNotNull { m ->
            val k = "${m.date}|${m.homeTeam}|${m.awayTeam}"
            if (k in drop) null
            else {
                var x = swap[k]?.let { s -> m.copy(homeGoals = s.homeGoals, awayGoals = s.awayGoals, extras = s.extras ?: m.extras) } ?: m
                redate[k]?.let { d -> x = x.copy(date = d) }
                x
            }
        }
        return kept + res.rows.filter { it.kind == Kind.ONLY_SEC }.mapNotNull { it.sec }
    }

    // ---- the check ---------------------------------------------------------------------------

    private fun day(s: String): LocalDate? = try { LocalDate.parse(s) } catch (e: Exception) { null }

    fun compare(leagueId: String, main: List<Match>, sec: List<Match>): Result {
        val mainTeams = (main.map { it.homeTeam } + main.map { it.awayTeam }).distinct()
        val secTeams = (sec.map { it.homeTeam } + sec.map { it.awayTeam }).distinct()
        val saved = savedLinks(leagueId)
        val links = LinkedHashMap<String, String>()
        val auto = HashSet<String>()
        for (s in secTeams) {
            val m = saved[s]?.takeIf { it in mainTeams }
            if (m != null) { links[s] = m; continue }
            val same = mainTeams.firstOrNull { TeamMatcher.sameTeam(s, it) }
            if (same != null) { links[s] = same; auto.add(s) }
        }

        val byPair = HashMap<String, MutableList<Int>>()
        main.forEachIndexed { i, m -> byPair.getOrPut(m.homeTeam + "|" + m.awayTeam) { ArrayList() }.add(i) }
        val used = HashSet<Int>()
        val rows = ArrayList<Row>()
        var skipped = 0

        for (g in sec) {
            val h = links[g.homeTeam]
            val a = links[g.awayTeam]
            if (h == null || a == null) { skipped++; continue }
            val gd = day(g.date)
            val secScore = "${g.homeGoals}-${g.awayGoals}"
            // every unused main game with the same two teams, with how far apart the dates are
            val cands = byPair[h + "|" + a].orEmpty().filter { it !in used }.map { i ->
                val md = day(main[i].date)
                val signed = if (gd != null && md != null) ChronoUnit.DAYS.between(gd, md).toInt() else if (main[i].date == g.date) 0 else 9999
                i to signed
            }
            // 1) same teams and same score: the same game, whatever the dates say
            var pick = cands.filter { (i, d) -> Math.abs(d) <= SAME_SCORE_DAYS && main[i].homeGoals == g.homeGoals && main[i].awayGoals == g.awayGoals }
                .minByOrNull { Math.abs(it.second) }
            // 2) otherwise the nearest date: close = a score difference, further = a date difference
            if (pick == null) pick = cands.filter { Math.abs(it.second) <= FAR_DAYS }.minByOrNull { Math.abs(it.second) }
            if (pick == null) {
                rows.add(Row(Kind.ONLY_SEC, "${g.date}|$h|$a", h, a, null, g.date, null, secScore, 0, g.copy(homeTeam = h, awayTeam = a)))
                continue
            }
            val best = pick.first
            val signed = pick.second
            val bestDiff = Math.abs(signed)
            used.add(best)
            val m = main[best]
            val mainScore = "${m.homeGoals}-${m.awayGoals}"
            val key = "${m.date}|$h|$a"
            val kind = when {
                mainScore == secScore && bestDiff <= SAME_DAYS -> Kind.MATCH
                mainScore == secScore -> Kind.DATE
                bestDiff > SAME_DAYS -> Kind.DATE
                else -> Kind.SCORE
            }
            rows.add(Row(kind, key, h, a, m.date, g.date, mainScore, secScore, bestDiff, g.copy(homeTeam = h, awayTeam = a), signed))
        }

        // Games the main file has, inside the secondary file's dates, that the secondary file lacks.
        val dates = sec.mapNotNull { day(it.date) }
        val from = dates.minOrNull()
        val to = dates.maxOrNull()
        val linkedMain = links.values.toSet()
        if (from != null && to != null) {
            main.forEachIndexed { i, m ->
                if (i in used) return@forEachIndexed
                val d = day(m.date) ?: return@forEachIndexed
                if (d.isBefore(from) || d.isAfter(to)) return@forEachIndexed
                if (m.homeTeam !in linkedMain || m.awayTeam !in linkedMain) return@forEachIndexed
                // the same game is already in the main file with a date a day or two apart: a duplicate, not a postponement
                val twin = used.firstOrNull { j ->
                    val o = main[j]
                    val od = day(o.date)
                    o.homeTeam == m.homeTeam && o.awayTeam == m.awayTeam && o.homeGoals == m.homeGoals && o.awayGoals == m.awayGoals &&
                        od != null && Math.abs(ChronoUnit.DAYS.between(od, d)) <= 3
                }
                val kind = if (twin != null) Kind.DUP else Kind.ONLY_MAIN
                rows.add(Row(kind, "${m.date}|${m.homeTeam}|${m.awayTeam}", m.homeTeam, m.awayTeam, m.date, twin?.let { main[it].date }, "${m.homeGoals}-${m.awayGoals}", null))
            }
        }

        val order = listOf(Kind.SCORE, Kind.DATE, Kind.DUP, Kind.ONLY_MAIN, Kind.ONLY_SEC, Kind.MATCH)
        val sorted = rows.sortedWith(compareBy<Row> { order.indexOf(it.kind) }.thenByDescending { it.mainDate ?: it.secDate ?: "" })
        // Many games off by the same number of days: say so (it points at the data source, not at single games).
        val matched = rows.filter { it.sec != null && it.mainDate != null && it.mainScore == it.secScore }
        val common = matched.filter { it.shift != 0 }.groupingBy { it.shift }.eachCount().maxByOrNull { it.value }
        val note = if (common != null && common.value >= 5 && common.value * 10 >= matched.size * 3) {
            val n = Math.abs(common.key)
            "${common.value} of ${matched.size} games with the same score are $n ${if (n == 1) "day" else "days"} ${if (common.key > 0) "later" else "earlier"} in the main file than in the secondary file."
        } else null
        return Result(sorted, secTeams.filter { it !in links }.sorted(), links, auto, skipped, from?.toString(), to?.toString(), note)
    }
}

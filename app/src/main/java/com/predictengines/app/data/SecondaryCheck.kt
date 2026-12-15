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

    enum class Kind(val label: String) {
        MATCH("Match"),
        SCORE("Score differs"),
        DATE("Date differs"),
        ONLY_SEC("Only in secondary"),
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
        val sec: Match? = null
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
        val secTo: String?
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

    fun fileName(leagueId: String) = "secondary_${leagueId.filter { it.isLetterOrDigit() || it == '_' }}.csv"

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
        val drop = res.rows.filter { it.kind == Kind.ONLY_MAIN }.map { it.key }.toHashSet()
        val swap = res.rows.filter { it.kind == Kind.SCORE && it.key in chosen && it.sec != null }.associate { it.key to it.sec!! }
        val kept = main.mapNotNull { m ->
            val k = "${m.date}|${m.homeTeam}|${m.awayTeam}"
            if (k in drop) null
            else swap[k]?.let { s -> m.copy(homeGoals = s.homeGoals, awayGoals = s.awayGoals, extras = s.extras ?: m.extras) } ?: m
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
            var best = -1
            var bestDiff = Int.MAX_VALUE
            for (i in byPair[h + "|" + a].orEmpty()) {
                if (i in used) continue
                val md = day(main[i].date)
                val diff = if (gd != null && md != null) Math.abs(ChronoUnit.DAYS.between(gd, md)).toInt() else if (main[i].date == g.date) 0 else 9999
                if (diff < bestDiff) { bestDiff = diff; best = i }
            }
            val secScore = "${g.homeGoals}-${g.awayGoals}"
            if (best < 0 || bestDiff > FAR_DAYS) {
                rows.add(Row(Kind.ONLY_SEC, "${g.date}|$h|$a", h, a, null, g.date, null, secScore, 0, g.copy(homeTeam = h, awayTeam = a)))
                continue
            }
            used.add(best)
            val m = main[best]
            val mainScore = "${m.homeGoals}-${m.awayGoals}"
            val key = "${m.date}|$h|$a"
            val kind = when {
                bestDiff > SAME_DAYS -> Kind.DATE
                mainScore != secScore -> Kind.SCORE
                else -> Kind.MATCH
            }
            rows.add(Row(kind, key, h, a, m.date, g.date, mainScore, secScore, bestDiff, g.copy(homeTeam = h, awayTeam = a)))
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
                rows.add(Row(Kind.ONLY_MAIN, "${m.date}|${m.homeTeam}|${m.awayTeam}", m.homeTeam, m.awayTeam, m.date, null, "${m.homeGoals}-${m.awayGoals}", null))
            }
        }

        val order = listOf(Kind.SCORE, Kind.DATE, Kind.ONLY_MAIN, Kind.ONLY_SEC, Kind.MATCH)
        val sorted = rows.sortedWith(compareBy<Row> { order.indexOf(it.kind) }.thenByDescending { it.mainDate ?: it.secDate ?: "" })
        return Result(sorted, secTeams.filter { it !in links }.sorted(), links, auto, skipped, from?.toString(), to?.toString())
    }
}

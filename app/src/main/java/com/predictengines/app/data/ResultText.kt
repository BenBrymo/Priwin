package com.predictengines.app.data

import android.content.Context
import java.io.File

/** The real result shown beside a ✓/✗ mark ("2 - 1", "5 - 10 corners", "HT 1 - 0"). Nothing when data is missing. */
object ResultText {
    /** Set by the view model: the matches file's corners, cards and half-time for a game (null when the file has none). */
    var fileExtras: (league: String, date: String, home: String, away: String) -> MatchExtras? = { _, _, _, _ -> null }

    private var cacheLen = -1L
    private var cacheTime = -1L
    private var cache: Map<String, String> = emptyMap()

    private fun settled(ctx: Context): Map<String, String> {
        val f = File(ctx.applicationContext.filesDir, "settled_fixtures.json")
        val len = if (f.exists()) f.length() else 0L
        val t = if (f.exists()) f.lastModified() else 0L
        if (len != cacheLen || t != cacheTime) {
            cache = ResultExtrasStore(ctx).loadSettled()
            cacheLen = len; cacheTime = t
        }
        return cache
    }

    private fun score(sig: String?): String? {
        val s = sig?.substringBefore("|") ?: return null
        val p = s.split("-")
        if (p.size != 2 || p[0].toIntOrNull() == null || p[1].toIntOrNull() == null) return null
        return "${p[0]} - ${p[1]}"
    }

    fun text(
        ctx: Context, extras: Map<String, MatchExtras>,
        league: String, date: String, home: String, away: String, pickKey: String
    ): String? {
        val fx = fixtureKey(league, date, home, away)
        // what you typed wins; anything you did not type comes from the matches file
        val file = fileExtras(league, date, home, away)
        val x = extras[fx]?.orElse(file) ?: file
        val k = pickKey
        return when {
            k.startsWith("P_") || k.startsWith("PC_") -> null
            k.startsWith("TC_H_") || k.startsWith("TC_A_") || k.startsWith("C_") -> {
                val h = x?.homeCorners; val a = x?.awayCorners
                if (h != null && a != null) "$h - $a corners" else null
            }
            k.startsWith("KC_H_") || k.startsWith("KC_A_") || k.startsWith("K_") -> {
                val h = x?.homeCards; val a = x?.awayCards
                if (h != null && a != null) "$h - $a cards" else null
            }
            k.startsWith("H1_") -> {
                val h = x?.htHome; val a = x?.htAway
                if (h != null && a != null) "HT $h - $a" else null
            }
            k.startsWith("H2_") -> {
                val h = x?.htHome; val a = x?.htAway
                val ft = score(settled(ctx)[fx])
                if (h != null && a != null && ft != null) "HT $h - $a · FT $ft" else ft
            }
            else -> score(settled(ctx)[fx])
        }
    }
}

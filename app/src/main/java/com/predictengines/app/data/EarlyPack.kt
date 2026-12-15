package com.predictengines.app.data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * The premium early pack: one locked file per week (early.txt) holding the early picks, and codes that carry the
 * key for each week a user has paid for. Each week has its own random key, so a code only opens the weeks it was made for.
 * Pro makes the file and the codes; Priwin Picks opens them.
 */
object EarlyPack {

    /** Small text settings under the "early_" prefix. Set by the view model. */
    var load: (String) -> String? = { null }
    var save: (String, String) -> Unit = { _, _ -> }

    private const val MAGIC = "PWE1"
    private const val CODE_PREFIX = "PW1"

    /** The Monday of the week a date is in (the week id). */
    fun weekId(date: LocalDate = LocalDate.now()): String =
        date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()

    fun weekAfter(week: String, n: Long): String = LocalDate.parse(week).plusWeeks(n).toString()

    /** This week's key (made the first time it is asked for and kept). */
    fun keyFor(week: String): String {
        load("early_key_$week")?.let { return it }
        val b = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val k = Base64.encodeToString(b, Base64.NO_WRAP)
        save("early_key_$week", k)
        return k
    }

    // ---- which picks go in -----------------------------------------------------------------------

    data class Split(val locked: List<TopPick>, val heldBack: List<TopPick>)

    /**
     * Early picks are only for games in the next 7 days in leagues whose secondary data is on. A game is locked (safe to
     * publish now) when neither team has another game before it: its first game of the week. A team's second game waits
     * for Thursday's data, so a slip placed on Monday never changes.
     */
    fun split(picks: List<TopPick>, games: List<FixtureOverview.Game>, today: LocalDate = LocalDate.now()): Split {
        val last = today.plusDays(6)
        val locked = ArrayList<TopPick>()
        val held = ArrayList<TopPick>()
        for (p in picks) {
            if (!SecondaryCheck.enabled(p.leagueId)) continue
            val d = DateUtils.parse(p.date) ?: continue
            if (d.isBefore(today) || d.isAfter(last)) continue
            val kick = DateUtils.sortKey(p.date, p.time)
            val earlier = games.any { g ->
                g.leagueId == p.leagueId && g.sortKey < kick &&
                    (g.home == p.homeDisplay || g.away == p.homeDisplay || g.home == p.awayDisplay || g.away == p.awayDisplay)
            }
            if (earlier) held.add(p) else locked.add(p)
        }
        return Split(locked, held)
    }

    // ---- the locked file -------------------------------------------------------------------------

    fun build(picks: List<TopPick>, week: String, source: String = "Handicap"): String {
        val arr = JSONArray()
        picks.forEach { p ->
            arr.put(
                JSONObject().put("l", p.leagueName).put("d", p.date).put("t", p.time).put("h", p.homeDisplay).put("a", p.awayDisplay)
                    .put("k", p.pick.key).put("p", p.pick.label).put("c", Math.round(p.pick.averageConfidence)).put("s", source)
            )
        }
        val json = JSONObject().put("week", week).put("made", System.currentTimeMillis()).put("picks", arr).toString()
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(Base64.decode(keyFor(week), Base64.NO_WRAP), "AES"), GCMParameterSpec(128, iv))
        val ct = c.doFinal(json.toByteArray(Charsets.UTF_8))
        return MAGIC + "\n" + week + "\n" + Base64.encodeToString(iv + ct, Base64.NO_WRAP) + "\n"
    }

    /** The week a locked file is for (readable without a key), or null when it is not an early pack. */
    fun weekOf(text: String): String? = text.lines().takeIf { it.size >= 3 && it[0] == MAGIC }?.get(1)?.trim()

    /** Opens a locked file with a key; null when the key is wrong or the file is damaged. */
    fun open(text: String, keyB64: String): JSONObject? = try {
        val lines = text.lines()
        val raw = Base64.decode(lines[2].trim(), Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(Base64.decode(keyB64, Base64.NO_WRAP), "AES"), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        JSONObject(String(c.doFinal(raw.copyOfRange(12, raw.size)), Charsets.UTF_8))
    } catch (e: Exception) { null }

    // ---- codes -----------------------------------------------------------------------------------

    data class Decoded(val userId: String, val kind: String, val keys: Map<String, String>)

    private fun check(json: String): String =
        MessageDigest.getInstance("SHA-256").digest(json.toByteArray(Charsets.UTF_8)).take(3).joinToString("") { "%02x".format(it) }

    /** A code for [userId] opening [weeks] weeks from [startWeek]. [kind] is "trial" or "paid". */
    fun makeCode(userId: String, startWeek: String, weeks: Int, kind: String): String {
        val keys = JSONObject()
        for (i in 0 until weeks) { val w = weekAfter(startWeek, i.toLong()); keys.put(w, keyFor(w)) }
        val json = JSONObject().put("u", userId.trim().uppercase()).put("n", kind).put("k", keys).toString()
        return CODE_PREFIX + "." + Base64.encodeToString(json.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING) + "." + check(json)
    }

    fun decode(code: String): Decoded? = try {
        val p = code.trim().split('.')
        if (p.size != 3 || p[0] != CODE_PREFIX) null else {
            val json = String(Base64.decode(p[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8)
            if (check(json) != p[2]) null else {
                val o = JSONObject(json)
                val k = o.getJSONObject("k")
                Decoded(o.getString("u"), o.optString("n", "paid"), k.keys().asSequence().associateWith { k.getString(it) })
            }
        }
    } catch (e: Exception) { null }
}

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

    // Week keys form a one-way chain: a code holding the key of its LAST week can work out the keys of the weeks before it
    // (by hashing), but never a later week. So a code only has to carry one small key.
    private val EPOCH: LocalDate = LocalDate.of(2026, 1, 5) // a Monday
    private const val CHAIN_END = 1040 // weeks after the epoch

    fun weekIndex(week: String): Int =
        java.time.temporal.ChronoUnit.WEEKS.between(EPOCH, LocalDate.parse(week)).toInt().coerceIn(0, CHAIN_END)

    private fun weekAt(i: Int): String = EPOCH.plusWeeks(i.toLong()).toString()
    private fun sha(b: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(b)
    private fun step(c: ByteArray): ByteArray = sha(c).copyOf(16)

    private fun seed(): ByteArray {
        load("early_seed")?.let { return Base64.decode(it, Base64.NO_WRAP) }
        val b = ByteArray(16).also { SecureRandom().nextBytes(it) }
        save("early_seed", Base64.encodeToString(b, Base64.NO_WRAP))
        return b
    }

    private fun chainKey(index: Int): ByteArray {
        var c = seed()
        repeat(CHAIN_END - index) { c = step(c) }
        return c
    }

    /** Priwin: the secret seed as text, for the premium bot (paste it only into the bot host's secret box). */
    fun seedForBot(): String = Base64.encodeToString(seed(), Base64.NO_WRAP)

    /** The key for a week (the same every time). */
    fun keyFor(week: String): String = Base64.encodeToString(chainKey(weekIndex(week)), Base64.NO_WRAP)

    // ---- which picks go in -----------------------------------------------------------------------

    const val MAX_EARLY = 50

    data class Split(val locked: List<TopPick>, val heldBack: List<TopPick>)

    /**
     * Part 1 (Monday): every game in the next 7 days, but only each team's FIRST game of the week, at most 50 in the list's
     * order. A team's second game is left out and comes with Thursday's pack (Part 2).
     */
    fun split(picks: List<TopPick>, games: List<FixtureOverview.Game>, today: LocalDate = LocalDate.now(), cap: Int = MAX_EARLY): Split {
        val last = today.plusDays(6)
        val locked = ArrayList<TopPick>()
        val held = ArrayList<TopPick>()
        for (p in picks) {
            val d = DateUtils.parse(p.date) ?: continue
            if (d.isBefore(today) || d.isAfter(last)) continue
            val kick = DateUtils.sortKey(p.date, p.time)
            val earlier = games.any { g ->
                g.leagueId == p.leagueId && g.sortKey < kick &&
                    (g.home == p.homeDisplay || g.away == p.homeDisplay || g.home == p.awayDisplay || g.away == p.awayDisplay)
            }
            if (earlier) held.add(p) else locked.add(p)
        }
        // the same 50-game limit as Priwin Picks; games past it simply wait for Thursday
        return Split(locked.take(cap), held + locked.drop(cap))
    }

    // ---- the locked file -------------------------------------------------------------------------

    fun build(picks: List<TopPick>, week: String, source: String = "Handicap"): String {
        val arr = JSONArray()
        picks.forEach { p ->
            arr.put(
                JSONObject().put("l", p.leagueName).put("d", p.date).put("t", p.time).put("h", p.homeDisplay).put("a", p.awayDisplay)
                    .put("k", p.pick.key).put("p", p.pick.label).put("c", Math.round(p.pick.averageConfidence)).put("s", source)
                    .put("i", p.leagueId).put("g", p.pick.group).put("st", p.pick.strength).put("ht", p.pick.hit).put("hs", p.pick.hitSafe)
                    .put("rh", p.home).put("ra", p.away)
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

    private const val ALPHA = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private fun b32(bytes: ByteArray): String {
        val sb = StringBuilder()
        var buf = 0
        var bits = 0
        for (x in bytes) {
            buf = ((buf shl 8) or (x.toInt() and 0xFF)) and 0xFFFFFF
            bits += 8
            while (bits >= 5) { sb.append(ALPHA[(buf shr (bits - 5)) and 31]); bits -= 5 }
            buf = buf and ((1 shl bits) - 1)
        }
        if (bits > 0) sb.append(ALPHA[(buf shl (5 - bits)) and 31])
        return sb.toString()
    }

    private fun unb32(s: String): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        var buf = 0
        var bits = 0
        for (ch in s) {
            buf = ((buf shl 5) or ALPHA.indexOf(ch)) and 0xFFFFFF
            bits += 5
            if (bits >= 8) { out.write((buf shr (bits - 8)) and 0xFF); bits -= 8; buf = buf and ((1 shl bits) - 1) }
        }
        return out.toByteArray()
    }

    private fun check(userId: String, payload: ByteArray): ByteArray = sha(userId.trim().uppercase().toByteArray(Charsets.UTF_8) + payload).copyOf(3)

    /** A short code (about 40 characters) for [userId] opening [weeks] weeks from [startWeek]. [kind] is "trial" or "paid". */
    fun makeCode(userId: String, startWeek: String, weeks: Int, kind: String): String {
        val end = weekIndex(startWeek) + weeks - 1
        val payload = byteArrayOf((end shr 8).toByte(), end.toByte(), (weeks or (if (kind == "paid") 0x80 else 0)).toByte()) + chainKey(end)
        val s = b32(payload + check(userId, payload))
        return "PW-" + s.chunked(4).joinToString("-")
    }

    /** Opens a code for [userId]; null when it is damaged or was made for a different user ID. */
    fun decode(code: String, userId: String): Decoded? = try {
        var s = code.uppercase().filter { it.isLetterOrDigit() }
        if (s.length == 38 && s.startsWith("PW")) s = s.substring(2)
        if (s.length != 36 || s.any { ALPHA.indexOf(it) < 0 }) null else {
            val raw = unb32(s)
            val payload = raw.copyOfRange(0, 19)
            if (!check(userId, payload).contentEquals(raw.copyOfRange(19, 22))) null else {
                val end = ((payload[0].toInt() and 0xFF) shl 8) or (payload[1].toInt() and 0xFF)
                val wb = payload[2].toInt() and 0xFF
                val weeks = wb and 0x7F
                var c = payload.copyOfRange(3, 19)
                val keys = LinkedHashMap<String, String>()
                for (w in end downTo (end - weeks + 1)) { keys[weekAt(w)] = Base64.encodeToString(c, Base64.NO_WRAP); c = step(c) }
                Decoded(userId.trim().uppercase(), if (wb and 0x80 != 0) "paid" else "trial", keys)
            }
        }
    } catch (e: Exception) { null }
}

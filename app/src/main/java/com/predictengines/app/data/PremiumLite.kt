package com.predictengines.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.predictengines.app.BuildConfig
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.time.LocalDate

/** Priwin Picks premium: a user ID, a code that opens the early weeks, and the locked early list (early.txt, next to pack.zip). */
object PremiumLite {
    data class EarlyPick(val league: String, val date: String, val time: String, val home: String, val away: String, val label: String, val confidence: Int)

    sealed class Status {
        object None : Status()
        data class Active(val kind: String, val week: Int, val weeks: Int, val daysLeft: Int) : Status()
        data class NotYet(val startsOn: String) : Status()
        object Expired : Status()
        data class WrongId(val codeFor: String) : Status()
        object Invalid : Status()
    }

    var openPage by mutableStateOf(false)
    var picks by mutableStateOf<List<EarlyPick>>(emptyList())
        private set
    /** True when an early list for this week is online (free users only see that it exists). */
    var onlineWeek by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var note by mutableStateOf<String?>(null)
    private var tick by mutableStateOf(0)

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("premium", Context.MODE_PRIVATE)

    /** A short ID the user sends with a code request, made once and kept. */
    fun userId(ctx: Context): String {
        prefs(ctx).getString("uid", null)?.let { return it }
        val chars = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"
        val r = SecureRandom()
        val id = "PW-" + (1..6).map { chars[r.nextInt(chars.length)] }.joinToString("")
        prefs(ctx).edit().putString("uid", id).apply()
        return id
    }

    fun code(ctx: Context): String = prefs(ctx).getString("code", "").orEmpty()

    fun status(ctx: Context, today: LocalDate = LocalDate.now()): Status {
        @Suppress("UNUSED_EXPRESSION") tick
        val raw = code(ctx)
        if (raw.isBlank()) return Status.None
        val d = EarlyPack.decode(raw) ?: return Status.Invalid
        if (d.userId != userId(ctx)) return Status.WrongId(d.userId)
        val weeks = d.keys.keys.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()
        if (weeks.isEmpty()) return Status.Invalid
        val thisWeek = LocalDate.parse(EarlyPack.weekId(today))
        val last = weeks.last()
        return when {
            thisWeek.isAfter(last) -> Status.Expired
            weeks.first().isAfter(thisWeek) -> Status.NotYet(weeks.first().toString())
            else -> Status.Active(d.kind, weeks.indexOfFirst { it == thisWeek }.coerceAtLeast(0) + 1, weeks.size,
                java.time.temporal.ChronoUnit.DAYS.between(today, last.plusDays(6)).toInt() + 1)
        }
    }

    /** Saves a typed code. Returns an error text, or null when the code fits this phone. */
    fun setCode(ctx: Context, text: String): String? {
        val d = EarlyPack.decode(text.trim().replace("\\s".toRegex(), "")) ?: return "That code isn't valid. Check that you copied all of it."
        if (d.userId != userId(ctx)) return "This code was made for another user ID (${d.userId}). Yours is ${userId(ctx)}."
        prefs(ctx).edit().putString("code", text.trim().replace("\\s".toRegex(), "")).apply()
        tick++
        return null
    }

    fun clearCode(ctx: Context) { prefs(ctx).edit().remove("code").apply(); picks = emptyList(); tick++ }

    private fun earlyUrl(): String? {
        val u = BuildConfig.PACK_URL
        val i = u.lastIndexOf('/')
        return if (u.isBlank() || i < 0) null else u.substring(0, i + 1) + "early.txt"
    }

    /** Downloads the locked list in the background and opens it when the code covers its week. */
    fun refresh(ctx: Context) {
        if (loading) return
        val app = ctx.applicationContext
        val url = earlyUrl() ?: return
        loading = true
        Thread {
            try {
                val c = URL(url).openConnection() as HttpURLConnection
                c.connectTimeout = 15_000; c.readTimeout = 30_000
                c.setRequestProperty("User-Agent", "PriwinPicks")
                val f = File(app.filesDir, "early.txt")
                if (c.responseCode == 200) f.writeText(c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) })
                c.disconnect()
                if (f.exists()) apply(app, f.readText())
            } catch (e: Throwable) {
                val f = File(app.filesDir, "early.txt")
                if (f.exists()) apply(app, f.readText())
                note = "Couldn't reach the server. Showing what was saved."
            } finally { loading = false }
        }.start()
    }

    private fun apply(ctx: Context, text: String) {
        val week = EarlyPack.weekOf(text)
        onlineWeek = week
        val raw = code(ctx)
        val d = if (raw.isBlank()) null else EarlyPack.decode(raw)
        val key = if (d != null && d.userId == userId(ctx) && week != null) d.keys[week] else null
        val json = if (key != null) EarlyPack.open(text, key) else null
        picks = if (json == null) emptyList() else {
            val a = json.getJSONArray("picks")
            (0 until a.length()).map { i ->
                val o: JSONObject = a.getJSONObject(i)
                EarlyPick(o.optString("l"), o.optString("d"), o.optString("t"), o.optString("h"), o.optString("a"), o.optString("p"), o.optInt("c"))
            }.sortedWith(compareBy({ it.date }, { it.time }))
        }
    }

    /** Whole days until Thursday, when the normal lists arrive (0 on Thursday itself, and after it). */
    fun daysToThursday(today: LocalDate = LocalDate.now()): Int {
        val d = java.time.DayOfWeek.THURSDAY.value - today.dayOfWeek.value
        return if (d < 0) 0 else d
    }
}

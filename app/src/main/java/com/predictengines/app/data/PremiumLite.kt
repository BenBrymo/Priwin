package com.predictengines.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.predictengines.app.BuildConfig
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.time.LocalDate

/** Priwin Picks premium: a user ID, a code that opens the early weeks, and the locked early list (early.txt, next to pack.zip). */
object PremiumLite {
    sealed class Status {
        object None : Status()
        data class Active(val kind: String, val week: Int, val weeks: Int, val daysLeft: Int) : Status()
        data class NotYet(val startsOn: String) : Status()
        object Expired : Status()
        object Invalid : Status()
    }

    private var appCtx: Context? = null
    fun init(ctx: Context) { appCtx = ctx.applicationContext }

    var openPage by mutableStateOf(false)
    /** Set by the Lite screen: switches to the Settings tab. */
    var goSettings: () -> Unit = {}
    /** The early Handicap picks of this week, ready to drop into the lists. */
    var tops by mutableStateOf<List<TopPick>>(emptyList())
        private set
    var onlineWeek by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var note by mutableStateOf<String?>(null)
    var fetchNote by mutableStateOf("not checked yet")
        private set

    /** One plain line for the Premium page: which week the early file is for, and whether this phone's code opens it. */
    fun diag(ctx: Context): String {
        val thisWeek = EarlyPack.weekId(today())
        val raw = code(ctx)
        val d = if (raw.isBlank()) null else EarlyPack.decode(raw, userId(ctx))
        val file = onlineWeek ?: "none"
        val covers = onlineWeek != null && d != null && d.keys.containsKey(onlineWeek)
        return "Early file: week $file ($fetchNote) · this week: $thisWeek · your code opens it: ${if (covers) "yes" else "no"} · games: ${tops.size}"
    }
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

    fun status(ctx: Context, today: LocalDate = TrustedClock.today(ctx)): Status {
        @Suppress("UNUSED_EXPRESSION") tick
        val raw = code(ctx)
        if (raw.isBlank()) return Status.None
        val d = EarlyPack.decode(raw, userId(ctx)) ?: return Status.Invalid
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

    fun isPremium(): Boolean = BuildConfig.LITE && appCtx?.let { status(it) is Status.Active } == true

    private fun today(): LocalDate = appCtx?.let { TrustedClock.today(it) } ?: LocalDate.now()
    private fun beforeThursday(today: LocalDate = today()) = today.dayOfWeek.value <= java.time.DayOfWeek.WEDNESDAY.value

    /** Free users do not see this week's slips and lists from Monday to Wednesday; they open for everyone on Thursday. */
    fun locked(): Boolean = BuildConfig.LITE && appCtx != null &&
        ((!isPremium() && (!TrustedClock.synced(appCtx!!) || beforeThursday() || !PackStamp.thursdayReady(EarlyPack.weekId(today())))) || cooking())

    /** A premium member while nothing for this week has arrived yet: "slips are being cooked". */
    fun cooking(): Boolean {
        if (!BuildConfig.LITE || appCtx == null || !isPremium()) return false
        val wk = EarlyPack.weekId(today())
        if (PackStamp.week == wk) return false
        return !(tops.isNotEmpty() && onlineWeek == wk)
    }

    /** Thursday has come but the Thursday pack has not reached this phone yet. */
    fun updating(): Boolean = appCtx != null && TrustedClock.synced(appCtx!!) && !beforeThursday()

    /** Premium members see the early list in the Handicap lists until Thursday's pack arrives. */
    fun useEarly(): Boolean = isPremium() && tops.isNotEmpty() && onlineWeek == EarlyPack.weekId(today()) && beforeThursday()

    /** Saves a typed code. Returns an error text, or null when the code fits this phone. */
    fun setCode(ctx: Context, text: String): String? {
        val clean = text.trim()
        EarlyPack.decode(clean, userId(ctx)) ?: return "That code doesn't work on this phone. Check that you typed all of it, and that it was made for your ID (${userId(ctx)})."
        prefs(ctx).edit().putString("code", clean).apply()
        markTrialIfNeeded(ctx)
        tick++
        return null
    }

    fun clearCode(ctx: Context) { markTrialIfNeeded(ctx); prefs(ctx).edit().remove("code").apply(); tops = emptyList(); tick++ }

    /** True once this phone has had a free trial (running, stopped or finished): the page then offers Buy premium, not another trial. */
    fun trialUsed(ctx: Context): Boolean = prefs(ctx).getBoolean("trial_used", false)

    /** Remembers that the saved code is a free trial. */
    fun markTrialIfNeeded(ctx: Context) {
        val raw = code(ctx)
        if (raw.isBlank() || trialUsed(ctx)) return
        if (EarlyPack.decode(raw, userId(ctx))?.kind == "trial") prefs(ctx).edit().putBoolean("trial_used", true).apply()
    }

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
            val f = File(app.filesDir, "early.txt")
            try {
                var lastError = ""
                var done = false
                // try twice: first with a new address (so GitHub's cache can't hand back last week's file), then the plain address
                for (attempt in 0..1) {
                    if (done) break
                    try {
                        val u = if (attempt == 0) url + "?t=" + System.currentTimeMillis() else url
                        val c = URL(u).openConnection() as HttpURLConnection
                        c.connectTimeout = 20_000; c.readTimeout = 60_000
                        c.setRequestProperty("User-Agent", "PriwinPicks")
                        if (attempt == 0) c.setRequestProperty("Cache-Control", "no-cache")
                        val code = c.responseCode
                        if (code == 200) {
                            f.writeText(c.inputStream.use { String(it.readBytes(), Charsets.UTF_8) })
                            runCatching { TrustedClock.note(app, c.getHeaderFieldDate("Date", 0L)) }
                            fetchNote = "downloaded just now"; done = true
                        } else lastError = "server answered $code"
                        c.disconnect()
                    } catch (e: Throwable) {
                        lastError = when (e) {
                            is java.net.UnknownHostException -> "can't find the server (no internet or DNS)"
                            is java.net.SocketTimeoutException -> "timed out"
                            is javax.net.ssl.SSLException -> "secure connection failed"
                            else -> "${e.javaClass.simpleName}: ${e.message.orEmpty().take(60)}"
                        }
                    }
                }
                if (!done) fetchNote = "$lastError, using the saved file"
                if (f.exists()) apply(app, f.readText())
            } catch (e: Throwable) {
                fetchNote = "${e.javaClass.simpleName}, using the saved file"
            } finally { loading = false }
        }.start()
    }

    private fun apply(ctx: Context, text: String) {
        val week = EarlyPack.weekOf(text)
        onlineWeek = week
        val raw = code(ctx)
        val d = if (raw.isBlank()) null else EarlyPack.decode(raw, userId(ctx))
        val key = if (d != null && week != null) d.keys[week] else null
        val json = if (key != null) EarlyPack.open(text, key) else null
        tops = if (json == null) emptyList() else {
            val a = json.getJSONArray("picks")
            (0 until a.length()).mapNotNull { i ->
                val o = a.getJSONObject(i)
                val k = o.optString("k"); val label = o.optString("p")
                if (k.isBlank() || label.isBlank()) return@mapNotNull null
                val pick = ConsensusPick(
                    key = k, label = label, group = o.optString("g"),
                    backers = listOf(ConsensusVote("Early", o.optDouble("c", 0.0))), against = emptyList(), abstain = emptyList(),
                    modelCount = 1, strength = o.optDouble("st", 0.0), hit = o.optDouble("ht", 0.0), hitSafe = o.optDouble("hs", 0.0)
                )
                TopPick(
                    leagueId = o.optString("i"), leagueName = o.optString("l"), date = o.optString("d"), time = o.optString("t"),
                    homeDisplay = o.optString("h"), awayDisplay = o.optString("a"),
                    home = o.optString("rh").ifBlank { o.optString("h") }, away = o.optString("ra").ifBlank { o.optString("a") }, pick = pick
                )
            }
        }
    }

    /** Milliseconds until Thursday 00:00 (UTC), by the trusted clock. */
    fun msToThursday(ctx: Context): Long {
        val now = TrustedClock.nowMillis(ctx)
        val d = java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneOffset.UTC).toLocalDate()
        val add = ((java.time.DayOfWeek.THURSDAY.value - d.dayOfWeek.value) + 7) % 7
        val target = d.plusDays(add.toLong()).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        return (target - now).coerceAtLeast(0L)
    }

    /** The Home banner can be closed; it comes back after 3 days. */
    fun bannerHidden(ctx: Context): Boolean = tick >= 0 && TrustedClock.nowMillis(ctx) < prefs(ctx).getLong("banner_until", 0L)
    fun snoozeBanner(ctx: Context) { prefs(ctx).edit().putLong("banner_until", TrustedClock.nowMillis(ctx) + 3L * 24 * 3600 * 1000).apply(); tick++ }

    /** Whole days until Thursday, when the normal lists arrive (0 on Thursday itself, and after it). */
    fun daysToThursday(today: LocalDate = today()): Int {
        val d = java.time.DayOfWeek.THURSDAY.value - today.dayOfWeek.value
        return if (d < 0) 0 else d
    }
}

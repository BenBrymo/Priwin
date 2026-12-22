package com.predictengines.app.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.predictengines.app.BuildConfig
import com.predictengines.app.MainActivity
import com.predictengines.app.data.EarlyPack
import com.predictengines.app.data.PremiumLite
import com.predictengines.app.data.TrustedClock
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * Priwin Picks: looks for a new data pack in the background (every couple of hours) and, when this week's slips
 * have landed, shows a notification with the phone's normal sound. It reads only the pack's stamp; the app installs the pack itself when opened.
 */
object PackWatch {
    private const val CHANNEL = "pack_news"
    private const val WORK = "pack_watch"

    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("pack_notify", Context.MODE_PRIVATE)

    fun schedule(c: Context) {
        if (!BuildConfig.LITE || BuildConfig.PACK_URL.isBlank()) return
        val req = PeriodicWorkRequestBuilder<PackWatchWorker>(2, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(c.applicationContext).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req)
    }

    /** What to tell this reader about a pack stamped [part] (1 Monday, 2 Thursday): the in-app line and the notification line, or null for nothing. */
    fun words(premium: Boolean, part: Int): Pair<String, String>? = when {
        premium && part == 2 -> "🔥 Thursday Specials are out! Fresh updated slips just landed." to "Thursday Specials are out. Tap to see the updated slips."
        premium -> "🍳 Just finished cooking! Slips are ready." to "Just finished cooking! Slips are ready."
        part == 2 -> "🍳 Just finished cooking! Slips are ready." to "This week's slips just landed. Tap to see them."
        else -> null
    }

    /** True while the app is on screen (set by the main screen), so a push does not also show a notification on top of it. */
    @Volatile var appVisible = false

    /** A push said a pack for [week] and [part] was published: tell this reader, once, with a notification (not while the app is open). */
    fun onPush(c: Context, week: String, part: Int) {
        val id = "$week|$part"
        val label = "week $week, ${if (part == 2) "Thursday" else "Monday"} pack"
        // a new pack is out: fetch the early file now, so it is already open when the reader taps the notification
        PremiumLite.refresh(c)
        val p = prefs(c)
        if (p.getString("notified", null) == id) { PushLog.received(c, "$label: no notification, you were already told about this pack"); return }
        val thisWeek = EarlyPack.weekId(TrustedClock.today(c))
        if (week != thisWeek) { PushLog.received(c, "$label: no notification, it is not for this week ($thisWeek)"); return }
        val premium = PremiumLite.status(c) is PremiumLite.Status.Active
        val w = words(premium, part)
        if (w == null) { PushLog.received(c, "$label: no notification, nothing to tell a ${if (premium) "premium" else "free"} reader about this pack"); return }
        if (!canNotify(c)) { PushLog.received(c, "$label: notifications are blocked for this app in phone settings"); return }
        p.edit().putString("notified", id).apply()
        if (appVisible) PushLog.received(c, "$label: app was open, so it showed the in-app message instead")
        else { notify(c, w.second); PushLog.received(c, "$label: notification shown") }
    }

    /** Push check: forgets which packs this reader was told about and shows a sample notification now (the phone's normal sound). */
    fun resetAndTest(c: Context): String {
        prefs(c).edit().remove("notified").remove("announced").remove("bg_seen").apply()
        if (!canNotify(c)) return "Notifications are blocked for this app in phone settings."
        val premium = PremiumLite.status(c) is PremiumLite.Status.Active
        notify(c, words(premium, 2)?.second ?: "This week's slips just landed. Tap to see them.")
        return "Done. A sample notification was sent and the memory was cleared."
    }

    class Celebration(val part: Int, val premium: Boolean)

    /** In the app, right after a new pack was installed: what to celebrate (once per pack), or null when this reader has nothing new to see. */
    fun celebration(c: Context, week: String?, part: Int): Celebration? {
        if (week == null || part == 0) return null
        val id = "$week|$part"
        val p = prefs(c)
        if (p.getString("announced", null) == id) return null
        if (week != EarlyPack.weekId(TrustedClock.today(c))) return null
        val premium = PremiumLite.status(c) is PremiumLite.Status.Active
        if (words(premium, part) == null) return null
        p.edit().putString("announced", id).apply()
        return Celebration(part, premium)
    }

    /** Runs in the background. Blocking. */
    fun check(c: Context) {
        val url = BuildConfig.PACK_URL
        if (url.isBlank()) return
        val p = prefs(c)
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 20_000; conn.readTimeout = 60_000
            conn.setRequestProperty("User-Agent", "PriwinPicks")
            p.getString("bg_etag", null)?.let { conn.setRequestProperty("If-None-Match", it) }
            p.getString("bg_mod", null)?.let { conn.setRequestProperty("If-Modified-Since", it) }
            val code = conn.responseCode
            TrustedClock.note(c, conn.getHeaderFieldDate("Date", 0L))
            if (code != HttpURLConnection.HTTP_OK) return
            if (conn.contentLengthLong > 150L * 1024 * 1024) return
            var stamp: JSONObject? = null
            ZipInputStream(conn.inputStream).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    if (e.name == "settings.json") {
                        val s = JSONObject(String(zip.readBytes())).optString("flex_stamp")
                        if (s.isNotBlank()) stamp = JSONObject(s)
                        break
                    }
                }
            }
            p.edit().putString("bg_etag", conn.getHeaderField("ETag")).putString("bg_mod", conn.getHeaderField("Last-Modified")).apply()
            val st = stamp ?: return
            val week = st.optString("w"); val part = st.optInt("p")
            val id = "$week|$part"
            // "bg_seen" is only this check's own memory; "notified" is set only when the reader was really told, so a push is never blocked by a silent first look
            val seen = p.getString("bg_seen", null)
            p.edit().putString("bg_seen", id).apply()
            if (seen == null || seen == id) return // first look, or the same pack as before: no alert
            if (p.getString("notified", null) == id) return
            if (week != EarlyPack.weekId(TrustedClock.today(c))) return
            val premium = PremiumLite.status(c) is PremiumLite.Status.Active
            val w = words(premium, part) ?: return
            if (!canNotify(c)) return
            p.edit().putString("notified", id).apply()
            notify(c, w.second)
        } finally {
            conn.disconnect()
        }
    }

    fun canNotify(c: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(c, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun notify(c: Context, text: String) {
        if (!canNotify(c)) return
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "New slips", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Tells you when this week's slips are ready"
            })
        }
        val open = PendingIntent.getActivity(
            c, 2, Intent(c, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Priwin Picks")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(c).notify(2002, n) } catch (e: SecurityException) { }
    }
}

class PackWatchWorker(c: Context, params: WorkerParameters) : Worker(c, params) {
    override fun doWork(): Result {
        try { PackWatch.check(applicationContext) } catch (e: Throwable) { }
        return Result.success()
    }
}

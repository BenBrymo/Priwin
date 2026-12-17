package com.predictengines.app

import android.app.Application
import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/** Saves the crash message to a file so the next start can show it (and let the user copy it). */
object CrashLog {
    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, "last_crash.txt")

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("crash", Context.MODE_PRIVATE)

    /** Remembers where the user was (tab / list), so a crash report can say what screen it happened on. */
    fun crumb(ctx: Context, where: String) {
        try { prefs(ctx).edit().putString("where", where).putLong("at", System.currentTimeMillis()).apply() } catch (e: Throwable) { }
    }

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                // streamed straight to the file (no big strings), so it still works when the memory is full
                java.io.FileWriter(file(app)).use { fw ->
                    val rt = Runtime.getRuntime()
                    fw.write("Priwin ${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})\n")
                    fw.write("Time: ${java.util.Date()}\nThread: ${thread.name}\n")
                    fw.write("Screen: ${prefs(app).getString("where", "?")}\n")
                    fw.write("Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MODEL}\n")
                    fw.write("Memory: ${(rt.totalMemory() - rt.freeMemory()) / 1048576} MB used of ${rt.maxMemory() / 1048576} MB\n\n")
                    fw.flush()
                    val pw = PrintWriter(fw)
                    error.printStackTrace(pw)
                    pw.flush()
                }
            } catch (e: Throwable) {
                // nothing more can be done
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /**
     * When the app was stopped without a crash message (Android killed it: out of memory, not responding, a native crash),
     * Android's own record of why is turned into a message for the next start. Only reasons not seen before are reported.
     */
    fun checkLastExit(ctx: Context) {
        if (android.os.Build.VERSION.SDK_INT < 30) return
        try {
            if (file(ctx).exists()) return // a normal crash message is already waiting
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            val last = am.getHistoricalProcessExitReasons(ctx.packageName, 0, 1).firstOrNull() ?: return
            val seen = prefs(ctx).getLong("exitSeen", 0L)
            if (last.timestamp <= seen) return
            prefs(ctx).edit().putLong("exitSeen", last.timestamp).apply()
            val r = last.reason
            val interesting = r == android.app.ApplicationExitInfo.REASON_LOW_MEMORY || r == android.app.ApplicationExitInfo.REASON_ANR ||
                r == android.app.ApplicationExitInfo.REASON_CRASH || r == android.app.ApplicationExitInfo.REASON_CRASH_NATIVE ||
                r == android.app.ApplicationExitInfo.REASON_SIGNALED || r == android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE ||
                r == android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE
            // "other" and "dependency died" are only interesting while the app was on screen
            if (!interesting && !(r == android.app.ApplicationExitInfo.REASON_OTHER && last.importance <= 200)) return
            val name = when (r) {
                android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW MEMORY (Android closed the app to free memory)"
                android.app.ApplicationExitInfo.REASON_ANR -> "NOT RESPONDING (the app froze)"
                android.app.ApplicationExitInfo.REASON_CRASH -> "CRASH"
                android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE CRASH"
                android.app.ApplicationExitInfo.REASON_SIGNALED -> "KILLED BY SIGNAL"
                android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "TOO MUCH RESOURCE USE"
                else -> "OTHER ($r)"
            }
            val sb = StringBuilder()
            sb.append("Priwin ${BuildConfig.VERSION_NAME} \u00b7 Android's record of the last close\n")
            sb.append("Reason: $name\nWhen: ${java.util.Date(last.timestamp)}\n")
            sb.append("Details: ${last.description ?: "-"}\nStatus: ${last.status}\n")
            sb.append("Memory when closed: ${last.pss / 1024} MB (pss), ${last.rss / 1024} MB (rss)\n")
            sb.append("Screen: ${prefs(ctx).getString("where", "?")}\n")
            sb.append("Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MODEL}\n")
            if (r == android.app.ApplicationExitInfo.REASON_ANR) {
                try { last.traceInputStream?.bufferedReader()?.use { sb.append("\n").append(it.readText().take(4000)) } } catch (e: Throwable) { }
            }
            file(ctx).writeText(sb.toString())
        } catch (e: Throwable) {
            // best effort only
        }
    }

    fun pending(ctx: Context): String? = try { file(ctx).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } } catch (e: Exception) { null }

    fun clear(ctx: Context) { try { file(ctx).delete() } catch (e: Exception) { } }
}

/** Sends a waiting crash report to the developer's Telegram bot, with no choice for the user (it can be switched off in Contact us). */
object CrashReporter {
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("crash", Context.MODE_PRIVATE)

    val configured: Boolean get() = BuildConfig.CRASH_BOT_TOKEN.isNotBlank() && BuildConfig.CRASH_CHAT_ID.isNotBlank()
    fun enabled(ctx: Context) = configured && prefs(ctx).getBoolean("auto_send", true)
    fun setAuto(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean("auto_send", on).apply() }

    private fun post(text: String): Boolean = try {
        val c = java.net.URL("https://api.telegram.org/bot${BuildConfig.CRASH_BOT_TOKEN}/sendMessage").openConnection() as java.net.HttpURLConnection
        c.requestMethod = "POST"
        c.connectTimeout = 15_000
        c.readTimeout = 20_000
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        val body = "chat_id=" + java.net.URLEncoder.encode(BuildConfig.CRASH_CHAT_ID, "UTF-8") + "&text=" + java.net.URLEncoder.encode(text.take(3800), "UTF-8")
        c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        val ok = c.responseCode == 200
        c.disconnect()
        ok
    } catch (e: Throwable) { false }

    /** A survey answer: kept until Telegram accepts it (so an offline phone sends it later), with no choice for the user beyond the switch. */
    fun sendSurvey(ctx: Context, id: String, text: String) {
        if (!enabled(ctx)) return
        prefs(ctx).edit().putString("pending_$id", text).apply()
        resendSurveys(ctx)
    }

    fun resendSurveys(ctx: Context) {
        if (!enabled(ctx)) return
        val waiting = prefs(ctx).all.filter { it.key.startsWith("pending_") && it.value is String }.map { it.key to it.value as String }
        if (waiting.isEmpty()) return
        Thread { for ((k, v) in waiting) if (post(v)) prefs(ctx).edit().remove(k).apply() }.start()
    }

    /** Background send; the report is only deleted after Telegram accepted it, so a failed send is tried again next start. */
    fun sendPending(ctx: Context) {
        val text = CrashLog.pending(ctx) ?: return
        Thread {
            try {
                val c = java.net.URL("https://api.telegram.org/bot${BuildConfig.CRASH_BOT_TOKEN}/sendMessage").openConnection() as java.net.HttpURLConnection
                c.requestMethod = "POST"
                c.connectTimeout = 15_000
                c.readTimeout = 20_000
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                val body = "chat_id=" + java.net.URLEncoder.encode(BuildConfig.CRASH_CHAT_ID, "UTF-8") +
                    "&text=" + java.net.URLEncoder.encode("Crash report\n" + text.take(3800), "UTF-8")
                c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                if (c.responseCode == 200) CrashLog.clear(ctx)
                c.disconnect()
            } catch (e: Throwable) { }
        }.start()
    }
}

class PriwinApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        CrashLog.checkLastExit(this)
        if (CrashReporter.enabled(this)) { CrashReporter.sendPending(this); CrashReporter.resendSurveys(this) }
    }
}

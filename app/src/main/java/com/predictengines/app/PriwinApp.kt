package com.predictengines.app

import android.app.Application
import android.content.Context
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/** Saves the crash message to a file so the next start can show it (and let the user copy it). */
object CrashLog {
    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, "last_crash.txt")

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = StringWriter()
                error.printStackTrace(PrintWriter(sw))
                val rt = Runtime.getRuntime()
                val text = "Priwin ${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})\n" +
                    "Time: ${java.util.Date()}\nThread: ${thread.name}\n" +
                    "Android ${android.os.Build.VERSION.RELEASE}, ${android.os.Build.MODEL}\n" +
                    "Memory: ${(rt.totalMemory() - rt.freeMemory()) / 1048576} MB used of ${rt.maxMemory() / 1048576} MB\n\n" + sw.toString()
                file(app).writeText(text.take(20000))
            } catch (e: Throwable) {
                // nothing more can be done
            }
            previous?.uncaughtException(thread, error)
        }
    }

    fun pending(ctx: Context): String? = try { file(ctx).takeIf { it.exists() }?.readText()?.takeIf { it.isNotBlank() } } catch (e: Exception) { null }

    fun clear(ctx: Context) { try { file(ctx).delete() } catch (e: Exception) { } }
}

class PriwinApp : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
    }
}

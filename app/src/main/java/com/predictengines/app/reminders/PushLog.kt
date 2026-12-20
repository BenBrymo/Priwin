package com.predictengines.app.reminders

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Priwin Picks: a tiny record of the push set-up and the last push, shown in Settings so a missing notification can be explained. */
object PushLog {
    private fun p(c: Context) = c.applicationContext.getSharedPreferences("push_log", Context.MODE_PRIVATE)
    private fun now() = SimpleDateFormat("EEE d MMM, HH:mm", Locale.getDefault()).format(Date())

    fun signup(c: Context, text: String) { p(c).edit().putString("signup", "$text · ${now()}").apply() }
    fun received(c: Context, text: String) { p(c).edit().putString("last", "${now()} · $text").apply() }

    fun signupText(c: Context): String = p(c).getString("signup", null) ?: "not tried yet (open the app once)"
    fun lastText(c: Context): String = p(c).getString("last", null) ?: "no push has reached this phone yet"
}

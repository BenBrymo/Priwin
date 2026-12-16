package com.predictengines.app.data

import android.content.Context
import android.os.SystemClock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * The date the premium lock goes by. It follows the server's clock (read from the date of every download), carried forward
 * with the phone's uptime clock, so changing the phone's date does not move it. Days are counted in UTC (Ghana time).
 */
object TrustedClock {
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("premium", Context.MODE_PRIVATE)

    private fun boots(ctx: Context): Int = try { android.provider.Settings.Global.getInt(ctx.contentResolver, android.provider.Settings.Global.BOOT_COUNT, 0) } catch (e: Throwable) { 0 }

    /** Remembers the server's time (from a response's Date header, in milliseconds; 0 = none). */
    fun note(ctx: Context, serverMillis: Long) {
        if (serverMillis <= 0L) return
        prefs(ctx).edit()
            .putLong("srv_ms", serverMillis).putLong("srv_up", SystemClock.elapsedRealtime()).putInt("srv_boot", boots(ctx))
            .apply()
    }

    fun synced(ctx: Context): Boolean = prefs(ctx).getLong("srv_ms", 0L) > 0L

    fun nowMillis(ctx: Context): Long {
        val p = prefs(ctx)
        val srv = p.getLong("srv_ms", 0L)
        val phone = System.currentTimeMillis()
        if (srv <= 0L) return phone
        // same boot: server time plus the time that has passed on the uptime clock (cannot be set by the user)
        if (p.getInt("srv_boot", -1) == boots(ctx) && SystemClock.elapsedRealtime() >= p.getLong("srv_up", 0L)) {
            return srv + (SystemClock.elapsedRealtime() - p.getLong("srv_up", 0L))
        }
        // after a restart: the phone's clock, but never earlier than the last time the server was heard
        return maxOf(phone, srv)
    }

    fun today(ctx: Context): LocalDate = Instant.ofEpochMilli(nowMillis(ctx)).atZone(ZoneOffset.UTC).toLocalDate()
}

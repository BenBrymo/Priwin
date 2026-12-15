package com.predictengines.app.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.predictengines.app.BuildConfig

/** Light or dark look. Only Priwin Picks (Lite) can be switched; Priwin stays dark. Dark is the default. */
object ThemeMode {
    const val DARK = 0
    const val LIGHT = 1
    const val SYSTEM = 2

    var mode by mutableIntStateOf(DARK)
        private set
    /** Whether the phone itself is in dark mode, kept up to date by the theme. */
    var systemDark by mutableStateOf(true)

    val isLight: Boolean get() = BuildConfig.LITE && (mode == LIGHT || (mode == SYSTEM && !systemDark))

    fun load(ctx: Context) {
        mode = try { ctx.getSharedPreferences("lite", Context.MODE_PRIVATE).getInt("theme_mode", DARK) } catch (e: Throwable) { DARK }
    }

    fun set(ctx: Context, value: Int) {
        mode = value
        try { ctx.getSharedPreferences("lite", Context.MODE_PRIVATE).edit().putInt("theme_mode", value).apply() } catch (e: Throwable) { }
    }
}

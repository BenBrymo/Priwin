package com.predictengines.app.ui.lite

/**
 * Remembers which entrance animations have already played since the app started, so they do not replay when a screen is
 * rebuilt (switching tabs and coming back, or the app returning from the background).
 */
internal object Played {
    private val seen = HashSet<String>()

    /** True the first time [key] is asked for in this app run, false after. */
    @Synchronized
    fun first(key: String): Boolean = seen.add(key)
}

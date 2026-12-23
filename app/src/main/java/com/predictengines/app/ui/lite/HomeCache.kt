package com.predictengines.app.ui.lite

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.predictengines.app.data.FixtureOverview
import com.predictengines.app.data.Slips
import com.predictengines.app.viewmodel.AppUiState
import java.time.LocalDate
import kotlinx.coroutines.delay

/** True while the lists or the data behind them are being worked out again, so what was read before may be out of date. */
internal val AppUiState.homeBusy: Boolean get() = topPicksLoading || importBusy || listsRefreshing

/**
 * What Home has already worked out. It is held by [LiteRoot], above the screen, so changing tabs or scrolling does not work
 * it out again. Every value is stored with the inputs it came from and is never handed out for different inputs.
 */
internal class HomeCache {
    /** Goes up each time a refresh starts; part of every key. */
    var generation by mutableIntStateOf(0)
        private set

    private var slipsKey: List<Any?>? = null
    private val slips = HashMap<String, List<Slips.Slip>>()
    private var fixtures by mutableStateOf<Pair<List<Any?>, List<FixtureOverview.Game>>?>(null)

    /** The slips of one list, built only when [key] changes or the list has not been built yet. Main thread only. */
    fun slips(key: List<Any?>, source: String, build: () -> List<Slips.Slip>): List<Slips.Slip> {
        if (slipsKey != key) {
            slips.clear()
            slipsKey = key
        }
        return slips.getOrPut(source, build)
    }

    fun games(key: List<Any?>): List<FixtureOverview.Game>? = fixtures?.takeIf { it.first == key }?.second

    /** The number of the newest fixture read; a read that is no longer the newest may not store its result. */
    private var newestLoad = 0

    /** Call before reading the fixtures, and pass the number to [storeGames]. Main thread only. */
    fun beginLoad(): Int = ++newestLoad

    fun storeGames(load: Int, key: List<Any?>, games: List<FixtureOverview.Game>) {
        if (load == newestLoad) fixtures = key to games
    }

    fun invalidate() {
        generation++
        newestLoad++
        slipsKey = null
        slips.clear()
        fixtures = null
    }
}

/** Today's date. It changes (and redraws its readers) only when the day does, including after the phone has slept. */
@Composable
internal fun rememberToday(): LocalDate {
    val owner = LocalLifecycleOwner.current
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                today = LocalDate.now()
                delay(60_000L - System.currentTimeMillis() % 60_000L)
            }
        }
    }
    return today
}

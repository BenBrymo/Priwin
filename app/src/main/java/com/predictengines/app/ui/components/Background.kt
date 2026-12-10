package com.predictengines.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Finished results kept for the whole app run, so a screen that is opened again shows them at once. */
object ComputeCache {
    private val store = HashMap<String, Pair<List<Any?>, Any?>>()

    @Synchronized fun put(name: String, keys: List<Any?>, value: Any?) { store[name] = keys to value }

    @Synchronized fun get(name: String): Pair<List<Any?>, Any?>? = store[name]
}

/**
 * Works [compute] out on a background thread whenever one of [keys] changes. It is null until the first result is ready;
 * the previous result stays while a newer one is being worked out, so a screen never freezes or blanks while it waits.
 * With a [cache] name the result is also kept for the whole app run (and can be filled early by [ComputeCache.put]),
 * so opening the screen again shows it straight away.
 */
@Composable
fun <T> rememberAsync(vararg keys: Any?, cache: String? = null, compute: () -> T): T? {
    val keyList = keys.toList()
    @Suppress("UNCHECKED_CAST")
    val start = cache?.let { ComputeCache.get(it)?.second as T? }
    val s = produceState<T?>(start, *keys) {
        if (cache != null) {
            val hit = ComputeCache.get(cache)
            if (hit != null && hit.first == keyList) {
                @Suppress("UNCHECKED_CAST")
                value = hit.second as T
                return@produceState
            }
        }
        val r = withContext(Dispatchers.Default) { compute() }
        value = r
        if (cache != null) ComputeCache.put(cache, keyList, r)
    }
    return s.value
}

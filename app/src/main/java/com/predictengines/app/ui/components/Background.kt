package com.predictengines.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Works [compute] out on a background thread whenever one of [keys] changes. It is null until the first result is ready;
 * the previous result stays while a newer one is being worked out, so a screen never freezes or blanks while it waits.
 */
@Composable
fun <T> rememberAsync(vararg keys: Any?, compute: () -> T): T? {
    val s = produceState<T?>(null, *keys) { value = withContext(Dispatchers.Default) { compute() } }
    return s.value
}

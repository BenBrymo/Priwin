package com.predictengines.app.ui.screens

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.SecondaryButton
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.TextMuted
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Shows how much memory the app uses and which saved files are biggest, so a crash from low memory can be traced. */
@Composable
internal fun MemoryCard() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<String?>(null) }
    AppCard(
        title = "Memory check",
        subtitle = "If the app closes by itself, press this and send me the text. It shows the memory in use and the biggest saved files.",
        accentColor = DrawAmber
    ) {
        SecondaryButton("Check memory now", onClick = {
            scope.launch {
                report = withContext(Dispatchers.IO) {
                    val rt = Runtime.getRuntime()
                    val mb = 1024 * 1024
                    val mi = android.os.Debug.MemoryInfo()
                    android.os.Debug.getMemoryInfo(mi)
                    fun stat(k: String) = (mi.getMemoryStat(k)?.toLongOrNull() ?: 0L) / 1024
                    val sb = StringBuilder()
                    sb.append("Java heap: ${(rt.totalMemory() - rt.freeMemory()) / mb} MB of ${rt.maxMemory() / mb} MB\n")
                    sb.append("Native: ${android.os.Debug.getNativeHeapAllocatedSize() / mb} MB\n")
                    sb.append("Total (pss): ${mi.totalPss / 1024} MB · java ${stat("summary.java-heap")} · native ${stat("summary.native-heap")} · graphics ${stat("summary.graphics")} · other ${stat("summary.private-other")}\n\nBiggest files:\n")
                    val all = ctx.filesDir.walkTopDown().filter { it.isFile }.sortedByDescending { it.length() }.take(10).toList()
                    all.forEach { sb.append("${it.relativeTo(ctx.filesDir).path}: ${it.length() / 1024} KB\n") }
                    val prefs = File(ctx.applicationInfo.dataDir, "shared_prefs").takeIf { it.exists() }?.listFiles()?.sortedByDescending { it.length() }?.take(4).orEmpty()
                    prefs.forEach { sb.append("prefs ${it.name}: ${it.length() / 1024} KB\n") }
                    sb.toString()
                }
            }
        })
        report?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = TextMuted) }
    }
}

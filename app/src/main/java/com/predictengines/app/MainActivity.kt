package com.predictengines.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import com.predictengines.app.ui.AppRoot
import com.predictengines.app.ui.theme.PredictEnginesTheme
import com.predictengines.app.viewmodel.AppViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: AppViewModel by viewModels()

    override fun onStart() { super.onStart(); com.predictengines.app.reminders.PackWatch.appVisible = true }
    override fun onStop() { com.predictengines.app.reminders.PackWatch.appVisible = false; super.onStop() }

    private val askNotif = registerForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark app: transparent bars with light icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        // Keep the daily pick reminder's alarm in step with its settings.
        com.predictengines.app.reminders.ReminderScheduler.sync(this)
        com.predictengines.app.ui.theme.ThemeMode.load(this)
        com.predictengines.app.data.PremiumLite.init(this)
        if (BuildConfig.LITE) {
            // look for new slips in the background, and ask once for the right to show a notification
            com.predictengines.app.reminders.PackWatch.schedule(this)
            com.predictengines.app.push.Push.start(this)
            if (android.os.Build.VERSION.SDK_INT >= 33 && !com.predictengines.app.reminders.PackWatch.canNotify(this)) {
                val sp = getSharedPreferences("pack_notify", MODE_PRIVATE)
                if (!sp.getBoolean("asked", false)) {
                    sp.edit().putBoolean("asked", true).apply()
                    askNotif.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
        setContent {
            PredictEnginesTheme {
                val light = com.predictengines.app.ui.theme.ThemeMode.isLight
                androidx.compose.runtime.LaunchedEffect(light) {
                    enableEdgeToEdge(
                        statusBarStyle = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                }
                if (BuildConfig.LITE) com.predictengines.app.ui.lite.LiteRoot(viewModel) else AppRoot(viewModel)
                CrashDialog()
            }
        }
    }
}

/** After a crash, the next start asks whether to send the report to the developer. */
@androidx.compose.runtime.Composable
private fun CrashDialog() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(CrashLog.pending(ctx)) }
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val msg = text ?: return
    // with automatic sending on, the report is already on its way
    if (CrashReporter.enabled(ctx)) return
    if (BuildConfig.LITE) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { CrashLog.clear(ctx); text = null },
            title = { androidx.compose.material3.Text("Priwin Picks closed unexpectedly") },
            text = { androidx.compose.material3.Text("Would you like to send a crash report to the developer? It only holds the error details, not your bets.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    com.predictengines.app.ui.screens.Contact.telegram(ctx, "Crash report\n" + msg.take(3800))
                    CrashLog.clear(ctx); text = null
                }) { androidx.compose.material3.Text("Send on Telegram") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { CrashLog.clear(ctx); text = null }) { androidx.compose.material3.Text("No thanks") }
            }
        )
        return
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { CrashLog.clear(ctx); text = null },
        title = { androidx.compose.material3.Text("The app closed unexpectedly") },
        text = {
            androidx.compose.foundation.layout.Column {
                androidx.compose.material3.Text("Tap Send on Telegram. The report is copied and the chat opens, so paste it there.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
                androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(8.dp))
                androidx.compose.foundation.layout.Box(
                    androidx.compose.ui.Modifier.heightIn(max = 280.dp).verticalScroll(androidx.compose.foundation.rememberScrollState())
                ) {
                    androidx.compose.material3.Text(msg.take(6000), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                clip.setText(androidx.compose.ui.text.AnnotatedString(msg))
                com.predictengines.app.ui.screens.Contact.telegram(ctx, "Crash report\n" + msg.take(3800))
            }) { androidx.compose.material3.Text("Send on Telegram") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { CrashLog.clear(ctx); text = null }) { androidx.compose.material3.Text("Close") }
        }
    )
}

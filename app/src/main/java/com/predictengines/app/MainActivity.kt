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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dark app: transparent bars with light icons.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        // Keep the daily pick reminder's alarm in step with its settings.
        com.predictengines.app.reminders.ReminderScheduler.sync(this)
        setContent {
            PredictEnginesTheme {
                if (BuildConfig.LITE) com.predictengines.app.ui.lite.LiteRoot(viewModel) else AppRoot(viewModel)
                CrashDialog()
            }
        }
    }
}

/** After a crash, the next start shows the message here so it can be copied and sent. */
@androidx.compose.runtime.Composable
private fun CrashDialog() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(CrashLog.pending(ctx)) }
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    val msg = text ?: return
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { CrashLog.clear(ctx); text = null },
        title = { androidx.compose.material3.Text("The app closed unexpectedly") },
        text = {
            androidx.compose.foundation.layout.Column {
                androidx.compose.material3.Text("Tap Copy, then paste the message to Claude.", style = androidx.compose.material3.MaterialTheme.typography.bodyMedium)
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
                android.widget.Toast.makeText(ctx, "Copied", android.widget.Toast.LENGTH_SHORT).show()
            }) { androidx.compose.material3.Text("Copy") }
        },
        dismissButton = {
            androidx.compose.material3.TextButton(onClick = { CrashLog.clear(ctx); text = null }) { androidx.compose.material3.Text("Close") }
        }
    )
}

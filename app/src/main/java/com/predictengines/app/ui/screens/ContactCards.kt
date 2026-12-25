package com.predictengines.app.ui.screens

import com.predictengines.app.ui.theme.TextSecondary
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.ColumnScope
import com.predictengines.app.ui.theme.TextPrimary
import androidx.compose.ui.semantics.heading
import com.predictengines.app.ui.theme.OutlineSubtle
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.predictengines.app.BuildConfig
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.components.SecondaryButton
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.TextMuted
import java.time.LocalDate
import java.time.temporal.IsoFields

/** Where messages to the developer go. */
internal object Contact {
    const val WHATSAPP = "233558507926"
    const val TELEGRAM = "Benbrymo"

    fun header() = "${BuildConfig.VERSION_NAME} · ${android.os.Build.MODEL} · Android ${android.os.Build.VERSION.RELEASE}"

    private fun open(ctx: Context, url: String) {
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (e: Throwable) { Toast.makeText(ctx, "Couldn't open the app. Please try again.", Toast.LENGTH_LONG).show() }
    }

    /** Premium code request: the premium bot (instant, with the ID already filled in) when it is set up, else WhatsApp. */
    fun premiumRequest(ctx: Context, id: String, whatsAppText: String) {
        if (com.predictengines.app.data.Support.PREMIUM_BOT.isNotBlank()) open(ctx, "https://t.me/${com.predictengines.app.data.Support.PREMIUM_BOT}?start=$id")
        else whatsApp(ctx, whatsAppText)
    }

    /** Opens a WhatsApp chat with the message already typed. */
    fun whatsApp(ctx: Context, text: String) = open(ctx, "https://wa.me/$WHATSAPP?text=" + Uri.encode(text.take(3500)))

    /** Telegram cannot be given a typed message, so it is copied: open the chat and paste it. */
    fun telegram(ctx: Context, text: String) {
        try {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Priwin", text))
            Toast.makeText(ctx, "Message copied. Paste it in the chat.", Toast.LENGTH_LONG).show()
        } catch (e: Throwable) { }
        open(ctx, "https://t.me/$TELEGRAM")
    }
}

/** A request, complaint or feedback, sent to the developer on WhatsApp or Telegram. */
@Composable
internal fun ContactCard(initialText: String = "", initialKind: String = "Feedback") {
    val ctx = LocalContext.current
    var kind by remember { mutableStateOf(initialKind) }
    var text by remember { mutableStateOf(initialText) }
    fun message() = "[$kind] Priwin ${Contact.header()}\n\n${text.trim()}"
    val lite = com.predictengines.app.BuildConfig.LITE
    val intro = "Send a request, a complaint or feedback. It opens WhatsApp or Telegram with your message ready."
    val body: @Composable ColumnScope.() -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Request", "Complaint", "Feedback").forEach { k -> PillChip(k, selected = kind == k, onClick = { kind = k }) }
        }
        OutlinedTextField(value = text, onValueChange = { text = it.take(1500) }, label = { Text("Your message") }, minLines = 3, modifier = Modifier.fillMaxWidth())
        if (com.predictengines.app.CrashReporter.configured) {
            var auto by remember { mutableStateOf(com.predictengines.app.CrashReporter.enabled(ctx)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Send crash reports and survey answers automatically", style = MaterialTheme.typography.bodyMedium, color = if (lite) TextPrimary else Color.Unspecified)
                    Text("Crash details, your survey answers, your ID, phone model and app version. No bets.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                }
                androidx.compose.material3.Switch(checked = auto, onCheckedChange = { auto = it; com.predictengines.app.CrashReporter.setAuto(ctx, it) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton("WhatsApp", onClick = { Contact.whatsApp(ctx, message()) }, enabled = text.isNotBlank(), modifier = Modifier.weight(1f))
            SecondaryButton("Telegram", onClick = { Contact.telegram(ctx, message()) }, enabled = text.isNotBlank(), modifier = Modifier.weight(1f))
        }
    }
    // Priwin Picks sets the form straight on the page; Priwin keeps its card
    if (lite) Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Opens WhatsApp or Telegram with your message ready.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        body()
    } else AppCard(title = "Contact us", subtitle = intro, accentColor = IndigoPrimary, content = body)
}

private data class Q(val ask: String, val answers: List<String>)

private val QUESTIONS = listOf(
    Q("How useful were this week's picks?", listOf("Very useful", "Okay", "Not useful")),
    Q("Which list do you use most?", listOf("Handicap", "Goals", "Corners", "Slips")),
    Q("What should we add next?", listOf("More leagues", "Cards", "Live updates", "Something else")),
    Q("How easy is the app to use?", listOf("Very easy", "Okay", "Confusing"))
)

/** One small question a week, inside the page (never a popup). Tap an answer; sending it is optional. */
@Composable
internal fun SurveyCard() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.applicationContext.getSharedPreferences("survey", Context.MODE_PRIVATE) }
    val today = LocalDate.now()
    val week = "${today.get(IsoFields.WEEK_BASED_YEAR)}-${today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"
    val q = QUESTIONS[(today.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)) % QUESTIONS.size]
    var answer by remember { mutableStateOf(prefs.getString("a_$week", null)) }
    var hidden by remember { mutableStateOf(prefs.getBoolean("h_$week", false)) }
    var justAnswered by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(justAnswered) {
        if (justAnswered) { kotlinx.coroutines.delay(2000); hidden = true; prefs.edit().putBoolean("h_$week", true).apply() }
    }
    // already answered in an earlier visit: nothing to show
    if (hidden || (answer != null && !justAnswered)) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!BuildConfig.LITE) HorizontalDivider(color = OutlineSubtle)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(q.ask, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f).semantics { heading() })
            TextButton(onClick = { hidden = true; prefs.edit().putBoolean("h_$week", true).apply() }) { Text("✕", color = TextMuted, modifier = Modifier.semantics { contentDescription = "Dismiss question" }) }
        }
        if (answer == null) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(q.answers) { a ->
                    PillChip(a, selected = false, onClick = {
                        answer = a; justAnswered = true; prefs.edit().putString("a_$week", a).apply()
                        // goes to the developer's Telegram by itself, with the user's ID
                        com.predictengines.app.CrashReporter.sendSurvey(ctx, week, "Survey\n${q.ask}\n→ $a\nID: ${com.predictengines.app.data.PremiumLite.userId(ctx)}\n${Contact.header()}")
                    })
                }
            }
        } else {
            Text("Thanks!", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
    }
}

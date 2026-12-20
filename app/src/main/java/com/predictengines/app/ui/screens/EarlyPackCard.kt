package com.predictengines.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.EarlyPack
import com.predictengines.app.data.FixtureOverview
import com.predictengines.app.data.SecondaryCheck
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.components.SecondaryButton
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Data tab (Pro): publish the locked Monday early pack and make codes for premium users. */
@Composable
internal fun EarlyPackCard(state: AppUiState) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val week = remember { EarlyPack.weekId() }
    var guardEarly by remember { mutableStateOf(false) }
    val enabled = remember(state.leagues, state.handicapPicks) { state.leagues.filter { SecondaryCheck.enabled(it.id) }.map { it.name } }
    val split by produceState<EarlyPack.Split?>(null, state.handicapPicks, state.leagues, state.topPicksLoading) {
        if (!state.topPicksLoading) value = withContext(Dispatchers.IO) {
            // slips switched off in the Handicap list are left out of the early pack too, and then the 50 limit does not apply
            val off = com.predictengines.app.data.SlipSharing.offKeys(com.predictengines.app.data.ListPicksStore.HANDICAP, week)
            val picks = if (off.isEmpty()) state.handicapPicks else state.handicapPicks.filter { com.predictengines.app.data.SlipLayout.keyOf(it) !in off }
            EarlyPack.split(picks, FixtureOverview.upcoming(state.leagues), cap = if (off.isEmpty()) EarlyPack.MAX_EARLY else Int.MAX_VALUE)
        }
    }
    var message by remember { mutableStateOf<String?>(null) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri: Uri? ->
        val s = split
        if (uri != null && s != null) {
            val ok = try {
                ctx.contentResolver.openOutputStream(uri, "wt")?.use { it.write(EarlyPack.build(s.locked, week).toByteArray(Charsets.UTF_8)) } != null
            } catch (e: Exception) { false }
            message = if (ok) "Saved early.txt with ${s.locked.size} picks for the week of $week. Upload it next to pack.zip on GitHub." else "Couldn't save the file."
        }
    }

    AppCard(
        title = "Early pack (premium)",
        subtitle = "Monday (Part 1): publish the Handicap picks for every game this week, each team's first game only, at most 50, in the list's order. A team's second game waits for Thursday's pack (Part 2).",
        accentColor = WinGreen
    ) {
        Text(
            if (enabled.isEmpty()) "Tip: switch on secondary data for leagues whose weekend results are not in your main file yet."
            else "Secondary data is on for: ${enabled.joinToString(", ")}",
            style = MaterialTheme.typography.labelMedium, color = TextMuted
        )
        split?.let {
            Text("Week of $week: ${it.locked.size} early picks to publish, ${it.heldBack.size} held back until Thursday (a team plays twice).", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        }
        var thuOn by remember { mutableStateOf(com.predictengines.app.data.PackStamp.thursdayOn()) }
        Text(
            if (thuOn) "Thursday pack is ON for this week. Make the pack again so Priwin Picks unlocks the new slips."
            else "Thursday pack is OFF. Priwin Picks stays on \"slips are being updated\" until you publish it.",
            style = MaterialTheme.typography.labelMedium, color = if (thuOn) WinGreen else TextMuted
        )
        PrimaryButton(
            text = if (thuOn) "Switch Thursday pack off" else "Publish Thursday pack", color = WinGreen, modifier = Modifier.fillMaxWidth(),
            onClick = { thuOn = !thuOn; com.predictengines.app.data.PackStamp.setThursday(thuOn) }
        )
        PrimaryButton(
            text = "Publish early pack", color = WinGreen, modifier = Modifier.fillMaxWidth(),
            enabled = (split?.locked?.isNotEmpty() == true),
            onClick = { guardEarly = true }
        )
        if (guardEarly) PublishGuard(state, "early", onGo = { saver.launch("early.txt") }, onDone = { guardEarly = false })
        message?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = TextMuted) }
    }

    var userId by remember { mutableStateOf("") }
    var trial by remember { mutableStateOf(true) }
    var nextWeek by remember { mutableStateOf(LocalDate.now().dayOfWeek.value > 3) }
    var code by remember { mutableStateOf<String?>(null) }
    var seedAsk by remember { mutableStateOf(false) }
    if (seedAsk) AlertDialog(
        onDismissRequest = { seedAsk = false },
        title = { Text("Copy the bot seed?") },
        text = { Text("This secret lets the premium bot make codes exactly like this screen. Paste it ONLY into the secret box called SEED on the bot host (Cloudflare). Never send it in a chat or put it in a file.") },
        confirmButton = { TextButton(onClick = { clipboard.setText(AnnotatedString(EarlyPack.seedForBot())); seedAsk = false; message = "Bot seed copied. Paste it into the SEED secret, then clear your clipboard." }) { Text("Copy") } },
        dismissButton = { TextButton(onClick = { seedAsk = false }) { Text("Cancel") } }
    )
    AppCard(
        title = "Premium codes",
        subtitle = "Make a code for a user. It opens only the weeks you choose. Trial: 4 weeks (a month), free. Paid: 4 weeks, GHS 19. Send it on WhatsApp.",
        accentColor = WinGreen
    ) {
        OutlinedTextField(value = userId, onValueChange = { userId = it.uppercase().take(12); code = null }, label = { Text("User ID (from their message)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillChip("Trial · 4 weeks", selected = trial, onClick = { trial = true; code = null })
            PillChip("Paid · 4 weeks", selected = !trial, onClick = { trial = false; code = null })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillChip("Start this week", selected = !nextWeek, onClick = { nextWeek = false; code = null })
            PillChip("Start next week", selected = nextWeek, onClick = { nextWeek = true; code = null })
        }
        PrimaryButton(
            text = "Make code", modifier = Modifier.fillMaxWidth(), enabled = userId.length >= 3,
            onClick = { code = EarlyPack.makeCode(userId, if (nextWeek) EarlyPack.weekAfter(week, 1) else week, 4, if (trial) "trial" else "paid") }
        )
        TextButton(onClick = { seedAsk = true }) { Text("Copy bot seed (secret)", color = TextMuted) }
        code?.let { c ->
            SelectionContainer { Text(c, style = MaterialTheme.typography.bodySmall, color = TextPrimary) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                SecondaryButton("Copy", onClick = { clipboard.setText(AnnotatedString(c)) })
                SecondaryButton("Share", onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, c) }
                    ctx.startActivity(Intent.createChooser(send, "Send code"))
                })
            }
        }
    }
}

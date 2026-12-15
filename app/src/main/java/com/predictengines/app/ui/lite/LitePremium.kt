package com.predictengines.app.ui.lite

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.PremiumLite
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.screens.Contact
import com.predictengines.app.ui.theme.*

private const val PRICE = "GHS 29 a month"

/** The Premium page: user ID, code box, trial or expiry status, and the early picks. */
@Composable
fun LitePremiumContent() {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val id = remember { PremiumLite.userId(ctx) }
    var typed by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { PremiumLite.refresh(ctx) }
    val status = PremiumLite.status(ctx)
    val picks = PremiumLite.picks

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (status) {
            is PremiumLite.Status.Active -> AppCard(
                title = if (status.kind == "trial") "Free trial" else "Premium",
                subtitle = (if (status.kind == "trial") "Week ${status.week} of ${status.weeks}" else "Week ${status.week} of ${status.weeks} paid") +
                    " · ${status.daysLeft} ${if (status.daysLeft == 1) "day" else "days"} left",
                accentColor = WinGreen
            ) {
                Text("You get each week's early picks on Monday. The normal lists come on Thursday.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                if (status.daysLeft <= 7) {
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton("Continue for $PRICE", onClick = { Contact.whatsApp(ctx, "Hello, I want to continue Priwin Picks premium ($PRICE). My user ID is $id.") })
                }
            }
            is PremiumLite.Status.Expired -> AppCard(title = "Your premium has ended", subtitle = "The normal lists on Thursday are still free.", accentColor = DrawAmber) {
                PrimaryButton("Continue for $PRICE", onClick = { Contact.whatsApp(ctx, "Hello, I want to continue Priwin Picks premium ($PRICE). My user ID is $id.") })
            }
            is PremiumLite.Status.NotYet -> AppCard(title = "Your code is ready", subtitle = "It starts on ${status.startsOn}.", accentColor = IndigoPrimary) {}
            else -> AppCard(
                title = "Get the picks early",
                subtitle = "Premium members get the week's picks on Monday. Everyone else gets them on Thursday.",
                accentColor = IndigoPrimary
            ) {
                Text("Try it free for 3 weeks. Then $PRICE, paid by Mobile Money.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                PrimaryButton("Start free trial", onClick = { Contact.whatsApp(ctx, "Hello, I want the 3 week free trial of Priwin Picks premium. My user ID is $id.") })
            }
        }

        AppCard(title = "Your user ID", subtitle = "Send this ID with your request. A code only works with its own ID.", accentColor = IndigoPrimary) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(id, style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = { clip.setText(AnnotatedString(id)) }) { Text("Copy") }
            }
        }

        AppCard(title = "I have a code", subtitle = null, accentColor = IndigoPrimary) {
            OutlinedTextField(
                value = typed, onValueChange = { typed = it; error = null },
                modifier = Modifier.fillMaxWidth(), placeholder = { Text("Paste your code") }, maxLines = 3
            )
            error?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = LossRed, modifier = Modifier.padding(top = 4.dp)) }
            (status as? PremiumLite.Status.WrongId)?.let {
                Text("The saved code is for another ID (${it.codeFor}).", style = MaterialTheme.typography.labelMedium, color = LossRed, modifier = Modifier.padding(top = 4.dp))
            }
            if (status is PremiumLite.Status.Invalid) Text("The saved code isn't valid.", style = MaterialTheme.typography.labelMedium, color = LossRed, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Use code", onClick = {
                    error = PremiumLite.setCode(ctx, typed)
                    if (error == null) { typed = ""; PremiumLite.refresh(ctx) }
                }, enabled = typed.isNotBlank())
                if (PremiumLite.code(ctx).isNotBlank()) TextButton(onClick = { PremiumLite.clearCode(ctx) }) { Text("Remove code", color = TextMuted) }
            }
        }

        if (status is PremiumLite.Status.Active) EarlyList(picks, PremiumLite.loading, PremiumLite.onlineWeek) else Preview()
        PremiumLite.note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = TextMuted) }
    }
}

@Composable
private fun EarlyList(picks: List<PremiumLite.EarlyPick>, loading: Boolean, week: String?) {
    AppCard(
        title = "Early picks",
        subtitle = if (loading) "Checking for this week's list..." else if (picks.isEmpty()) "This week's early list isn't open yet. It comes out on Monday." else "${picks.size} games · week of $week",
        accentColor = WinGreen
    ) {
        if (loading) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth(), color = IndigoPrimary)
        picks.forEach { p ->
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text("${p.home} v ${p.away}", style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
                    Box(Modifier.clip(RoundedCornerShape(50)).background(WinGreen.copy(alpha = 0.2f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Text("Early", style = MaterialTheme.typography.labelSmall, color = WinGreen)
                    }
                }
                Text(p.label, style = MaterialTheme.typography.bodyMedium, color = WinGreen)
                Text("${p.league} · ${p.date} ${p.time}" + if (p.confidence > 0) " · ${p.confidence}%" else "", style = MaterialTheme.typography.labelSmall, color = TextMuted)
            }
        }
    }
}

/** What a free user sees: that an early list exists, blurred out, and when the normal lists arrive. */
@Composable
private fun Preview() {
    val days = PremiumLite.daysToThursday()
    AppCard(
        title = "This week's early picks",
        subtitle = if (days == 0) "The normal lists are out now." else "The normal lists arrive in $days ${if (days == 1) "day" else "days"} (Thursday).",
        accentColor = IndigoPrimary
    ) {
        repeat(4) {
            Column(Modifier.padding(vertical = 5.dp)) {
                Box(Modifier.fillMaxWidth(0.7f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(CardSurfaceAlt))
                Spacer(Modifier.height(5.dp))
                Box(Modifier.fillMaxWidth(0.4f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(OutlineSubtle))
            }
        }
        Text("Locked. Premium members see these on Monday.", style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
    }
}

/** A small card for the Home screen. */
@Composable
fun PremiumHomeBanner(onOpen: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { PremiumLite.refresh(ctx) }
    val status = PremiumLite.status(ctx)
    val text = when {
        status is PremiumLite.Status.Active && PremiumLite.picks.isNotEmpty() -> "Early picks are ready: ${PremiumLite.picks.size} games"
        status is PremiumLite.Status.Active -> "Premium: this week's early list comes on Monday"
        status is PremiumLite.Status.Expired -> "Your premium has ended. Tap to continue"
        else -> "Premium: get the week's picks on Monday, not Thursday"
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardSurface)
            .clickableNoRipple(onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(WinGreen))
        Spacer(Modifier.size(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
        Text("Open", style = MaterialTheme.typography.labelLarge, color = IndigoPrimary)
    }
}

private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier = this.then(Modifier.clickable(onClick = onClick))

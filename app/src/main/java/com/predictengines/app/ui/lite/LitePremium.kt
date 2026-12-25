package com.predictengines.app.ui.lite

import com.predictengines.app.ui.theme.ThemeMode
import com.predictengines.app.ui.theme.OnAccent
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.layout.ColumnScope
import com.predictengines.app.ui.theme.BrandPrimary
import com.predictengines.app.ui.theme.BrandPrimaryText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.core.animateFloat
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.PremiumLite
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.screens.Contact
import com.predictengines.app.ui.theme.*

private const val PRICE = "GHS 19 a month"

/** The Premium page: status, trial, user ID and code. The early picks themselves are in the slips and lists. */
@Composable
fun LitePremiumContent() {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val id = remember { PremiumLite.userId(ctx) }
    var typed by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmStop by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { PremiumLite.markTrialIfNeeded(ctx); PremiumLite.refresh(ctx) }
    val status = PremiumLite.status(ctx)
    val trialOn = status is PremiumLite.Status.Active && status.kind == "trial"

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (status) {
            is PremiumLite.Status.Active -> PremiumStatus(
                title = if (status.kind == "trial") "Free trial is on" else "Premium is on",
                subtitle = "Week ${status.week} of ${status.weeks} · ${status.daysLeft} ${if (status.daysLeft == 1) "day" else "days"} left"
            ) {
                Text(
                    "Your early picks are in This week's slips on Monday. The normal lists come on Thursday." +
                        if (PremiumLite.tops.isNotEmpty()) " This week: ${PremiumLite.tops.size} early games." else "",
                    style = MaterialTheme.typography.bodyMedium, color = TextSecondary
                )
                if (status.daysLeft <= 7) {
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton("Continue for $PRICE", onClick = { Contact.premiumRequest(ctx, id, "Hello, I want to continue Priwin Picks premium ($PRICE). My user ID is $id.") })
                }
                Text(PremiumLite.diag(ctx), style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 6.dp))
                if (trialOn) TextButton(onClick = { confirmStop = true }) { Text("Stop free trial", color = TextMuted) }
            }
            is PremiumLite.Status.Expired -> PremiumStatus(title = "Your premium has ended", subtitle = "Thursday's lists are still free.") {
                PrimaryButton("Continue for $PRICE", onClick = { Contact.premiumRequest(ctx, id, "Hello, I want to continue Priwin Picks premium ($PRICE). My user ID is $id.") })
            }
            is PremiumLite.Status.NotYet -> PremiumStatus(title = "Your code is ready", subtitle = "It starts on ${status.startsOn}.") {}
            else -> if (PremiumLite.trialUsed(ctx)) PremiumBanner(
                cta = "Buy premium · $PRICE", showTrial = false,
                onCta = { Contact.premiumRequest(ctx, id, "Hello, I want to buy Priwin Picks premium ($PRICE). My user ID is $id.") }
            ) else PremiumBanner(
                cta = "Start free trial", onCta = { Contact.premiumRequest(ctx, id, "Hello, I want the 1 month free trial of Priwin Picks premium. My user ID is $id.") }
            )
        }

        PremiumSection("Your user ID") {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(id, style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                TextButton(onClick = { clip.setText(AnnotatedString(id)) }) { Text("Copy") }
            }
        }

        if (status !is PremiumLite.Status.Active) PremiumSection("I have a code") {
            OutlinedTextField(
                value = typed, onValueChange = { typed = it; error = null },
                modifier = Modifier.fillMaxWidth(), placeholder = { Text("Paste your code") }, maxLines = 3
            )
            error?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = LossRed, modifier = Modifier.padding(top = 4.dp)) }
            if (status is PremiumLite.Status.Invalid) Text("The saved code doesn't work on this phone.", style = MaterialTheme.typography.labelMedium, color = LossRed, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PrimaryButton("Use code", onClick = {
                    error = PremiumLite.setCode(ctx, typed)
                    if (error == null) { typed = ""; PremiumLite.refresh(ctx) }
                }, enabled = typed.isNotBlank())
                if (PremiumLite.code(ctx).isNotBlank()) TextButton(onClick = { PremiumLite.clearCode(ctx) }) { Text("Remove code", color = TextMuted) }
            }
        }

        if (status !is PremiumLite.Status.Active) Preview()
        PremiumLite.note?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = TextMuted) }
    }
    if (confirmStop) androidx.compose.material3.AlertDialog(
        onDismissRequest = { confirmStop = false },
        title = { Text("Stop the free trial?") },
        text = { Text("You will go back to the normal lists on Thursday. You can ask for a new code any time.") },
        confirmButton = { TextButton(onClick = { PremiumLite.clearCode(ctx); confirmStop = false }) { Text("Stop trial") } },
        dismissButton = { TextButton(onClick = { confirmStop = false }) { Text("Keep it") } }
    )
}

/** Where the membership stands: the one tinted block of the page. */
@Composable
private fun PremiumStatus(title: String, subtitle: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceSecondary).padding(16.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary, modifier = Modifier.semantics { heading() })
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(bottom = 8.dp))
        content()
    }
}

/** A part of the page: a line, a heading and its content, with no card. */
@Composable
private fun PremiumSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HorizontalDivider(color = OutlineSubtle)
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.padding(top = 8.dp).semantics { heading() })
        content()
    }
}

/** What a free user sees: that an early list exists, blurred out, and when the normal lists arrive. */
@Composable
private fun Preview() {
    val days = PremiumLite.daysToThursday()
    PremiumSection("This week's early picks") {
        Text(
            if (days == 0) "The normal lists are out now." else "Normal lists in $days ${if (days == 1) "day" else "days"} (Thursday).",
            style = MaterialTheme.typography.bodySmall, color = TextSecondary
        )
        repeat(4) {
            Column(Modifier.padding(vertical = 5.dp)) {
                Box(Modifier.fillMaxWidth(0.7f).height(14.dp).clip(RoundedCornerShape(4.dp)).background(SurfaceSecondary))
                Spacer(Modifier.height(5.dp))
                Box(Modifier.fillMaxWidth(0.4f).height(12.dp).clip(RoundedCornerShape(4.dp)).background(OutlineSubtle))
            }
        }
        Text("Locked. Premium members see these on Monday.", style = MaterialTheme.typography.labelMedium, color = TextMuted, modifier = Modifier.padding(top = 4.dp))
    }
}

/** The Home screen's premium spot: the big banner for free users (closable for 3 days), a small status line for members. */
@Composable
fun PremiumHomeBanner(onOpen: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { PremiumLite.refresh(ctx) }
    val status = PremiumLite.status(ctx)
    if (status !is PremiumLite.Status.Active) {
        if (!PremiumLite.bannerHidden(ctx)) PremiumBanner(
            cta = if (status is PremiumLite.Status.Expired) "Continue for $PRICE" else "Unlock premium",
            onCta = onOpen, onClose = { PremiumLite.snoozeBanner(ctx) }
        )
        return
    }
    val text = if (PremiumLite.tops.isNotEmpty()) "Early picks are in This week's slips: ${PremiumLite.tops.size} games" else "Premium: this week's early list comes on Monday"
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardSurface)
            .clickable(onClick = onOpen).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(WinGreen))
        Spacer(Modifier.size(10.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
        Text("Open", style = MaterialTheme.typography.labelLarge, color = BrandPrimaryText)
    }
}

/** The premium advert: a slowly moving violet gradient, three reasons and one button. */
@Composable
fun PremiumBanner(cta: String, onCta: () -> Unit, onClose: (() -> Unit)? = null, showTrial: Boolean = true) {
    val move by androidx.compose.animation.core.rememberInfiniteTransition(label = "bannerGradient").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(7000, easing = androidx.compose.animation.core.LinearEasing), androidx.compose.animation.core.RepeatMode.Reverse),
        label = "move"
    )
    val w = 900f
    val brush = androidx.compose.ui.graphics.Brush.linearGradient(
        colors = listOf(Color(0xFF30264E), Color(0xFF57458B), Color(0xFF30264E)),
        start = androidx.compose.ui.geometry.Offset(-w + move * w, 0f),
        end = androidx.compose.ui.geometry.Offset(move * w + w, 700f)
    )
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(brush)) {
        Column(
            Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(Icons.Filled.WorkspacePremium, contentDescription = null, tint = Color(0xFFC1B4F4), modifier = Modifier.size(44.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("UPGRADE", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                Box(Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFC1B4F4)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("PRO", style = MaterialTheme.typography.labelLarge, color = Color(0xFF171426), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                }
            }
            Text("Get slips as early as Monday", style = MaterialTheme.typography.titleSmall, color = Color.White)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BannerPoint(Icons.Filled.Bolt, "Early picks in your slips", "See the week's games days before everyone")
                if (showTrial) BannerPoint(Icons.Filled.CardGiftcard, "Try it free for 1 month", "No payment to start")
                BannerPoint(Icons.Filled.Payments, "$PRICE", "Pay by Mobile Money, stop any time")
            }
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .clickable(onClick = onCta).padding(vertical = 14.dp),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) { Text(cta, style = MaterialTheme.typography.titleMedium, color = Color(0xFF30264E), fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) }
        }
        if (onClose != null) IconButton(onClick = onClose, modifier = Modifier.align(androidx.compose.ui.Alignment.TopEnd)) {
            Icon(Icons.Filled.Close, contentDescription = "Hide for now", tint = Color.White.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun BannerPoint(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String) {
    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.22f)), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
        }
        Column {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text(sub, style = MaterialTheme.typography.labelMedium, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

/**
 * Free users, Monday to Wednesday: no real slips are drawn at all. They see plain placeholder lines with a note on top,
 * the same on every phone, so nothing real is hidden underneath.
 */
@Composable
fun LockedGate(modifier: Modifier = Modifier, compact: Boolean = false, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { PremiumLite.refresh(ctx) }
    if (!PremiumLite.locked()) { content(); return }
    val days = PremiumLite.daysToThursday()
    val synced = com.predictengines.app.data.TrustedClock.synced(ctx)
    val updating = PremiumLite.updating()
    val cooking = updating || PremiumLite.isPremium()
    Box(modifier) {
        if (compact) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) { Placeholder(Modifier.weight(1f).height(180.dp)) }
        } else Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) { Placeholder(Modifier.fillMaxWidth().height(130.dp)) }
        }
        Box(
            Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { } },
            contentAlignment = androidx.compose.ui.Alignment.Center
        ) {
            val title = if (cooking) "Slips coming soon" else "Slips locked"
            if (compact) LockPanel(Modifier.padding(12.dp), 14.dp, 8.dp) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LockBadge(40.dp, 20.dp)
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        if (!cooking) { if (synced) ThursdayCountdown(MaterialTheme.typography.titleMedium) else Text("Go online once", style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
                    }
                }
                if (!PremiumLite.isPremium()) UnlockButton()
            } else LockPanel(Modifier.padding(24.dp), 24.dp, 12.dp) {
                LockBadge(64.dp, 30.dp)
                Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                if (cooking) Text("Check back soon", style = MaterialTheme.typography.bodyMedium, color = TextSecondary) else if (synced) ThursdayCountdown(MaterialTheme.typography.headlineMedium) else Text("Go online once", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                if (!PremiumLite.isPremium()) UnlockButton()
            }
        }
    }
}

/** The solid panel the lock sits on: white on the light page, a raised violet on the dark one, with a fine violet edge. */
@Composable
private fun LockPanel(modifier: Modifier, inset: Dp, gap: Dp, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier.clip(shape).background(if (ThemeMode.isLight) Color.White else Color(0xFF30264E))
            .border(1.dp, Color(0xFF8973C9).copy(alpha = if (ThemeMode.isLight) 0.55f else 0.75f), shape)
            .padding(inset),
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap), content = content
    )
}

/** The lock in a filled violet circle. */
@Composable
private fun LockBadge(size: Dp, iconSize: Dp) {
    Box(Modifier.size(size).clip(CircleShape).background(BrandPrimary), contentAlignment = androidx.compose.ui.Alignment.Center) {
        Icon(Icons.Filled.Lock, contentDescription = "Locked", tint = OnAccent, modifier = Modifier.size(iconSize))
    }
}

/** A live countdown to Thursday (the trusted date), ticking every second. */
@Composable
private fun ThursdayCountdown(style: androidx.compose.ui.text.TextStyle) {
    val ctx = LocalContext.current
    var left by remember { mutableStateOf(PremiumLite.msToThursday(ctx)) }
    LaunchedEffect(Unit) { while (true) { left = PremiumLite.msToThursday(ctx); kotlinx.coroutines.delay(1000) } }
    val t = left / 1000
    val d = t / 86400
    val text = (if (d > 0) "${d}d " else "") + "%02d:%02d:%02d".format((t % 86400) / 3600, (t % 3600) / 60, t % 60)
    Text(text, style = style, color = TextPrimary, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
}

@Composable
private fun UnlockButton() {
    PrimaryButton("Unlock", onClick = { PremiumLite.openPage = true; PremiumLite.goSettings() })
}

/**
 * A blurred stand-in for a slip that is not drawn: made-up shapes only, so there is nothing to uncover. The blur needs
 * Android 12 or later; older phones show the same soft shapes without it.
 */
@Composable
private fun Placeholder(modifier: Modifier) {
    val light = ThemeMode.isLight
    val shape = Color(0xFF8973C9)
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(if (light) Color(0xFFECE9F9) else Color(0xFF282143))) {
        Column(Modifier.fillMaxSize().blur(4.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf(0.55f to 0.85f, 0.85f to 0.6f, 0.7f to 0.6f, 0.45f to 0.45f).forEach { (width, strength) ->
                Box(Modifier.fillMaxWidth(width).height(14.dp).clip(RoundedCornerShape(50)).background(shape.copy(alpha = strength)))
            }
        }
    }
}

/** A small PRO badge for premium members. */
@Composable
fun ProBadge() {
    val ctx = LocalContext.current
    if (PremiumLite.status(ctx) is PremiumLite.Status.Active) Box(Modifier.clip(RoundedCornerShape(50)).background(BrandPrimary).padding(horizontal = 8.dp, vertical = 2.dp)) {
        Text("PRO", style = MaterialTheme.typography.labelSmall, color = OnAccent)
    }
}

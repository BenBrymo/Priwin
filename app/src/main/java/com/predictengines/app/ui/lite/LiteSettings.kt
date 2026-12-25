package com.predictengines.app.ui.lite

import com.predictengines.app.ui.components.RowDivider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.material3.HorizontalDivider
import com.predictengines.app.ui.theme.BrandPrimaryText
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Help
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.predictengines.app.BuildConfig
import com.predictengines.app.data.HelpTopics
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.screens.ContactCard
import com.predictengines.app.ui.theme.*
import com.predictengines.app.viewmodel.AppUiState

private enum class Page { LIST, PREMIUM, LOOK, HELP, CONTACT, ABOUT, INDOMIE }

/** Settings for Priwin Picks: one tidy list, each row opens its own page. */
@Composable
fun LiteSettingsScreen(state: AppUiState, onCheck: () -> Unit) {
    var page by remember { mutableStateOf(if (com.predictengines.app.data.PremiumLite.openPage) Page.PREMIUM else if (com.predictengines.app.data.Support.openPage) Page.INDOMIE else Page.LIST) }
    androidx.compose.runtime.LaunchedEffect(Unit) { com.predictengines.app.data.PremiumLite.openPage = false; com.predictengines.app.data.Support.openPage = false }
    var contactText by remember { mutableStateOf("") }
    BackHandler(enabled = page != Page.LIST) { page = Page.LIST }
    when (page) {
        Page.LIST -> SettingsList(
            onPremium = { page = Page.PREMIUM },
            onLook = { page = Page.LOOK },
            onHelp = { page = Page.HELP },
            onContact = { contactText = ""; page = Page.CONTACT },
            onAbout = { page = Page.ABOUT },
            onIndomie = { page = Page.INDOMIE }
        )
        Page.PREMIUM -> SubPage("Premium", { page = Page.LIST }) { LitePremiumContent() }
        Page.LOOK -> SubPage("Appearance", { page = Page.LIST }) { AppearanceContent() }
        Page.HELP -> SubPage("Help", { page = Page.LIST }, scroll = false) {
            HelpChat(onReport = { q -> contactText = "I couldn't find an answer to: $q"; page = Page.CONTACT })
        }
        Page.CONTACT -> SubPage("Contact us", { page = Page.LIST }) { ContactCard(initialText = contactText) }
        Page.INDOMIE -> SubPage("Buy me Indomie", { page = Page.LIST }) { IndomieContent() }
        Page.ABOUT -> SubPage("About", { page = Page.LIST }) { LiteAboutScreen(state, onCheck) }
    }
}

@Composable
private fun SubPage(title: String, onBack: () -> Unit, scroll: Boolean = true, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary) }
            Text(title, style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        }
        if (scroll) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) { content() }
        else Box(Modifier.fillMaxSize()) { content() }
    }
}

@Composable
private fun SettingsList(onPremium: () -> Unit, onLook: () -> Unit, onHelp: () -> Unit, onContact: () -> Unit, onAbout: () -> Unit, onIndomie: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Brush.verticalGradient(BrandGradient)), contentAlignment = Alignment.Center) {
                Text("P", style = MaterialTheme.typography.titleLarge, color = Color.White)
            }
            Spacer(Modifier.size(14.dp))
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Priwin Picks", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    ProBadge()
                }
                Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall, color = TextMuted)
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = OutlineSubtle)
        Column(Modifier.fillMaxWidth()) {
            Row1(Icons.Filled.Star, "Premium", "Early picks, user ID and code", onPremium)
            Row1(Icons.Filled.Palette, "Appearance", "Dark, light or phone setting", onLook)
            Row1(Icons.Filled.Help, "Help", "Common questions", onHelp)
            Row1(Icons.Filled.Chat, "Contact us", "Request, complaint or feedback", onContact)
            if (com.predictengines.app.data.Support.visible(LocalContext.current)) Row(Modifier.fillMaxWidth().clickable(onClick = onIndomie).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                IndomieImage(Modifier.size(32.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text("Buy me Indomie", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Text("Say thanks with a small tip", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                }
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextMuted)
            }
            Row1(Icons.Filled.Info, "About", "Updates and version", onAbout)
        }
        Spacer(Modifier.height(12.dp))
        val pctx = androidx.compose.ui.platform.LocalContext.current
        HorizontalDivider(color = OutlineSubtle)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.fillMaxWidth()) {
            Text("Push check", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text("Sign-up: " + com.predictengines.app.reminders.PushLog.signupText(pctx), style = MaterialTheme.typography.labelMedium, color = TextMuted)
            Text("Last push: " + com.predictengines.app.reminders.PushLog.lastText(pctx), style = MaterialTheme.typography.labelMedium, color = TextMuted)
            Text("Phone ID: " + com.predictengines.app.reminders.PushLog.tokenText(pctx), style = MaterialTheme.typography.labelMedium, color = TextMuted)
            androidx.compose.material3.TextButton(onClick = {
                val msg = com.predictengines.app.reminders.PackWatch.resetAndTest(pctx)
                android.widget.Toast.makeText(pctx, msg, android.widget.Toast.LENGTH_LONG).show()
            }) { Text("Reset and test", color = BrandPrimaryText) }
            val tokenNow = com.predictengines.app.reminders.PushLog.tokenValue(pctx)
            if (tokenNow != null) androidx.compose.material3.TextButton(onClick = {
                val cm = pctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("Phone ID", tokenNow))
                android.widget.Toast.makeText(pctx, "Phone ID copied", android.widget.Toast.LENGTH_SHORT).show()
            }) { Text("Copy phone ID", color = BrandPrimaryText) }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Bet responsibly. Picks are predictions, not guarantees, and 18+ only.",
            style = MaterialTheme.typography.labelSmall, color = TextMuted
        )
    }
}

@Composable
private fun Row1(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = BrandPrimaryText)
        Spacer(Modifier.size(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = TextMuted)
        }
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = TextMuted)
    }
}

@Composable
private fun AppearanceContent() {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Theme", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text("Dark is the default.", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillChip("Dark", selected = ThemeMode.mode == ThemeMode.DARK, onClick = { ThemeMode.set(ctx, ThemeMode.DARK) })
            PillChip("Light", selected = ThemeMode.mode == ThemeMode.LIGHT, onClick = { ThemeMode.set(ctx, ThemeMode.LIGHT) })
            PillChip("Follow phone", selected = ThemeMode.mode == ThemeMode.SYSTEM, onClick = { ThemeMode.set(ctx, ThemeMode.SYSTEM) })
        }
    }
}

private data class Msg(val fromUser: Boolean, val text: String)

/** A chat-style help screen: tap a question or search, read the ready-written answer, or report it to the developer. */
@Composable
private fun HelpChat(onReport: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var chat by remember { mutableStateOf(listOf<Msg>()) }
    var last by remember { mutableStateOf<String?>(null) }
    var rated by remember { mutableStateOf(false) }
    val hits = HelpTopics.search(query)
    val scroll = rememberScrollState()
    var questionY by remember { mutableStateOf(0f) }
    // a tapped question moves up to the top, with its answer right under it
    androidx.compose.runtime.LaunchedEffect(chat.size) {
        if (chat.size >= 2) { kotlinx.coroutines.delay(80); scroll.animateScrollTo(questionY.toInt()) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Bubble(Msg(false, "Hi! Tap a question below or search for what you need."))
        chat.forEachIndexed { i, m ->
            val isLastQuestion = last != null && i == chat.size - 2 && m.fromUser
            Bubble(m, if (isLastQuestion) Modifier.androidx_onPos { questionY = it } else Modifier)
        }
        if (last != null && !rated) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillChip("Helpful", selected = false, onClick = { rated = true; chat = chat + Msg(false, "Glad it helped!") })
                PillChip("Not helpful, report it", selected = false, onClick = { onReport(last ?: "") })
            }
        }
        OutlinedTextField(
            value = query, onValueChange = { query = it }, singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            placeholder = { Text("Search help") }
        )
        if (hits.isEmpty()) {
            Text("Nothing matches that yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            PillChip("Report it to the developer", selected = false, onClick = { onReport(query) })
        } else {
            Column {
                hits.forEach { t ->
                    RowDivider()
                    Box(
                        Modifier.fillMaxWidth()
                            .clickable {
                                chat = chat + Msg(true, t.question) + Msg(false, t.answer)
                                last = t.question; rated = false
                            }.padding(vertical = 14.dp)
                    ) { Text(t.question, style = MaterialTheme.typography.bodyMedium, color = TextPrimary) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun Bubble(m: Msg, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = if (m.fromUser) Arrangement.End else Arrangement.Start) {
        Box(
            Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(16.dp))
                .background(if (m.fromUser) IndigoPrimary else CardSurfaceAlt).padding(horizontal = 14.dp, vertical = 10.dp)
        ) { Text(m.text, style = MaterialTheme.typography.bodyMedium, color = if (m.fromUser) OnAccent else TextPrimary) }
    }
}

/** Reports the top edge of this item inside its scrolling parent. */
private fun Modifier.androidx_onPos(onY: (Float) -> Unit): Modifier =
    this.then(Modifier.onGloballyPositioned { onY(it.positionInParent().y) })

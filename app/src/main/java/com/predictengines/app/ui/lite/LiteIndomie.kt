package com.predictengines.app.ui.lite

import com.predictengines.app.ui.theme.SurfaceSecondary
import com.predictengines.app.ui.theme.OutlineSubtle
import androidx.compose.material3.HorizontalDivider
import com.predictengines.app.ui.theme.BrandPrimaryText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.Support
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary

/** The Indomie picture (a free stock image) used on the tip card, the Settings row and the tip page. */
@Composable
fun IndomieImage(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(com.predictengines.app.R.drawable.indomie),
        contentDescription = "Indomie", modifier = modifier
    )
}

/** A soft line at the bottom of Home (free readers only) that opens the Indomie page. */
@Composable
fun IndomieHomeLink(onOpen: () -> Unit) {
    val ctx = LocalContext.current
    if (!Support.visible(ctx)) return
    Column {
        HorizontalDivider(color = OutlineSubtle)
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(vertical = 8.dp),
            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
        ) {
            IndomieImage(Modifier.size(44.dp))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text("Buy me Indomie", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            }
            Text("Open", style = MaterialTheme.typography.labelLarge, color = BrandPrimaryText)
        }
    }
}

/** The "Buy me Indomie" page: a friendly note, a few amounts and the MoMo details. */
@Composable
fun IndomieContent() {
    val ctx = LocalContext.current
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var amount by remember { mutableStateOf("10") }
    var sent by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.Center) { IndomieImage(Modifier.size(150.dp)) }
    Spacer(Modifier.height(8.dp))
    Column(Modifier.fillMaxWidth()) {
        Text("Priwin Picks is free. A small tip keeps the picks coming.", style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("5", "10", "20", "Any").forEach { a -> PillChip(if (a == "Any") "Any amount" else "GHS $a", selected = amount == a, onClick = { amount = a }) }
        }
        Spacer(Modifier.height(12.dp))
        if (Support.MOMO_NUMBER.isBlank()) {
            Text("The MoMo details are coming soon. Thank you for the thought!", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
        } else {
            Text(
                if (amount == "Any") "Send any amount by Mobile Money to:" else "Send GHS $amount by Mobile Money to:",
                style = MaterialTheme.typography.bodyMedium, color = TextMuted
            )
            Text(
                Support.MOMO_NUMBER, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = BrandPrimaryText,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).clip(RoundedCornerShape(14.dp)).background(SurfaceSecondary).padding(16.dp)
            )
            if (Support.MOMO_NAME.isNotBlank()) Text(Support.MOMO_NAME, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            TextButton(onClick = { clipboard.setText(androidx.compose.ui.text.AnnotatedString(Support.MOMO_NUMBER)); copied = true }) { Text(if (copied) "Number copied" else "Copy number", color = BrandPrimaryText) }
            Spacer(Modifier.height(6.dp))
            if (!sent) PrimaryButton(text = "I've sent it", onClick = { sent = true })
            else Text("Thank you! \uD83C\uDF5C You just fed the cook, and the picks will keep coming.", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = BrandPrimaryText)
        }
    }
    Spacer(Modifier.height(8.dp))
    Text("Tipping is optional.", style = MaterialTheme.typography.labelSmall, color = TextMuted)
}

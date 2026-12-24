package com.predictengines.app.ui.lite

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.predictengines.app.ui.theme.BrandPrimaryText
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.OnAccent
import com.predictengines.app.ui.theme.StatusDangerText
import com.predictengines.app.ui.theme.StatusSuccessText
import com.predictengines.app.ui.theme.StatusWarningText
import com.predictengines.app.ui.theme.SurfaceSecondary
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary

/*
 * Priwin Picks only: the pieces of the Slips tab. A slip is a tinted heading with its games listed straight on the page
 * below, so one slip is told from the next without a box round each.
 */

/** The heading of one slip: status dot, title, result line, flex number and the hide / show button. */
@Composable
internal fun LiteSlipHeader(title: String, status: String?, dot: Color, flex: Int?, hidden: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SurfaceSecondary)
            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).clip(RoundedCornerShape(50)).background(dot))
        Column(Modifier.weight(1f).padding(start = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.semantics { heading() })
            if (status != null) Text(
                status, style = MaterialTheme.typography.labelMedium,
                color = if (status.contains("slip lost")) StatusDangerText else if (status.contains("slip landed")) StatusSuccessText else TextSecondary
            )
            if (flex != null) Text(
                "Flex by $flex", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.ExtraBold, color = OnAccent,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(IndigoPrimary).padding(horizontal = 10.dp, vertical = 2.dp)
            )
        }
        TextButton(onClick = onToggle, modifier = Modifier.semantics { contentDescription = if (hidden) "Show slip" else "Hide slip" }) {
            Text(if (hidden) "Show ▼" else "Hide ▲", color = BrandPrimaryText, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** What a flex is, and one button to fold or open every slip of the list. */
@Composable
internal fun LiteFlexHead(allHidden: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Flex plan", style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.weight(1f).semantics { heading() })
            TextButton(onClick = onToggle) {
                Text(if (allHidden) "Show all ▼" else "Hide all ▲", color = BrandPrimaryText, style = MaterialTheme.typography.labelLarge)
            }
        }
        Text("A flex lets a slip win even if a few games lose.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

/** A loading or empty message on the page itself. */
@Composable
internal fun LiteSlipsMessage(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
    }
}

/** The "small stake" warning of a list that has not earned its place yet. */
@Composable
internal fun LiteSlipsWarning(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Filled.Warning, contentDescription = null, tint = StatusWarningText)
        Text(text, style = MaterialTheme.typography.titleSmall, color = StatusWarningText, modifier = Modifier.weight(1f))
    }
}

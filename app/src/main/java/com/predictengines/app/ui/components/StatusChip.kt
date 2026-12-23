package com.predictengines.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.Bet
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.StatusDangerText
import com.predictengines.app.ui.theme.StatusSuccessText
import com.predictengines.app.ui.theme.StatusWarningText
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.ThemeMode

/** The look of a status. These are looks, not data: nothing here adds a new kind of status to the app. */
enum class StatusTone { Neutral, Info, Success, Warning, Danger }

/**
 * Blue for "still in progress", so green stays for good outcomes only. At least 4.7:1 on cards, the page and the
 * second-level surface (dark #6DB3FF, light #1D58A0), on its own tint.
 */
private val InfoText: Color get() = if (ThemeMode.isLight) Color(0xFF1D58A0) else Color(0xFF6DB3FF)

private fun StatusTone.textColor(): Color = when (this) {
    StatusTone.Neutral -> TextSecondary
    StatusTone.Info -> InfoText
    StatusTone.Success -> StatusSuccessText
    StatusTone.Warning -> StatusWarningText
    StatusTone.Danger -> StatusDangerText
}

/**
 * A small status label: an icon, the word, and a faint tint of the same colour behind it. The word and the icon
 * carry the meaning, so it still reads without colour. Pass an [icon] with every status you use.
 */
@Composable
fun StatusChip(label: String, tone: StatusTone, modifier: Modifier = Modifier, icon: ImageVector? = null) {
    val text = tone.textColor()
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(text.copy(alpha = if (ThemeMode.isLight) 0.12f else 0.16f))
            .padding(horizontal = Spacing.sm, vertical = 3.dp)
            .semantics(mergeDescendants = true) { },
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = text, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(Spacing.xs))
        }
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = text, maxLines = 1)
    }
}

/** The four statuses a bet really has: Running, Won, Lost and Close. */
@Composable
fun StatusChip(status: Bet.Status, modifier: Modifier = Modifier) {
    val (tone, icon) = when (status) {
        Bet.Status.RUNNING -> StatusTone.Info to Icons.Filled.Schedule
        Bet.Status.WON -> StatusTone.Success to Icons.Filled.Check
        Bet.Status.LOST -> StatusTone.Danger to Icons.Filled.Close
        Bet.Status.CLOSE -> StatusTone.Warning to Icons.Filled.Warning
    }
    StatusChip(status.label, tone, modifier, icon)
}

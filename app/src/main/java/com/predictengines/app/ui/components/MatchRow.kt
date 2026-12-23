package com.predictengines.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.predictengines.app.ui.theme.BrandPrimaryText
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.Sizing
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary

/**
 * A compact game line: kick-off time on the left, the two teams, an optional highlighted line (the prediction), a small
 * line for the league, and an optional note on the right. With [onClick] the whole row is a button at least 48 dp tall;
 * without it the row is read as one item and does nothing. Used by Priwin Picks.
 */
@Composable
fun MatchRow(
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
    leading: String? = null,
    highlight: String? = null,
    trailing: String? = null,
    onClick: (() -> Unit)? = null
) {
    val tap = if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier.semantics(mergeDescendants = true) { }
    Row(
        modifier = modifier.fillMaxWidth().then(tap).heightIn(min = Sizing.minTouch).padding(vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leading != null) {
            Text(
                leading, style = MaterialTheme.typography.labelLarge, color = TextPrimary, maxLines = 1,
                modifier = Modifier.width(48.dp)
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (highlight != null) {
                Text(highlight, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = BrandPrimaryText, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(meta, style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) {
            Text(
                trailing, style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 1,
                modifier = Modifier.padding(start = Spacing.sm)
            )
        }
    }
}

/** A fine line between rows of a list inside a card. */
@Composable
fun RowDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(OutlineSubtle.copy(alpha = 0.6f)))
}

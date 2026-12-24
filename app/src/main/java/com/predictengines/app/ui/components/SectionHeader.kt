package com.predictengines.app.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.predictengines.app.BuildConfig
import com.predictengines.app.ui.theme.BrandPrimaryText
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary

/**
 * A title for a group of content, with an optional action on the right. The title takes the space that is left
 * and wraps to a second line on narrow screens instead of pushing the action away. Give [trailing] to put your
 * own content there instead of a text action. Used by Priwin Picks.
 */
@Composable
fun SectionHeader(
    title: String,
    action: String? = null,
    onAction: () -> Unit = {},
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(
            title, style = MaterialTheme.typography.titleLarge, color = TextPrimary,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).semantics { heading() }
        )
        if (trailing != null) trailing()
        else if (action != null) TextButton(onClick = onAction) {
            Text(
                action, color = if (BuildConfig.LITE) BrandPrimaryText else TextSecondary,
                style = MaterialTheme.typography.labelLarge, fontWeight = if (BuildConfig.LITE) FontWeight.Bold else null
            )
        }
    }
}

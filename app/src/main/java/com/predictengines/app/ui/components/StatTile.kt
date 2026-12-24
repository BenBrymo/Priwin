package com.predictengines.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.predictengines.app.BuildConfig
import com.predictengines.app.ui.theme.CardSurface
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.Radius
import com.predictengines.app.ui.theme.Sizing
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.SurfaceSecondary
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary

/** Which way a number moved. The arrow shows it, so it never depends on colour alone. */
enum class TrendDirection { Up, Down, Flat }

/**
 * A small statistic: a label, a prominent value, and optionally a line of supporting text and a trend.
 *
 * It never decides what is good or bad. Value and trend text are neutral unless the caller passes [valueColor] or
 * [trendColor] (up can be good for a win rate and bad for goals conceded). Colours passed for the trend are used
 * for small text on the second-level surface, so use one that reads at 4.5:1 there, for example
 * `StatusSuccessText`, `StatusDangerText` or `StatusWarningText`.
 */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    valueColor: Color = TextPrimary,
    trend: TrendDirection? = null,
    trendText: String? = null,
    trendColor: Color = TextSecondary
) {
    val trendWord = when (trend) { TrendDirection.Up -> "up"; TrendDirection.Down -> "down"; TrendDirection.Flat -> "unchanged"; null -> null }
    val spoken = buildString {
        append(label).append(": ").append(value)
        if (supporting != null) append(". ").append(supporting)
        if (trendWord != null) append(". Trend ").append(trendWord).append(if (trendText != null) ", $trendText" else "")
    }
    val lite = BuildConfig.LITE
    val shape = RoundedCornerShape(Radius.md)
    // on a tinted card the tile takes the plain surface, otherwise it would disappear into the card
    val fill = if (lite && LocalCardTone.current == CardTone.Raised) CardSurface else SurfaceSecondary
    Column(
        modifier = modifier
            .clip(shape)
            .background(fill)
            .then(if (lite) Modifier.border(1.dp, OutlineSubtle, shape) else Modifier)
            .padding(Spacing.md)
            .clearAndSetSemantics { contentDescription = spoken }
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = TextSecondary, maxLines = 1)
        Text(value, style = MaterialTheme.typography.headlineMedium, color = valueColor, maxLines = 1)
        if (supporting != null) Text(supporting, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        if (trend != null) {
            Row(Modifier.padding(top = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    when (trend) { TrendDirection.Up -> Icons.Filled.ArrowUpward; TrendDirection.Down -> Icons.Filled.ArrowDownward; TrendDirection.Flat -> Icons.Filled.Remove },
                    contentDescription = null, tint = trendColor, modifier = Modifier.size(Sizing.iconSmall)
                )
                if (trendText != null) {
                    Spacer(Modifier.width(Spacing.xs))
                    Text(trendText, style = MaterialTheme.typography.labelMedium, color = trendColor)
                }
            }
        }
    }
}

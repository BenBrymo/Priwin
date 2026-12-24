package com.predictengines.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.predictengines.app.BuildConfig
import com.predictengines.app.ui.theme.BrandGradient
import com.predictengines.app.ui.theme.IndigoPrimaryDim
import com.predictengines.app.ui.theme.ThemeMode
import com.predictengines.app.ui.theme.CardSurface
import com.predictengines.app.ui.theme.OutlineStrong
import com.predictengines.app.ui.theme.Sizing
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.SurfaceSecondary
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.OnAccent
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary

/** Selectable pill, used for the league switcher. */
@Composable
fun PillChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = IndigoPrimary
) {
    if (BuildConfig.LITE) { LitePillChip(text, selected, onClick, modifier, accent); return }
    val background by animateColorAsState(if (selected) accent else CardSurface, tween(180), label = "chipBg")
    val foreground by animateColorAsState(if (selected) OnAccent else TextSecondary, tween(180), label = "chipFg")
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge, color = foreground, maxLines = 1)
    }
}

@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    color: Color = IndigoPrimary,
    enabled: Boolean = true,
    /** Priwin Picks only: shows a spinner and ignores taps until the work is done. */
    loading: Boolean = false
) {
    if (BuildConfig.LITE) { LitePrimaryButton(text, onClick, modifier, icon, color, enabled, loading); return }
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(if (com.predictengines.app.BuildConfig.LITE) 50 else 16),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = OnAccent)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true
) {
    if (BuildConfig.LITE) { LiteSecondaryButton(text, onClick, modifier, icon, enabled); return }
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(if (com.predictengines.app.BuildConfig.LITE) 50 else 16),
        border = BorderStroke(1.dp, OutlineSubtle),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Centered placeholder used when a list has nothing to show yet. */
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    if (BuildConfig.LITE) { LiteEmptyState(icon, title, message, modifier, actionLabel, onAction); return }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(CardSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(30.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextMuted, textAlign = TextAlign.Center)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            PrimaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** A single monospaced code-like line in a tinted box, used for file format hints. */
@Composable
fun CodeLine(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(com.predictengines.app.ui.theme.CardSurfaceAlt)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
        )
    }
}


// ---------------------------------------------------------------------------------------------------------
// Priwin Picks versions. Priwin (Pro) never runs these: each public component above returns into one of them
// only when BuildConfig.LITE is true, and otherwise runs its original code untouched.
// ---------------------------------------------------------------------------------------------------------

/** The violet ink of the palette, for content on a bright fill. */
private val Ink = Color(0xFF171426)

/**
 * The content colour on a filled Priwin Picks control: the brand's own pair, or for another fill (green, amber, red)
 * whichever of white and ink reads better on it.
 */
private fun onFill(fill: Color): Color {
    if (fill == IndigoPrimary) return OnAccent
    val l = fill.luminance() + 0.05f
    return if (1.05f / l >= l / (Ink.luminance() + 0.05f)) Color.White else Ink
}

/**
 * A compact pill (about 36 dp tall) inside a 48 dp tall tap area. Unselected chips sit on the second-level surface
 * with a fine edge, so they show up on the light page too.
 */
@Composable
private fun LitePillChip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier, accent: Color) {
    val shape = RoundedCornerShape(50)
    val background by animateColorAsState(if (selected) accent else SurfaceSecondary, tween(180), label = "chipBg")
    val foreground by animateColorAsState(if (selected) onFill(accent) else TextSecondary, tween(180), label = "chipFg")
    val edge by animateColorAsState(if (selected) Color.Transparent else OutlineStrong, tween(180), label = "chipEdge")
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.96f else 1f, label = "chipPress")
    Box(
        modifier = modifier
            .heightIn(min = Sizing.minTouch)
            .widthIn(min = Sizing.minTouch)
            .semantics { this.selected = selected }
            .clickable(interactionSource = source, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(shape)
                .background(background)
                .border(1.dp, edge, shape)
                .padding(horizontal = Spacing.lg, vertical = Spacing.sm)
        ) {
            Text(
                text = text, style = MaterialTheme.typography.labelLarge, color = foreground, maxLines = 1,
                fontWeight = if (selected) FontWeight.ExtraBold else null
            )
        }
    }
}

/**
 * Filled pill button. The brand button carries the violet gradient with white content (and, in dark mode, a lavender
 * edge so it does not sink into the page); a button given its own colour stays a flat fill. While [loading] it shows a
 * spinner, looks active, and cannot be tapped again.
 */
@Composable
private fun LitePrimaryButton(
    text: String, onClick: () -> Unit, modifier: Modifier, icon: ImageVector?, color: Color, enabled: Boolean, loading: Boolean
) {
    val gradient = color == IndigoPrimary && (enabled || loading)
    val content = if (gradient) Color.White else onFill(color)
    val shape = RoundedCornerShape(50)
    Button(
        // two guards against a double tap: the button is disabled while loading, and the tap is ignored too
        onClick = { if (!loading) onClick() },
        enabled = enabled && !loading,
        modifier = modifier.height(Sizing.buttonHeight)
            .then(if (loading) Modifier.semantics { stateDescription = "Loading" } else Modifier)
            .then(if (gradient) Modifier.background(Brush.horizontalGradient(BrandGradient), shape) else Modifier),
        shape = shape,
        border = if (gradient && !ThemeMode.isLight) BorderStroke(1.dp, IndigoPrimaryDim) else null,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (gradient) Color.Transparent else color, contentColor = content,
            disabledContainerColor = if (gradient) Color.Transparent else if (loading) color else SurfaceSecondary,
            disabledContentColor = if (loading) content else TextMuted
        )
    ) {
        if (loading) {
            CircularProgressIndicator(modifier = Modifier.size(Sizing.iconSmall), strokeWidth = 2.dp, color = content)
            Spacer(Modifier.width(Spacing.sm))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(Sizing.iconSmall))
            Spacer(Modifier.width(Spacing.sm))
        }
        Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

/** Outlined pill button, quieter than the primary one: no fill, a visible edge and a lighter label. */
@Composable
private fun LiteSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier, icon: ImageVector?, enabled: Boolean) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(Sizing.buttonHeight),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, if (enabled) OutlineStrong else OutlineSubtle),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = TextPrimary, disabledContentColor = TextMuted)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(Sizing.iconSmall))
            Spacer(Modifier.width(Spacing.sm))
        }
        Text(text, style = MaterialTheme.typography.labelLarge)
    }
}

/** Icon tile, heading, readable explanation and an optional action. The three text parts are read as one block. */
@Composable
private fun LiteEmptyState(
    icon: ImageVector, title: String, message: String, modifier: Modifier, actionLabel: String?, onAction: (() -> Unit)?
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = Spacing.xxl, horizontal = Spacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(
            modifier = Modifier.semantics(mergeDescendants = true) { },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.size(64.dp).clip(RoundedCornerShape(20.dp)).background(SurfaceSecondary),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = IndigoPrimary, modifier = Modifier.size(30.dp))
            }
            Text(title, style = MaterialTheme.typography.titleMedium, color = TextPrimary, textAlign = TextAlign.Center)
            Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(4.dp))
            PrimaryButton(text = actionLabel, onClick = onAction, modifier = Modifier.fillMaxWidth())
        }
    }
}

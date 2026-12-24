package com.predictengines.app.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.predictengines.app.BuildConfig
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.SurfaceSecondary
import com.predictengines.app.ui.theme.CardSurface
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary

/** Which surface a card sits on. [Raised] is the second-level surface; only Priwin Picks uses it. */
enum class CardTone { Surface, Raised }

/** The tone of the card being drawn, so a tile inside can stand out from it. Only Priwin Picks provides it. */
internal val LocalCardTone = compositionLocalOf { CardTone.Surface }

/**
 * A modern rounded card with an optional colored accent dot + title row, used
 * consistently across the app so every section reads as part of one design system.
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    accentColor: Color? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    // the last two only change Priwin Picks; Priwin ignores them
    tone: CardTone = CardTone.Surface,
    contentPadding: Dp? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val lite = BuildConfig.LITE
    val shape = RoundedCornerShape(if (com.predictengines.app.BuildConfig.LITE) 14.dp else 20.dp)
    // a card you can tap sinks a little while pressed
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && onClick != null) 0.975f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "press")
    Card(
        modifier = modifier.fillMaxWidth().graphicsLayer { scaleX = scale; scaleY = scale },
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = if (lite && tone == CardTone.Raised) SurfaceSecondary else CardSurface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        // cards sit close to the page colour in both themes, so a fine edge gives them their shape (no shadow)
        border = if (lite) BorderStroke(1.dp, OutlineSubtle) else null
    ) {
        val clickable = if (onClick != null) Modifier.clip(shape).clickable(interactionSource = source, indication = LocalIndication.current, role = if (lite) Role.Button else null, onClick = onClick) else Modifier
        Column(modifier = clickable.fillMaxWidth().padding(contentPadding ?: if (lite) Spacing.lg else 18.dp)) {
            if (title != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (accentColor != null) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(accentColor)
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary,
                            // only the title line is a heading for screen readers, never the whole card
                            modifier = if (lite) Modifier.semantics { heading() } else Modifier
                        )
                        if (subtitle != null) {
                            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                    }
                    trailing?.invoke()
                }
                Spacer(Modifier.height(14.dp))
            }
            if (lite) CompositionLocalProvider(LocalCardTone provides tone) { content() } else content()
        }
    }
}

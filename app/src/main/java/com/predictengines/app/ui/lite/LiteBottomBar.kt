package com.predictengines.app.ui.lite

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.predictengines.app.ui.theme.BrandPrimary
import com.predictengines.app.ui.theme.DeepSpace
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.ThemeMode

/** One entry of the bottom bar: what to show, nothing about where it goes. */
class LiteBarItem(val label: String, val icon: ImageVector, val iconOff: ImageVector)

/**
 * The Priwin Picks bottom bar. It only draws: the caller decides which items there are, which one is selected
 * (-1 for none) and what a tap does, so changing the look never touches navigation.
 */
@Composable
fun LiteBottomBar(items: List<LiteBarItem>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    Column {
        Box1dpLine()
        NavigationBar(containerColor = DeepSpace, tonalElevation = 0.dp) {
            items.forEachIndexed { i, item ->
                val on = i == selectedIndex
                NavigationBarItem(
                    selected = on,
                    onClick = { onSelect(i) },
                    // the label already names the item, so the icon stays silent for screen readers
                    icon = { Icon(if (on) item.icon else item.iconOff, contentDescription = null) },
                    label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Clip, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium) },
                    alwaysShowLabel = true,
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = TextPrimary, selectedTextColor = TextPrimary,
                        // a soft green pill behind the selected item
                        indicatorColor = BrandPrimary.copy(alpha = if (ThemeMode.isLight) 0.16f else 0.20f),
                        unselectedIconColor = TextMuted, unselectedTextColor = TextMuted
                    )
                )
            }
        }
    }
}

/** A fine line on top of the bar, so it reads as separate from the page in both themes. */
@Composable
private fun Box1dpLine() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(OutlineSubtle.copy(alpha = 0.6f)))
}

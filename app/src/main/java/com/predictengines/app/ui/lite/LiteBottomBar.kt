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
import com.predictengines.app.ui.theme.BrandPrimaryText
import com.predictengines.app.ui.theme.MidnightSurface
import com.predictengines.app.ui.theme.OnAccent
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.TextMuted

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
        // five items share the width, so their labels stop growing before they are cut off
        CappedText(1.15f) {
            NavigationBar(containerColor = MidnightSurface, tonalElevation = 0.dp) {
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
                            // a solid violet pill behind the selected icon, with the label in violet too
                            selectedIconColor = OnAccent, selectedTextColor = BrandPrimaryText,
                            indicatorColor = BrandPrimary,
                            unselectedIconColor = TextMuted, unselectedTextColor = TextMuted
                        )
                    )
                }
            }
        }
    }
}

/** A fine line on top of the bar, so it reads as separate from the page in both themes. */
@Composable
private fun Box1dpLine() {
    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().height(1.dp).background(OutlineSubtle))
}

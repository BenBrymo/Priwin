package com.predictengines.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.CaptainPlanet
import com.predictengines.app.data.PerformanceReport
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.viewmodel.AppUiState

/** Markets Captain Planet dropped (approved by you); fixture cards hide their consensus picks. */
val LocalCaptainBans = compositionLocalOf<Set<String>> { emptySet() }

/** The league whose fixtures are on screen, so a ban that covers one league only is applied to the right cards. */
val LocalCaptainLeague = compositionLocalOf { "" }

/** Data tab: proposals waiting for approval, the markets already dropped, and the settings. */
@Composable
fun CaptainPlanetCard(
    state: AppUiState,
    onDecide: (CaptainPlanet.Proposal, Boolean) -> Unit,
    onLift: (String) -> Unit,
    onSet: (CaptainPlanet.Config) -> Unit
) {
    val c = state.cpConfig
    val leagueName = { id: String -> state.leagues.firstOrNull { it.id == id }?.name ?: id }
    Column(Modifier.fillMaxWidth()) {
        if (state.cpProposals.isEmpty()) {
            Text("Nothing waiting for your approval.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        }
        state.cpProposals.forEach { p ->
            Spacer(Modifier.height(6.dp))
            Text(
                if (p.isList) (if (p.lift) "Show the ${p.listName} tab again?" else "Hide the ${p.listName} tab?") else if (p.lift) "Bring back ${p.name}?" else "Drop ${p.name}?",
                style = MaterialTheme.typography.titleSmall, color = DrawAmber
            )
            Text(p.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { onDecide(p, true) }) { Text(if (p.isList) (if (p.lift) "Approve: show it" else "Approve: hide it") else if (p.lift) "Approve: bring it back" else "Approve: drop it", color = IndigoPrimary) }
                TextButton(onClick = { onDecide(p, false) }) { Text("Not now", color = TextMuted) }
            }
        }
        if (state.cpBans.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Dropped markets and hidden lists", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            state.cpBans.sortedBy { CaptainPlanet.nameOf(it, leagueName) }.forEach { k ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(CaptainPlanet.nameOf(k, leagueName), style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
                    TextButton(onClick = { onLift(k) }) { Text("Lift", color = IndigoPrimary) }
                }
            }
            Text(
                "Their picks are still written down and judged, so you will be told when a market recovers.",
                style = MaterialTheme.typography.labelSmall, color = TextMuted
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Fewest settled picks of one selection (a market type needs twice as many)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
            TextButton(onClick = { onSet(c.copy(minPicks = (c.minPicks - 1).coerceAtLeast(5))) }, enabled = c.minPicks > 5) {
                Text("−", color = IndigoPrimary, style = MaterialTheme.typography.titleLarge)
            }
            Text(c.minPicks.toString(), style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.padding(horizontal = 6.dp))
            TextButton(onClick = { onSet(c.copy(minPicks = (c.minPicks + 1).coerceAtMost(60))) }, enabled = c.minPicks < 60) {
                Text("+", color = IndigoPrimary, style = MaterialTheme.typography.titleLarge)
            }
        }
        Text("Results counted: ${c.window.label} (the shared setting above, same as the Report and Trends)", style = MaterialTheme.typography.labelMedium, color = TextMuted)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Phone notification for a new proposal", style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.weight(1f))
            Switch(checked = c.notify, onCheckedChange = { onSet(c.copy(notify = it)) })
        }
        Text(
            "A market is bad when the Report marks it Avoid: under 50% right over enough settled picks, for a market type (BTTS) or one selection (BTTS Yes). Nothing is dropped until you approve. " +
                "An approved market is dropped from every list and from the consensus picks on fixture cards, in all leagues; a market that is bad in one league only is proposed for that league alone. Each model's own card is unchanged. " +
                "A whole list is proposed for hiding when its picks are Avoid (20+ settled), or when in at least half of your weeks two or more of its slips lost 3+ legs (slips get combined, so those weeks hurt most). Hiding only removes its tab; its picks are still tracked, and you are asked to bring it back when it recovers.",
            style = MaterialTheme.typography.bodySmall, color = TextMuted
        )
    }
}

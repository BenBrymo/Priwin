package com.predictengines.app.ui.lite

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.StakeBudget
import com.predictengines.app.data.StakePlanStore
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.components.StatTile
import com.predictengines.app.ui.screens.StakeWrappedDialog
import com.predictengines.app.ui.theme.BrandPrimary
import com.predictengines.app.ui.theme.BrandPrimaryText
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.Spacing
import com.predictengines.app.ui.theme.StatusDangerText
import com.predictengines.app.ui.theme.StatusSuccessText
import com.predictengines.app.ui.theme.StatusWarningText
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.viewmodel.AppUiState
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Whole amounts without decimals ("200"), others with two ("12.50"). The app keeps no currency, so none is shown. */
private fun money(v: Double): String = if (v == Math.rint(v)) String.format(Locale.US, "%,.0f", v) else String.format(Locale.US, "%,.2f", v)

private fun signedMoney(v: Double): String = (if (v > 0) "+" else "") + money(v)

private fun day(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

/**
 * The weekly budget from the user's stake plan. This is a spending plan, not a balance: it only knows the stakes entered on
 * tracked bets. The sums come from [StakeBudget], the same helper the stake plan screen uses.
 */
@Composable
internal fun HomeBudgetCard(state: AppUiState) {
    val ctx = LocalContext.current
    val version = StakePlanStore.version
    val plan = remember(version) { StakeBudget.loadPlan(ctx) }
    // 0 = closed, 1 = set up the plan, 2 = look at the plan
    var dialog by remember { mutableIntStateOf(0) }

    if (plan == null) {
        AppCard(
            title = "Weekly budget", accentColor = BrandPrimary,
            subtitle = "Set how many slips you play and your usual stake. Home then shows what you have used and what is left."
        ) {
            PrimaryButton(text = "Set up my plan", onClick = { dialog = 1 }, modifier = Modifier.fillMaxWidth())
        }
    } else {
        val today = remember { LocalDate.now() }
        val r = remember(plan, state.bets, state.marks, today) { StakeBudget.compute(state.bets, state.marks, plan, today) }
        val over = r.leftWeek < 0
        val frac = if (plan.weekly > 0) (r.spentWeek / plan.weekly).coerceIn(0.0, 1.0).toFloat() else 0f
        AppCard(
            title = "Weekly budget", accentColor = BrandPrimary,
            subtitle = "Monday ${day(r.weekStart)} to Sunday ${day(r.weekStart.plusDays(6))}",
            trailing = { TextButton(onClick = { dialog = 2 }) { Text("My plan", color = BrandPrimaryText, style = MaterialTheme.typography.labelLarge) } }
        ) {
            Text(money(plan.weekly), style = MaterialTheme.typography.headlineLarge, color = TextPrimary, maxLines = 1)
            Text(
                "${plan.perWeek} ${if (plan.perWeek == 1) "slip" else "slips"} a week × ${money(plan.usual)}",
                style = MaterialTheme.typography.labelMedium, color = TextSecondary
            )
            Spacer(Modifier.height(Spacing.md))
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                StatTile("Used", money(r.spentWeek), Modifier.weight(1f), supporting = "bets added this week")
                StatTile(
                    "Left", money(r.leftWeek), Modifier.weight(1f),
                    supporting = if (over) "Over budget" else "of this week's budget",
                    valueColor = if (over) StatusWarningText else TextPrimary
                )
            }
            Spacer(Modifier.height(Spacing.md))
            LinearProgressIndicator(
                progress = { frac },
                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(50)),
                color = if (over) StatusWarningText else BrandPrimary, trackColor = OutlineSubtle
            )
            Spacer(Modifier.height(Spacing.md))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("In running bets", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Text("Waiting for results. Information only, never taken off again.", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                }
                Text(money(r.runningStake), style = MaterialTheme.typography.titleMedium, color = TextPrimary, modifier = Modifier.padding(start = Spacing.sm))
            }
            Spacer(Modifier.height(Spacing.md))
            if (r.plPeriodCount > 0) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Settled profit / loss", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                        Text(
                            "This plan so far, from ${r.plPeriodCount} settled ${if (r.plPeriodCount == 1) "bet" else "bets"} with a stake. Wins count when odds are entered.",
                            style = MaterialTheme.typography.labelMedium, color = TextSecondary
                        )
                    }
                    Text(
                        signedMoney(r.plPeriod), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(start = Spacing.sm),
                        color = if (r.plPeriod > 0) StatusSuccessText else if (r.plPeriod < 0) StatusDangerText else TextPrimary
                    )
                }
            } else {
                Text(
                    "Settled profit or loss shows here once a bet with a stake is settled (wins also need odds).",
                    style = MaterialTheme.typography.labelMedium, color = TextSecondary
                )
            }
        }
    }
    if (dialog != 0) StakeWrappedDialog(state, startSetup = dialog == 1, onClose = { dialog = 0; StakePlanStore.changed() })
}

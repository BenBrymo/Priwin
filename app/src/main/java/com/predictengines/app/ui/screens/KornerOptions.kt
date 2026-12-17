package com.predictengines.app.ui.screens

import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.TopPick
import com.predictengines.app.engine.KornersEngine
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.WinGreen
import java.time.LocalDate

/** The Korners selections the user marked "not on my app", per game ("league|date|home|away|key"). Old ones are dropped. */
internal object KornerNA {
    var marks by mutableStateOf(setOf<String>())
        private set
    private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("korner_na", Context.MODE_PRIVATE)

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        try {
            val cutoff = LocalDate.now().minusDays(30)
            marks = prefs(ctx).getStringSet("marks", emptySet()).orEmpty()
                .filter { DateUtils.parse(it.split("|").getOrElse(1) { "" })?.isBefore(cutoff) != true }.toSet()
        } catch (e: Throwable) { }
    }

    fun gameId(tp: TopPick) = "${tp.leagueId}|${tp.date}|${tp.home}|${tp.away}|"

    fun toggle(ctx: Context, id: String) {
        marks = if (id in marks) marks - id else marks + id
        try { prefs(ctx).edit().putStringSet("marks", marks).apply() } catch (e: Throwable) { }
    }
}

/** "Options for this game" under a Korners pick: the first choice and alternatives from the lines that passed, each with its reason. */
@Composable
internal fun KornerOptions(tp: TopPick, source: String, choices: Map<String, String>, notes: Map<String, List<String>> = emptyMap()) {
    if (tp.pick.trends.isEmpty()) return
    val ctx = LocalContext.current
    remember { KornerNA.load(ctx) }
    val gid = KornerNA.gameId(tp)
    val chosen = choices[com.predictengines.app.data.ListChoices.id(source, tp)]
    var open by rememberSaveable(gid) { mutableStateOf(false) }
    var ask by rememberSaveable(gid) { mutableStateOf(false) }
    val off = KornerNA.marks.filter { it.startsWith(gid) }.map { it.removePrefix(gid) }.toSet()
    val unit = if (tp.pick.trends.firstOrNull()?.key?.startsWith("P") == true) 5.0 else 1.0
    val opts = remember(tp.pick.trends, off) { KornersEngine.options(tp.pick.trends, off, unit = unit) }
    Text(
        if (open) "Options for this game ▲" else "Options for this game ▼" + (if (off.isNotEmpty()) " (${off.size} not on your app)" else ""),
        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = IndigoPrimary,
        modifier = Modifier.clickable { open = !open }.padding(vertical = 4.dp)
    )
    if (!open) return
    fun pct(o: KornersEngine.Option) = "${Math.round(o.rate)}%"
    @Composable fun optionRow(o: KornersEngine.Option, first: KornersEngine.Option?, isFirst: Boolean) {
        Column(Modifier.padding(top = 6.dp)) {
            Column {
                Column {
                    Text(o.label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = if (isFirst) WinGreen else TextPrimary)
                    o.reasons.forEach {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = DrawAmber)
                    }
                    when {
                        o.key == chosen -> Text("Your choice", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = IndigoPrimary)
                        isFirst -> {}
                        first != null && o.rate >= first.rate -> Text("as strong as the first pick", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        first != null -> Text("backup: ${pct(o)} against ${pct(first)} for the first pick", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (o.key != tp.pick.key) TextButton(onClick = { com.predictengines.app.data.ListChoices.onChoose?.invoke(source, tp, o.key); ask = notes[com.predictengines.app.data.ListChoices.id(source, tp)].isNullOrEmpty() }) {
                        Text("Use this pick", color = IndigoPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(onClick = { KornerNA.toggle(ctx, gid + o.key) }) { Text("Not on my app", color = TextMuted, style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
    }
    val first = opts.first
    if (first == null) {
        Text("No line left for this game: every line is marked not on your app.", style = MaterialTheme.typography.labelMedium, color = TextMuted)
    } else {
        Text("First pick", style = MaterialTheme.typography.labelSmall, color = TextMuted)
        optionRow(first, first, true)
        if (opts.alternatives.isNotEmpty()) {
            Text("Alternatives", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 8.dp))
            opts.alternatives.forEach { optionRow(it, first, false) }
        }
    }
    run {
        val gk = com.predictengines.app.data.ListChoices.id(source, tp)
        OwnLine(tp, source, gk) { ask = notes[gk].isNullOrEmpty() }
        val own = com.predictengines.app.data.ListChoices.custom[gk]
        if (chosen != null && own != null && own.isNotEmpty() && own.all { it.key == chosen }) {
            val o = KornersEngine.options(own, emptySet(), 0, unit).all.firstOrNull()
            if (o != null) {
                Text("Your own line: ${o.label}", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = IndigoPrimary, modifier = Modifier.padding(top = 6.dp))
                o.reasons.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = DrawAmber) }
            }
        }
    }
    if (chosen != null) {
        val gameKey = com.predictengines.app.data.ListChoices.id(source, tp)
        ChoiceReasons(gameKey, notes[gameKey].orEmpty(), prompt = ask, onPrompted = { ask = false })
        TextButton(onClick = { com.predictengines.app.data.ListChoices.onChoose?.invoke(source, tp, null) }) {
            Text("Back to the model's pick", color = IndigoPrimary, style = MaterialTheme.typography.labelMedium)
        }
    }
    if (opts.dropped.isNotEmpty()) {
        Text("Not on your app", style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 8.dp))
        opts.dropped.forEach { o ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(o.label, style = MaterialTheme.typography.bodySmall, color = TextMuted, textDecoration = TextDecoration.LineThrough, modifier = Modifier.weight(1f))
                TextButton(onClick = { KornerNA.toggle(ctx, gid + o.key) }) { Text("Bring back", color = IndigoPrimary, style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
    Text(
        "All lines that passed (more than half of 5+ games): " + opts.all.joinToString(" · ") { o -> o.label.replace(" corners", "").replace(" cards", "").replace(" points", "") + " " + o.trends.joinToString("+") { "${it.k}/${it.n}" } },
        style = MaterialTheme.typography.labelSmall, color = TextMuted, modifier = Modifier.padding(top = 8.dp)
    )
}


/** "None of these? Pick my own line": any line for the match or for either team, Over or Under, within a sensible range. */
@Composable
private fun OwnLine(tp: TopPick, source: String, gameKey: String, onUsed: () -> Unit) {
    val cards = source == com.predictengines.app.data.ListPicksStore.CARDS
    val points = source == com.predictengines.app.data.ListPicksStore.BOOKINGS
    val noun = when { cards -> "cards"; points -> "points"; else -> "corners" }
    val prefixes = when { cards -> Triple("K_", "KC_H_", "KC_A_"); points -> Triple("P_", "PC_H_", "PC_A_"); else -> Triple("C_", "TC_H_", "TC_A_") }
    val scopes = listOf("Match" to prefixes.first, tp.homeDisplay to prefixes.second, tp.awayDisplay to prefixes.third)
    var open by rememberSaveable(gameKey + "own") { mutableStateOf(false) }
    var scope by remember(gameKey) { mutableStateOf(0) }
    var over by remember(gameKey) { mutableStateOf(true) }
    var line by remember(gameKey, scope, over) { mutableStateOf<Double?>(null) }
    Text(
        if (open) "None of these? Pick my own line ▲" else "None of these? Pick my own line ▼",
        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = IndigoPrimary,
        modifier = Modifier.clickable { open = !open }.padding(vertical = 6.dp)
    )
    if (!open) return
    fun range(from: Double, to: Double, step: Double): List<Double> { val out = ArrayList<Double>(); var v = from; while (v <= to + 0.001) { out.add(v); v += step }; return out }
    val lines = when {
        cards -> if (scope == 0) range(2.5, 7.5, 1.0) else range(0.5, 4.5, 1.0)
        points -> if (scope == 0) range(25.5, 75.5, 10.0) else range(5.5, 45.5, 10.0)
        scope == 0 -> if (over) range(6.5, 11.5, 1.0) else range(6.5, 12.5, 1.0)
        over -> range(1.5, 9.5, 1.0)
        else -> range(2.5, 9.5, 1.0)
    }
    LazyRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
        itemsIndexed(scopes) { i, s -> com.predictengines.app.ui.components.PillChip(s.first, scope == i, { scope = i }) }
    }
    androidx.compose.foundation.layout.Row(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
        com.predictengines.app.ui.components.PillChip("Over", over, { over = true })
        com.predictengines.app.ui.components.PillChip("Under", !over, { over = false })
    }
    LazyRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
        items(lines) { l -> com.predictengines.app.ui.components.PillChip(String.format(java.util.Locale.US, "%.1f", l), line == l, { line = l }) }
    }
    val l = line
    val who = if (scope == 0) "Match" else scopes[scope].first
    Text(
        if (l == null) "Choose a line." else "$who $noun ${if (over) "over" else "under"} ${String.format(java.util.Locale.US, "%.1f", l)}",
        style = MaterialTheme.typography.bodySmall, color = TextPrimary, modifier = Modifier.padding(top = 6.dp)
    )
    TextButton(enabled = l != null, onClick = {
        val key = scopes[scope].second + (if (over) "O" else "U") + String.format(java.util.Locale.US, "%.1f", l)
        com.predictengines.app.data.ListChoices.onChooseCustom?.invoke(source, tp, key)
        onUsed()
        open = false
    }) { Text("Use my own line", color = IndigoPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall) }
}

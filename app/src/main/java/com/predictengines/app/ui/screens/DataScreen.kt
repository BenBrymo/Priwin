package com.predictengines.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.Switch
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.reminders.ReminderPrefs
import com.predictengines.app.data.Kryptonites
import com.predictengines.app.data.KryptoMode
import com.predictengines.app.reminders.ReminderScheduler
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Edit
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.predictengines.app.data.DataKind
import com.predictengines.app.data.ImportInfo
import com.predictengines.app.data.League
import com.predictengines.app.data.NameLink
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.CodeLine
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.components.SecondaryButton
import com.predictengines.app.ui.components.TagChip
import com.predictengines.app.ui.theme.BrymoAccent
import com.predictengines.app.ui.theme.CardSurface
import com.predictengines.app.ui.theme.CardSurfaceAlt
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.LossRed
import com.predictengines.app.ui.theme.OutlineSubtle
import com.predictengines.app.ui.theme.PoissonAccent
import com.predictengines.app.ui.theme.StatsAccent
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.ui.theme.VioletAccent
import com.predictengines.app.ui.theme.WinGreen
import com.predictengines.app.viewmodel.AppUiState
import com.predictengines.app.viewmodel.MatchesOp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DataScreen(
    state: AppUiState,
    onImport: (DataKind, Uri) -> Unit,
    onClear: (DataKind) -> Unit,
    onAddLeague: (String) -> Unit,
    onDeleteLeague: (League) -> Unit,
    onHideLeague: (League) -> Unit,
    onRenameLeague: (League, String) -> Unit = { _, _ -> },
    onResetLeague: (League) -> Unit,
    onSetKryptoMode: (String, KryptoMode) -> Unit,
    onSetKryptoParam: (String, String, Int) -> Unit,
    onSetKryptoMarkets: (String, Set<String>) -> Unit,
    onResetKryptoRule: (com.predictengines.app.data.KryptoRule) -> Unit,
    onRestoreDismissed: () -> Unit,
    onSetLokiOn: (String, Boolean) -> Unit,
    onSetLokiParam: (String, Int) -> Unit,
    onCheckKrypto: () -> Unit,
    onSetTrend: (com.predictengines.app.data.Trends.Config) -> Unit,
    onSetWindow: (com.predictengines.app.data.PerformanceReport.Window) -> Unit,
    onCaptainDecide: (com.predictengines.app.data.CaptainPlanet.Proposal, Boolean) -> Unit,
    onCaptainLift: (String) -> Unit,
    onSetCaptain: (com.predictengines.app.data.CaptainPlanet.Config) -> Unit,
    onShowLeague: (League) -> Unit,
    onUnlink: (NameLink) -> Unit,
    onExportMatches: (Uri) -> Unit,
    onBackup: (Uri) -> Unit,
    onPack: (Uri) -> Unit = {},
    onRestore: (Uri) -> Unit,
    onSetAutoSettleFrom: (String) -> Unit,
    onSettleAll: (String?) -> Unit = {},
    onSetLiteList: (String, com.predictengines.app.data.LiteLists.Mode) -> Unit = { _, _ -> }
) {
    val league = state.selected
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) onExportMatches(uri)
    }

    // One system file picker, reused for both file types. Storage Access Framework:
    // no storage permission is needed, the user just picks the file.
    var pendingKind by remember { mutableStateOf<DataKind?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val kind = pendingKind
        if (uri != null && kind != null) onImport(kind, uri)
        pendingKind = null
    }
    fun pick(kind: DataKind) {
        pendingKind = kind
        picker.launch(arrayOf("*/*"))
    }

    val backupMaker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri != null) onBackup(uri)
    }
    var guardPack by remember { mutableStateOf(false) }
    val packMaker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri: Uri? ->
        if (uri != null) onPack(uri)
    }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) restoreUri = uri
    }

    // the installed version, so you can tell which build is running
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val versionText = remember {
        runCatching {
            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            "Priwin v${info.versionName} (build ${androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(info)})"
        }.getOrDefault("")
    }
    var showAdd by remember { mutableStateOf(false) }
    var editingSettleDate by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<League?>(null) }
    var toReset by remember { mutableStateOf<League?>(null) }
    var renaming by remember { mutableStateOf<League?>(null) }

    val pageScroll = rememberScrollState()
    val pageScope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(pageScroll)
            .padding(horizontal = 16.dp)
            .padding(top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (versionText.isNotBlank()) {
            Text(versionText, style = MaterialTheme.typography.labelMedium, color = TextMuted)
        }
        if (league != null) {
            DataSourceCard(
                title = "Match results",
                subtitle = "Played games the models learn from",
                accent = BrymoAccent,
                info = state.matchesImport,
                fallback = if (league.assetFile != null) "Built-in dataset · ${state.matchCount} matches" else "Nothing loaded yet",
                canReset = state.matchesImport != null,
                resetLabel = if (league.assetFile != null) "Restore built-in" else "Remove",
                onLoad = { pick(DataKind.MATCHES) },
                onReset = { onClear(DataKind.MATCHES) },
                op = state.matchesOp?.takeIf { it.leagueId == league.id },
                liveStep = state.loadStep
            )
            if (state.matchCount > 0) {
                Text(
                    if (state.halfTimeCount >= com.predictengines.app.engine.FirstHalfEngine.MIN_LEAGUE_GAMES)
                        "Half-time scores: ${state.halfTimeCount} games (HTHG / HTAG), so 1st-half goals picks are on for this league."
                    else if (state.halfTimeCount > 0)
                        "Half-time scores: only ${state.halfTimeCount} games; 1st-half goals picks need ${com.predictengines.app.engine.FirstHalfEngine.MIN_LEAGUE_GAMES}."
                    else "No half-time scores (HTHG / HTAG columns) in this league's matches file, so it has no 1st-half goals picks.",
                    style = MaterialTheme.typography.labelMedium, color = TextMuted
                )
            }
            if (state.addedScoreKeys.isNotEmpty() || state.matchCount > 0) {
                SecondaryButton(
                    text = "Export ${league.name} matches" + if (state.addedScoreKeys.isNotEmpty()) " (incl. ${state.addedScoreKeys.size} added scores)" else "",
                    onClick = { exporter.launch("${league.id}_matches.csv") },
                    icon = Icons.Filled.Download
                )
            }

            DataSourceCard(
                title = "League fixtures",
                subtitle = "Upcoming games to predict",
                accent = PoissonAccent,
                info = state.fixturesImport,
                fallback = if (state.builtInFixtures) {
                    "Built-in fixtures · ${state.fixtures.size} games"
                } else "No fixtures loaded yet",
                canReset = state.fixturesImport != null,
                resetLabel = if (state.builtInFixtures) "Restore built-in" else "Remove",
                onLoad = { pick(DataKind.FIXTURES) },
                onReset = { onClear(DataKind.FIXTURES) }
            )
        }

        DataSourceCard(
            title = "Stats data",
            subtitle = "Stats model · shared by all leagues · a loaded file is added on top of the built-in stats",
            accent = StatsAccent,
            info = state.statsImport,
            fallback = if (state.statsRowCount > 0) "Built-in stats · ${state.statsRowCount} rows" else "No stats loaded",
            canReset = state.statsImport != null,
            resetLabel = "Restore built-in",
            onLoad = { pick(DataKind.STATS) },
            onReset = { onClear(DataKind.STATS) }
        )
        if (state.statsRowCount > 0) {
            Text(
                "Used markets: ${state.statsUsedMarkets.joinToString().ifEmpty { "none" }}" +
                    if (state.statsIgnoredMarkets.isNotEmpty()) {
                        "\nIgnored (not understood): ${state.statsIgnoredMarkets.joinToString()}"
                    } else "",
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        AppCard(title = "File format", subtitle = "CSV, TSV or TXT · comma, semicolon or tab", accentColor = IndigoPrimary) {
            Text("Match results", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            CodeLine("Date,Time,HomeTeam,AwayTeam,FTHG,FTAG\n21/08/2026,20:00,Arsenal,Coventry,3,0")
            Spacer(Modifier.height(14.dp))
            Text("Fixtures", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            CodeLine("Date,HomeTeam,AwayTeam\n19/10/2026 19:00,Tottenham,Coventry")
            Spacer(Modifier.height(14.dp))
            Text("Stats", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            CodeLine("market,season,rank,team,stat_value,games,percentage\nAway Wins,2026/2027,2,Manchester City,3,3,100%")
            Spacer(Modifier.height(14.dp))
            Text(
                "Column order doesn't matter and extra columns are ignored. The kick-off time can be a separate " +
                    "Time column or sit in the Date cell (19/10/2026 19:00). Dates in both matches and fixtures " +
                    "files are Day/Month/Year; yyyy-MM-dd also works. Team names in the " +
                    "fixtures file are matched to the matches file automatically, ignoring case, accents and " +
                    "suffixes like FC.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
        }

        AppCard(
            title = "Name links",
            subtitle = "Names you told the app are the same club",
            accentColor = StatsAccent
        ) {
            Text(
                "Common spellings (Man City / Manchester City, AS Roma / Roma, Ath Madrid / Atletico Madrid) are " +
                    "matched automatically across your matches, fixtures and stats. If a team still isn't " +
                    "recognised, tap Link on it in Fixtures or in the Stats card and pick the right team. " +
                    "No file editing needed.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextMuted
            )
            if (state.nameLinks.isEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("No links yet.", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
            } else {
                Spacer(Modifier.height(8.dp))
                state.nameLinks.forEach { link ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${link.a}  =  ${link.b}",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextPrimary
                        )
                        IconButton(onClick = { onUnlink(link) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Remove link", tint = LossRed)
                        }
                    }
                }
            }
        }

        AppCard(
            title = "Automatic settling",
            subtitle = "When a newer matches file contains the score of a played fixture, its stats and picks are settled for you, once.",
            accentColor = PoissonAccent
        ) {
            Text(
                "Counting games played on or after ${state.autoSettleFrom.ifBlank { "today" }}",
                style = MaterialTheme.typography.bodyLarge, color = TextPrimary
            )
            Text(
                "Earlier games are left alone: the stats file already counts them, so they can never change a record twice. " +
                    "Set this to the day after your stats file ends (it was current to 26 Oct 2026, so 27 Oct 2026).",
                style = MaterialTheme.typography.bodyMedium, color = TextSecondary
            )
            TextButton(onClick = { editingSettleDate = true }) { Text("Change start date", color = IndigoPrimary) }
            Button(onClick = { onSettleAll(null) }, enabled = !state.settleAllBusy, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.settleAllBusy) "Settling…" else "Settle all leagues now")
            }
            var pickedId by remember { mutableStateOf(state.selected?.id ?: state.leagues.firstOrNull()?.id) }
            var menuOpen by remember { mutableStateOf(false) }
            val pickedLeague = state.leagues.firstOrNull { it.id == pickedId }
            androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.layout.Box(Modifier.weight(1f)) {
                    androidx.compose.material3.OutlinedButton(onClick = { menuOpen = true }, enabled = !state.settleAllBusy, modifier = Modifier.fillMaxWidth()) {
                        Text(pickedLeague?.name ?: "Pick a league", maxLines = 1)
                    }
                    androidx.compose.material3.DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        state.leagues.forEach { l ->
                            androidx.compose.material3.DropdownMenuItem(text = { Text(l.name) }, onClick = { pickedId = l.id; menuOpen = false })
                        }
                    }
                }
                Button(onClick = { pickedId?.let { onSettleAll(it) } }, enabled = !state.settleAllBusy && pickedId != null) { Text("Settle this league") }
            }
            if (state.settleAllBusy) {
                if (state.settleProgress < 0f) androidx.compose.material3.LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 10.dp), color = IndigoPrimary)
                else androidx.compose.material3.LinearProgressIndicator(progress = { state.settleProgress }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp), color = IndigoPrimary)
                Text((if (state.settleProgress < 0f) "" else "${(state.settleProgress * 100).toInt()}% · ") + state.settleAllNote, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(top = 4.dp))
            }
            state.settleAllSummary.forEachIndexed { i, line ->
                Text(
                    if (i == 0) line else "• $line", style = if (i == 0) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                    color = if (i == 0) TextPrimary else TextSecondary, modifier = Modifier.padding(top = 4.dp)
                )
            }
        }

        AppCard(
            title = "Kryptonites",
            subtitle = "Rules that watch teams' results and flag their fixtures and picks. Open a group to change a rule's numbers, the pick types it counts for, and what it does.",
            accentColor = LossRed
        ) {
            KryptoSettings(state, onSetKryptoMode, onSetKryptoParam, onSetKryptoMarkets, onResetKryptoRule, onRestoreDismissed)
        }

        AppCard(
            title = "Check Kryptonite flags",
            subtitle = "Recounts the selected league's flags from its matches file and shows the games behind each one, so a wrong flag can be traced to a missing or wrong game.",
            accentColor = LossRed
        ) {
            KryptoCheck(state, onCheckKrypto)
        }

        AppCard(
            title = "Lokis",
            subtitle = "Rules that turn Kryptonite flags into picks. They appear in the Loki tab of Top picks and are judged and reported like the other lists. Lokis ignore your Hide and Push-to-bottom switches.",
            accentColor = IndigoPrimary
        ) {
            LokiSettings(state, onSetLokiOn, onSetLokiParam)
        }

        WeekGamesCard(state)

        TidyScoresCard(state)

        run {
            var showSecondary by remember { mutableStateOf(false) }
            if (showSecondary) SecondaryCheckDialog(state) { showSecondary = false }
            AppCard(
                title = "Secondary data check",
                subtitle = "Link team names between the main matches file and an early secondary file, then compare the results. Mismatches are listed with what to do. Your main data is never changed.",
                accentColor = DrawAmber,
                onClick = { showSecondary = true }
            ) {}
        }

        run {
            var showTracker by remember { mutableStateOf(false) }
            if (showTracker) KryptoTrackerDialog(state) { showTracker = false }
            AppCard(
                title = "Kryptonite tracker",
                subtitle = "Every flagged game with the model's pick and the result, by league and team. Turn a rule off in a league or remove a team's tag.",
                accentColor = LossRed,
                onClick = { showTracker = true }
            ) {
                Text("Tap to open", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            }
        }

        run {
            var showChoices by remember { mutableStateOf(false) }
            if (showChoices) ChoicesDialog(state) { showChoices = false }
            AppCard(
                title = "Your choices",
                subtitle = "The lines you picked in Korners, Cards and Booking points when the model's pick was not on your bet app, against the model's picks, with the reasons and results.",
                accentColor = IndigoPrimary,
                onClick = { showChoices = true }
            ) {
                Text("${state.listChoices.size} ${if (state.listChoices.size == 1) "choice" else "choices"} so far · tap to open", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            }
        }

        AppCard(
            title = "Lists in Priwin Picks",
            subtitle = "Choose which lists Priwin Picks shows. Automatic = only when the list's slips have earned a place. Always show = the list appears even before it has proven itself, with a \"${com.predictengines.app.data.LiteLists.TAG}\" tag. Never show = kept out. Your choices reach Priwin Picks with the next data pack.",
            accentColor = IndigoPrimary
        ) {
            com.predictengines.app.data.LiteLists.ALL.forEach { (label, source) ->
                val mode = com.predictengines.app.data.LiteLists.mode(state, source)
                Text(label, style = MaterialTheme.typography.bodyMedium, color = TextPrimary, modifier = Modifier.padding(top = 8.dp))
                androidx.compose.foundation.layout.Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.predictengines.app.data.LiteLists.Mode.entries.forEach { m ->
                        com.predictengines.app.ui.components.PillChip(text = m.label, selected = mode == m, onClick = { onSetLiteList(source, m) })
                    }
                }
            }
        }

        AppCard(
            title = "Results counted",
            subtitle = "One setting for the Report, Trends and Captain Planet",
            accentColor = IndigoPrimary
        ) {
            ResultsWindowRow(state, onSetWindow)
        }

        AppCard(
            title = "Trend picks",
            subtitle = "The Trends tab gathers each week's picks from the leagues and markets the Report calls Strong. It makes no predictions of its own.",
            accentColor = WinGreen
        ) {
            TrendSettings(state, onSetTrend)
        }

        AppCard(
            title = "Captain Planet",
            subtitle = "Finds markets that are clearly bad in your results and proposes dropping them from every list. Nothing changes until you approve.",
            accentColor = DrawAmber
        ) {
            CaptainPlanetCard(state, onCaptainDecide, onCaptainLift, onSetCaptain)
        }

        ReminderCard()

        MemoryCard()

        DateCheckCard(state)

        ReleaseNotesCard()

        ContactCard()

        EarlyPackCard(state)

        SavedWeeksCard(state)

        AppCard(
            title = "Backup & restore",
            subtitle = "Ticks and reports, name links, added scores, stats edits and loaded files in one file. Make one before uninstalling or changing phone. \"Publish data pack\" makes the same file for Priwin Picks: upload it to the pack link the Priwin Picks app reads.",
            accentColor = WinGreen
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton(
                    text = "Back up",
                    onClick = {
                        val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        backupMaker.launch("priwin_backup_$day.zip")
                    },
                    icon = Icons.Filled.Download,
                    color = WinGreen,
                    modifier = Modifier.weight(1f)
                )
                SecondaryButton(
                    text = "Restore",
                    onClick = { restorePicker.launch(arrayOf("*/*")) },
                    icon = Icons.Filled.UploadFile,
                    modifier = Modifier.weight(1f)
                )
            }
            run {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                val last = remember { com.predictengines.app.data.BackupManager(ctx).autoBackupAt() }
                val old = last == 0L || System.currentTimeMillis() - last > 7L * 86_400_000L
                Text(
                    if (last == 0L) "Automatic backup: none yet. It is saved in Downloads/Priwin about a minute after the app opens and after every matches import (Android 10 or newer). Press Back up to be safe."
                    else "Automatic backup: " + SimpleDateFormat("EEE d MMM HH:mm", Locale.getDefault()).format(Date(last)) + " in Downloads/Priwin. It stays on the phone after an uninstall; use Restore to bring it back." + if (old) " It is over a week old. Open the app and wait a minute, or press Back up." else "",
                    style = MaterialTheme.typography.labelMedium, color = if (old) LossRed else TextMuted
                )
            }
            if (guardPack) PublishGuard(state, "pack", onGo = { packMaker.launch("pack.zip") }, onDone = { guardPack = false })
            SecondaryButton(
                text = "Publish data pack (for Priwin Picks)",
                onClick = { guardPack = true },
                icon = Icons.Filled.Download,
                modifier = Modifier.fillMaxWidth()
            )
        }

        AppCard(
            title = "Leagues",
            subtitle = "Add any league, then load its files. Hide a built-in league to take it out of the app (nothing is deleted).",
            accentColor = VioletAccent,
            trailing = {
                IconButton(onClick = { showAdd = true }) {
                    Icon(Icons.Filled.Add, contentDescription = "Add league", tint = VioletAccent)
                }
            }
        ) {
            state.leagues.forEach { l ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        l.name,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (l.id == league?.id) TextPrimary else TextSecondary
                    )
                    IconButton(onClick = { renaming = l }) {
                        Icon(Icons.Filled.Edit, contentDescription = "Rename ${l.name}", tint = TextSecondary)
                    }
                    IconButton(onClick = { toReset = l }) {
                        Icon(Icons.Filled.RestartAlt, contentDescription = "Reset ${l.name}", tint = TextSecondary)
                    }
                    if (l.isCustom) {
                        TagChip("Custom", VioletAccent)
                        IconButton(onClick = { toDelete = l }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete ${l.name}", tint = LossRed)
                        }
                    } else {
                        Text("Built-in", style = MaterialTheme.typography.labelSmall, color = TextMuted)
                        IconButton(onClick = { onHideLeague(l) }) {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = "Hide ${l.name}", tint = TextSecondary)
                        }
                    }
                }
            }
            if (state.duplicateLeagues.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Left out: same name as another league", style = MaterialTheme.typography.labelLarge, color = DrawAmber)
                Text(
                    "The copy with the right files is kept. These are not used anywhere; delete a custom one to tidy up.",
                    style = MaterialTheme.typography.labelSmall, color = TextMuted
                )
                state.duplicateLeagues.forEach { l ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            l.name + if (l.isCustom) " (custom)" else " (built-in)",
                            modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = TextMuted
                        )
                        if (l.isCustom) {
                            IconButton(onClick = { toDelete = l }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete ${l.name}", tint = LossRed)
                            }
                        }
                    }
                }
            }
            if (state.hiddenLeagues.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Hidden leagues", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                state.hiddenLeagues.forEach { l ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(l.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, color = TextMuted)
                        TextButton(onClick = { onShowLeague(l) }) { Text("Show again", color = IndigoPrimary) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            SecondaryButton(
                text = "Add a league",
                onClick = { showAdd = true },
                icon = Icons.Filled.Add,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
    // jumps to the bottom, and back to the top once you are down there
    val nearBottom = pageScroll.maxValue > 0 && pageScroll.value > pageScroll.maxValue / 2
    androidx.compose.material3.SmallFloatingActionButton(
        onClick = { pageScope.launch { if (nearBottom) pageScroll.animateScrollTo(0) else pageScroll.animateScrollTo(pageScroll.maxValue) } },
        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
        containerColor = CardSurface, contentColor = IndigoPrimary
    ) { Icon(if (nearBottom) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = if (nearBottom) "Jump to top" else "Jump to bottom") }
    }

    renaming?.let { l ->
        var newName by remember(l.id) { mutableStateOf(l.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename league") },
            text = {
                Column {
                    Text("Only the name you see changes. The league's data, results and lists stay as they are.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    androidx.compose.material3.OutlinedTextField(value = newName, onValueChange = { newName = it.take(40) }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                }
            },
            confirmButton = { TextButton(enabled = newName.isNotBlank(), onClick = { onRenameLeague(l, newName); renaming = null }) { Text("Save") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { onRenameLeague(l, ""); renaming = null }) { Text("Original name", color = TextMuted) }
                    TextButton(onClick = { renaming = null }) { Text("Cancel") }
                }
            }
        )
    }
    if (showAdd) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            containerColor = CardSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Add league") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("League name") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CardSurfaceAlt,
                        unfocusedContainerColor = CardSurfaceAlt,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                        focusedLabelColor = IndigoPrimary,
                        unfocusedLabelColor = TextSecondary,
                        focusedBorderColor = IndigoPrimary,
                        unfocusedBorderColor = OutlineSubtle,
                        cursorColor = IndigoPrimary
                    )
                )
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onAddLeague(name.trim())
                        showAdd = false
                    }
                ) { Text("Add", color = if (name.isNotBlank()) IndigoPrimary else TextMuted) }
            },
            dismissButton = {
                TextButton(onClick = { showAdd = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    if (editingSettleDate) {
        var text by remember { mutableStateOf(state.autoSettleFrom) }
        val valid = Regex("\\d{4}-\\d{2}-\\d{2}").matches(text) && runCatching { java.time.LocalDate.parse(text) }.isSuccess
        AlertDialog(
            onDismissRequest = { editingSettleDate = false },
            containerColor = CardSurface, titleContentColor = TextPrimary, textContentColor = TextSecondary,
            title = { Text("Settle games played from") },
            text = {
                OutlinedTextField(
                    value = text, onValueChange = { text = it.take(10) }, singleLine = true,
                    label = { Text("Date (yyyy-MM-dd)") }, colors = com.predictengines.app.ui.components.inputColors()
                )
            },
            confirmButton = {
                TextButton(enabled = valid, onClick = { onSetAutoSettleFrom(text); editingSettleDate = false }) {
                    Text("Save", color = if (valid) IndigoPrimary else TextMuted)
                }
            },
            dismissButton = { TextButton(onClick = { editingSettleDate = false }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    restoreUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { restoreUri = null },
            containerColor = CardSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Restore this backup?") },
            text = { Text("This replaces your current ticks, name links, added scores, stats edits and loaded files with the ones in the backup.") },
            confirmButton = {
                TextButton(onClick = { onRestore(uri); restoreUri = null }) { Text("Restore", color = IndigoPrimary) }
            },
            dismissButton = { TextButton(onClick = { restoreUri = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    toReset?.let { target ->
        AlertDialog(
            onDismissRequest = { toReset = null },
            containerColor = CardSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Reset ${target.name}?") },
            text = {
                Text(
                    "This removes the matches and fixtures files you imported for this league and every score you entered, " +
                        "and takes back what those scores added to your stats. The league goes back to its built-in data. " +
                        "Your own ticks, other leagues and the stats file's other changes are kept."
                )
            },
            confirmButton = {
                TextButton(onClick = { onResetLeague(target); toReset = null }) { Text("Reset", color = LossRed) }
            },
            dismissButton = { TextButton(onClick = { toReset = null }) { Text("Cancel", color = TextSecondary) } }
        )
    }

    toDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            containerColor = CardSurface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Delete ${target.name}?") },
            text = { Text("This removes the league and any files you loaded into it.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteLeague(target)
                    toDelete = null
                }) { Text("Delete", color = LossRed) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun DataSourceCard(
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    info: ImportInfo?,
    fallback: String,
    canReset: Boolean,
    resetLabel: String,
    onLoad: () -> Unit,
    onReset: () -> Unit,
    op: MatchesOp? = null,
    liveStep: String = ""
) {
    AppCard(title = title, subtitle = subtitle, accentColor = accent) {
        if (info != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TagChip("Imported", WinGreen)
                Spacer(Modifier.width(10.dp))
                Text(
                    info.fileName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(8.dp))
            val skipped = if (info.skipped > 0) " · ${info.skipped} rows skipped" else ""
            Text(
                "${info.rows} rows$skipped · ${formatTime(info.importedAtMillis)}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        } else {
            Text(fallback, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
        }

        if (op != null) {
            Spacer(Modifier.height(10.dp))
            if (op.working) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = accent)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        liveStep.ifBlank { op.text }, style = MaterialTheme.typography.bodyMedium, color = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else if (op.summary.isNotBlank()) {
                Text(op.summary, style = MaterialTheme.typography.bodyMedium, color = WinGreen)
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PrimaryButton(
                text = if (info != null) "Replace file" else "Load from phone",
                onClick = onLoad,
                enabled = op?.working != true,
                icon = Icons.Filled.UploadFile,
                color = accent,
                modifier = Modifier.weight(1f)
            )
            if (canReset) {
                SecondaryButton(
                    text = resetLabel,
                    onClick = onReset,
                    icon = Icons.Filled.RestartAlt,
                    enabled = op?.working != true
                )
            }
        }
    }
}

private fun formatTime(millis: Long): String =
    SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()).format(Date(millis))


/** Daily phone reminder for the picks that kick off today and tomorrow (Top 20, Handicap and Over 1.5 lists). */
@Composable
private fun ReminderCard() {
    val context = androidx.compose.ui.platform.LocalContext.current.applicationContext
    var on by remember { mutableStateOf(ReminderPrefs.enabled(context)) }
    var hour by remember { mutableStateOf(ReminderPrefs.hour(context)) }
    var note by remember { mutableStateOf<String?>(null) }

    fun apply(enabled: Boolean) {
        on = enabled
        ReminderPrefs.setEnabled(context, enabled)
        ReminderScheduler.sync(context)
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            apply(true)
            note = null
        } else {
            apply(false)
            note = "Notifications are blocked for Priwin. Allow them in the phone's app settings to get reminders."
        }
    }

    AppCard(
        title = "Pick reminders",
        subtitle = "A notification at the time you choose, even when the app is closed, listing the Top 20, Handicap and Over 1.5 picks that kick off today and tomorrow.",
        accentColor = DrawAmber
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Remind me every day", style = MaterialTheme.typography.titleSmall, color = TextPrimary, modifier = Modifier.weight(1f))
            Switch(
                checked = on,
                onCheckedChange = { want ->
                    if (!want) apply(false)
                    else if (ReminderScheduler.canNotify(context)) { apply(true); note = null }
                    else if (android.os.Build.VERSION.SDK_INT >= 33) permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    else apply(true)
                }
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("Time of day", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (h in listOf(6, 7, 8, 9, 10, 11, 12, 14, 16, 18, 20, 21)) {
                PillChip(
                    text = String.format(Locale.US, "%02d:00", h),
                    selected = hour == h,
                    onClick = {
                        hour = h
                        ReminderPrefs.setHour(context, h)
                        ReminderScheduler.sync(context)
                    }
                )
            }
        }
        Text(
            "The phone may deliver it a few minutes late to save battery.",
            style = MaterialTheme.typography.labelSmall, color = TextMuted
        )
        TextButton(onClick = {
            note = when {
                !ReminderScheduler.canNotify(context) -> "Turn the reminders on first, and allow notifications when asked."
                ReminderScheduler.notify(context, force = true) -> "Sent. Check your notifications."
                else -> "Couldn't show a notification."
            }
        }) { Text("Send a test now", color = IndigoPrimary) }
        note?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = TextSecondary) }
    }
}

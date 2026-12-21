package com.predictengines.app.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.predictengines.app.data.Analysis
import com.predictengines.app.data.DataKind
import com.predictengines.app.data.DateUtils
import com.predictengines.app.data.Kryptonites
import com.predictengines.app.data.KryptoMode
import com.predictengines.app.data.ConsensusVote
import com.predictengines.app.data.ConsensusPick
import com.predictengines.app.data.Fixture
import com.predictengines.app.data.FixtureItem
import com.predictengines.app.data.FixtureSummary
import com.predictengines.app.data.ImportInfo
import com.predictengines.app.data.ImportResult
import com.predictengines.app.data.League
import com.predictengines.app.data.LeagueRepository
import com.predictengines.app.data.Match
import com.predictengines.app.data.NameLink
import com.predictengines.app.data.NameLinksStore
import com.predictengines.app.data.PredictionRecord
import com.predictengines.app.data.ResultsStore
import com.predictengines.app.data.TrackablePick
import com.predictengines.app.data.TopPick
import com.predictengines.app.data.MatchExtras
import com.predictengines.app.data.ScoreCell
import com.predictengines.app.data.ScoreConflict
import com.predictengines.app.data.ListPicksStore
import com.predictengines.app.data.PerformanceReport
import com.predictengines.app.data.RedEvent
import com.predictengines.app.data.PlayerStatus
import com.predictengines.app.data.PlayersStore
import com.predictengines.app.data.KeyPlayers
import com.predictengines.app.data.KeyPlayer
import com.predictengines.app.data.ResultExtrasStore
import com.predictengines.app.data.settleSignature
import com.predictengines.app.engine.ResultJudge
import com.predictengines.app.data.StatDelta
import com.predictengines.app.data.LedgerEntry
import com.predictengines.app.data.LeagueDiskCache
import com.predictengines.app.data.BackupManager
import com.predictengines.app.data.LoadedData
import com.predictengines.app.data.fixtureKey
import com.predictengines.app.data.isPostponed
import com.predictengines.app.data.scoreKey
import com.predictengines.app.engine.StatsUpdater
import com.predictengines.app.engine.TopPicksEngine
import com.predictengines.app.data.StatRow
import com.predictengines.app.data.TeamMatcher
import com.predictengines.app.engine.BrymoEngine
import com.predictengines.app.engine.ConsensusEngine
import com.predictengines.app.engine.FirstHalfEngine
import com.predictengines.app.engine.TeamGoalsEngine
import com.predictengines.app.engine.PoissonEngine
import com.predictengines.app.engine.StatsEngine
import com.predictengines.app.engine.TeamStatsEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppUiState(
    val hiddenLeagues: List<League> = emptyList(),
    /** Leagues left out because another league has the same name and better files. */
    val duplicateLeagues: List<League> = emptyList(),
    /** What each Kryptonite does to flagged fixtures and picks (rule id -> mode). */
    val kryptoModes: Map<String, KryptoMode> = emptyMap(),
    val news: List<com.predictengines.app.data.TeamNews> = emptyList(),
    val kryptoConfig: com.predictengines.app.data.KryptoConfig = com.predictengines.app.data.KryptoConfig(),
    val players: List<KeyPlayer> = emptyList(),
    val answeredReds: Set<String> = emptySet(),
    val pendingReds: List<RedEvent> = emptyList(),
    val leagues: List<League> = emptyList(),
    val selected: League? = null,
    val isLoading: Boolean = true,
    /** What the loader is doing right now, shown under the loading animation. */
    val loadStep: String = "",
    val teams: List<String> = emptyList(),
    val matchCount: Int = 0,
    val matchesImport: ImportInfo? = null,
    /** How many of the league's played games have a half-time score (the 1st-half goals picks need at least 60). */
    val halfTimeCount: Int = 0,
    val fixturesImport: ImportInfo? = null,
    /** True when this league ships with its own fixtures file. */
    val builtInFixtures: Boolean = false,
    val fixtures: List<FixtureItem> = emptyList(),
    /** Known final scores of this league's games, keyed by [scoreKey] (matches file + scores added in the app). */
    val scores: Map<String, Match> = emptyMap(),
    /** The subset of [scores] the user typed in (these can be edited or removed). */
    val addedScoreKeys: Set<String> = emptySet(),
    /** Every row of the stats data in use (built-in + the user's edits), for the Stats editor. */
    val statsRows: List<StatRow> = emptyList(),

    // Stats model data (global: one stats file covers every league)
    val statsImport: ImportInfo? = null,
    val statsRowCount: Int = 0,
    val statsUsedMarkets: List<String> = emptyList(),
    val statsIgnoredMarkets: List<String> = emptyList(),

    /** Names the user linked as the same club (tap Link on an unrecognised team). */
    val nameLinks: List<NameLink> = emptyList(),
    /** Every team name in the stats data, for the link picker. */
    val statsTeams: List<String> = emptyList(),

    /** Best consensus picks across every league's upcoming fixtures (the Top picks tab). */
    val topPicks: List<TopPick> = emptyList(),
    val topPicksLoading: Boolean = true,
    /** True while "Refresh all weeks" is working every list out again. */
    val listsRefreshing: Boolean = false,
    /** Set when a new pack lands: the full-screen "slips are ready" celebration. */
    val packCelebration: com.predictengines.app.reminders.PackWatch.Celebration? = null,
    /** What "Check result" found for a game (league|date|home|away): shown under the game. */
    val resultChecks: Map<String, String> = emptyMap(),
    /** Games where a league's fixtures file and matches file disagree (Priwin's Date check). */
    val dateMismatches: List<com.predictengines.app.data.DateCheck.Item> = emptyList(),
    val dateCheckBusy: Boolean = false,
    /** What the Date check is doing or just did (shown inside the Date check screens, where a message bar would be hidden). */
    val dateCheckNote: String = "",
    /** Brymo's best handicap picks and the best "Over 1.5 goals" picks, best 20 per week across all leagues. */
    /** Played games with no score, per league id (from every league's loaded data). */
    val missingByLeague: Map<String, Int> = emptyMap(),
    /** Leagues whose count of played games without a result is being worked out right now. */
    val missingChecking: Set<String> = emptySet(),
    /** Picks that were on the weekly lists (Top 20 / Handicap / Over 1.5), settled or still waiting. */
    val listEntries: List<ListPicksStore.Entry> = emptyList(),
    val handicapPicks: List<TopPick> = emptyList(),
    val over15Picks: List<TopPick> = emptyList(),
    val lokiPicks: List<TopPick> = emptyList(),
    val cornerPicks: List<TopPick> = emptyList(),
    val h1u15Picks: List<TopPick> = emptyList(),
    val h1u25Picks: List<TopPick> = emptyList(),
    val h1o05Picks: List<TopPick> = emptyList(),
    val h2o05Picks: List<TopPick> = emptyList(),
    val teamGoalPicks: List<TopPick> = emptyList(),
    val teamCornerPicks: List<TopPick> = emptyList(),
    val totalCornerPicks: List<TopPick> = emptyList(),
    val kornerPicks: List<TopPick> = emptyList(),
    val cardPicks: List<TopPick> = emptyList(),
    val bookingPicks: List<TopPick> = emptyList(),
    val over25Picks: List<TopPick> = emptyList(),
    val ggPicks: List<TopPick> = emptyList(),
    val winDrawPicks: List<TopPick> = emptyList(),
    val under25Picks: List<TopPick> = emptyList(),
    /** Trend picks (picks in league-and-market spots the data backs), the spots themselves, and the two limits that define "strong". */
    val trendPicks: List<TopPick> = emptyList(),
    /** Trend picks grouped by the list whose Report rows back them (Top 20, Handicap, Over 1.5, Loki, Corners). */
    val trendByList: Map<String, List<TopPick>> = emptyMap(),
    /** Per list (and all lists): how each pick type has done in the Report (name to tally), used for the bet slips. */
    val listRates: Map<String, Map<String, com.predictengines.app.data.PerformanceReport.Tally>> = emptyMap(),
    val trendStrong: List<com.predictengines.app.data.Trends.Spot> = emptyList(),
    val trendCold: List<com.predictengines.app.data.Trends.Spot> = emptyList(),
    val trendConfig: com.predictengines.app.data.Trends.Config = com.predictengines.app.data.Trends.Config(),
    /** How the Trends filter would have done on past picks (each judged only by what was known before its game). */
    val trendBacktest: com.predictengines.app.data.Trends.Backtest? = null,
    /** Captain Planet: markets dropped (approved), proposals waiting for approval, and its settings. */
    val cpBans: Set<String> = emptySet(),
    val cpProposals: List<com.predictengines.app.data.CaptainPlanet.Proposal> = emptyList(),
    /** Games marked postponed (fixture keys). They leave every list and are not waiting for a result. */
    val postponed: Set<String> = emptySet(),
    /** Lists showing only their best 20 picks a week (the rest show every pick). */
    val bestOnly: Set<String> = emptySet(),
    val bets: List<com.predictengines.app.data.Bet> = emptyList(),
    val canUndoBets: Boolean = false,
    /** Per list: the leagues at 80% or more in that list (Report, all time, enough picks). Their picks are always included. */
    val strongLeagues: Map<String, Set<String>> = emptyMap(),
    /** "Settle all leagues now" (Data tab): true while it runs, the line showing where it is, and the summary when it ends. */
    /** Which lists Priwin Picks shows: list source -> LiteLists.Mode name (missing = automatic). */
    val liteListModes: Map<String, String> = emptyMap(),
    /** Lines the user picked for a game in place of the model's pick (see [com.predictengines.app.data.ListChoices]). */
    val listChoices: Map<String, String> = emptyMap(),
    val listChoiceNotes: Map<String, List<String>> = emptyMap(),
    val settleAllBusy: Boolean = false,
    val settleAllNote: String = "",
    val settleProgress: Float = 0f,
    val settleAllSummary: List<String> = emptyList(),
    /** Priwin Picks: a data pack check is running, and when the installed pack was made (0 = built-in data only). */
    val packChecking: Boolean = false,
    val packAt: Long = 0L,
    /** A key players CSV that was read and is waiting for you to confirm (add and update, or replace the teams in it). */
    val playersPreview: com.predictengines.app.data.PlayersCsv.Preview? = null,
    val cpConfig: com.predictengines.app.data.CaptainPlanet.Config = com.predictengines.app.data.CaptainPlanet.Config(),
    val lokiConfig: com.predictengines.app.data.LokiConfig = com.predictengines.app.data.LokiConfig(),

    /** Corners / cards / first scorer the user typed in for played games, keyed by fixture. */
    val extras: Map<String, MatchExtras> = emptyMap(),
    /** Played games from this date on are settled automatically when their score appears in a matches file. */
    val autoSettleFrom: String = "",
    /** Hand-entered scores that differ from the matches file and still need your decision. */
    val conflicts: List<ScoreConflict> = emptyList(),

    /** The user's ticks and crosses, keyed by [PredictionRecord.id]. */
    val marks: Map<String, PredictionRecord> = emptyMap(),

    // Fixture detail
    val openFixtureId: Int? = null,
    val fixtureAnalysis: Analysis? = null,

    // Manual matchup
    val homeTeam: String? = null,
    val awayTeam: String? = null,
    val manualAnalysis: Analysis? = null,
    val manualError: String? = null,

    /** One-shot message for the snackbar. */
    val message: String? = null,
    /** True from the moment a matches file is imported (or cleared) until its results are settled and everything is refreshed. */
    val importBusy: Boolean = false,
    /** What the Data tab says about the last matches import: the step it is on, then a summary. */
    val matchesOp: MatchesOp? = null,
    /** The last "Check flags" result on the Data tab, and whether one is running. */
    val kryptoAudit: com.predictengines.app.data.KryptoAudit.Report? = null,
    val kryptoAuditBusy: Boolean = false
) {
    /** The full-screen loader shows while a league loads and while an import is still settling. */
    val showLoader: Boolean get() = isLoading || importBusy
}

/** The Data tab's note about a matches import: [text] while [working], then the [summary] (kept until the next import or restart). */
data class MatchesOp(val leagueId: String, val working: Boolean, val text: String = "", val summary: String = "")

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = LeagueRepository(application)
    private val disk = LeagueDiskCache(application)
    private val snapshot = com.predictengines.app.data.PicksSnapshot(application)
    private val backup = BackupManager(application)
    private val packUpdater = com.predictengines.app.data.PackUpdater(application, backup)
    private val extrasStore = ResultExtrasStore(application)
    private val listPicks = ListPicksStore(application)
    private val playersStore = PlayersStore(application)
    @Volatile private var savedPlayers = playersStore.load()
    private val settling = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var lastSettledCount = 0
    private val results = ResultsStore(application)
    private val betStore = com.predictengines.app.data.BetStore(application)
    private val linksStore = NameLinksStore(application)
    private val _state = MutableStateFlow(AppUiState())
    val state: StateFlow<AppUiState> = _state.asStateFlow()

    private var matches: List<Match> = emptyList()
    private var stats: List<StatRow> = emptyList()
    private var ledger: List<LedgerEntry> = emptyList()
    private var loadJob: Job? = null
    private var topJob: Job? = null

    // Everything a league needs, kept for the whole session so going back to a league is instant.
    // Any change to data (an import, a score, a stats edit, a name link) clears it, because stats and
    // name links are shared by every league. [cacheGen] stops a slow background load that started
    // before a change from putting its out-of-date result back.
    private val cache = java.util.concurrent.ConcurrentHashMap<String, LoadedData>()
    private val fileIdx = java.util.concurrent.ConcurrentHashMap<String, Pair<Any, Map<String, Match>>>()
    private val cacheGen = java.util.concurrent.atomic.AtomicInteger(0)
    private var topCache: List<TopPick>? = null
    private var handicapCache: List<TopPick> = emptyList()
    private var over15Cache: List<TopPick> = emptyList()
    private var lokiCache: List<TopPick> = emptyList()
    private var cornerCache: List<TopPick> = emptyList()
    private var h15Cache: List<TopPick> = emptyList()
    private var h25Cache: List<TopPick> = emptyList()
    private var o1Cache: List<TopPick> = emptyList()
    private var o2Cache: List<TopPick> = emptyList()
    private var tgCache: List<TopPick> = emptyList()
    private var tcCache: List<TopPick> = emptyList()
    private var ccCache: List<TopPick> = emptyList()
    private var korCache: List<TopPick> = emptyList()
    private var cdCache: List<TopPick> = emptyList()
    private var bpCache: List<TopPick> = emptyList()
    private var o25Cache: List<TopPick> = emptyList()
    private var ggCache: List<TopPick> = emptyList()
    private var wdCache: List<TopPick> = emptyList()
    private var u25Cache: List<TopPick> = emptyList()
    private var trendCands: List<Pair<String?, List<TopPick>>> = emptyList()
    private var cachedJob: Job? = null
    private var missingCache: Map<String, Int> = emptyMap()
    private var dateCheckCache: List<com.predictengines.app.data.DateCheck.Item> = emptyList()

    private fun dropMismatches(pred: (com.predictengines.app.data.DateCheck.Item) -> Boolean) {
        dateCheckCache = dateCheckCache.filterNot(pred)
        _state.update { it.copy(dateMismatches = it.dateMismatches.filterNot(pred)) }
    }

    /** Forgets the saved work of ONE league (the others stay), so only that league is worked out again. */
    /** "Check result": looks for each played game's score in its league's matches file (same name and 3-day matching as settling) and settles the ones found. */
    private fun checkResults(tops: List<TopPick>) = checkRefs(tops.map { com.predictengines.app.data.GameRef(it.leagueId, it.date, it.home, it.away) })

    private fun checkRefs(games: List<com.predictengines.app.data.GameRef>) {
        if (com.predictengines.app.BuildConfig.LITE || games.isEmpty()) return
        viewModelScope.launch {
            val notes = HashMap<String, String>()
            val settledLeagues = HashSet<String>()
            var found = 0
            withContext(Dispatchers.IO) {
                val settled = extrasStore.loadSettled().toMutableMap()
                val marks = _state.value.marks.toMutableMap()
                for ((lid, list) in games.groupBy { it.leagueId }) {
                    val league = _state.value.leagues.firstOrNull { it.id == lid } ?: continue
                    val data = cache[lid] ?: runCatching { computeLeague(league) }.getOrNull()
                    val matches = data?.matches ?: runCatching { repo.loadMatches(league) }.getOrDefault(emptyList())
                    val idx = com.predictengines.app.data.NearDates.index(matches)
                    for (tp in list.distinctBy { "${it.date}|${it.home}|${it.away}" }) {
                        val gk = "$lid|${tp.date}|${tp.home}|${tp.away}"
                        val m = idx[scoreKey(tp.date, tp.home, tp.away)]
                        if (m == null) {
                            val other = matches.firstOrNull { it.homeTeam == tp.home && it.awayTeam == tp.away }
                            notes[gk] = if (other != null) "The matches file has this game on ${other.date}. Use Date check to fix the date."
                            else "No result in the matches file yet. Check the team names, or add the score by hand."
                            continue
                        }
                        val key = fixtureKey(lid, tp.date, tp.home, tp.away)
                        val x = effectiveExtras(_state.value.extras[key], m)
                        val sig = settleSignature(m.homeGoals, m.awayGoals, x)
                        settleOne(league, tp.date, tp.home, tp.away, m.homeGoals, m.awayGoals, x, marks)
                        settled[key] = sig
                        notes[gk] = "Found ${m.homeGoals} - ${m.awayGoals}. Settled."
                        found++
                        settledLeagues += lid
                    }
                }
                if (found > 0) { results.save(marks.values); extrasStore.saveSettled(settled) }
                if (found > 0) _state.update { it.copy(marks = marks.toMap()) }
            }
            _state.update { it.copy(resultChecks = it.resultChecks + notes) }
            postMessage(if (found == 0) "No results found yet" else "Found and settled $found ${if (found == 1) "game" else "games"}")
            if (found > 0) {
                settledLeagues.forEach { cache.remove(it) }
                topCache = null
                val sel = _state.value.selected
                if (sel != null && sel.id in settledLeagues) reloadKeepingView(sel) else refreshTopPicks()
            }
        }
    }

    private fun invalidateLeague(id: String) {
        cacheGen.incrementAndGet()
        cache.remove(id)
        topCache = null
        topJob?.cancel()
    }

    private fun invalidateCache() {
        cacheGen.incrementAndGet()
        cache.clear()
        topCache = null
        topJob?.cancel()
    }

    private fun step(text: String) {
        _state.update { if (it.loadStep == text) it else it.copy(loadStep = text) }
    }

    /** Reads and scores one league (slow: parses files and predicts every fixture). Cached by [load]. */
    private fun computeLeague(league: League): LoadedData {
        val gen = cacheGen.get()
        step("${league.name} · checking saved work")
        // Same inputs as last time (nothing edited, app not updated)? Reuse what was worked out then.
        val fingerprint = repo.fingerprint(league) + "|k" + KeyPlayers.stamp(savedPlayers.players, league.id) + "|n" + KeyPlayers.newsStamp(savedPlayers.news, league.id)
        disk.load(league.id, fingerprint)?.let { saved ->
            if (gen == cacheGen.get()) cache[league.id] = saved
            return saved
        }
        step("${league.name} · reading the matches file")
        val m = repo.loadMatches(league)
        val teams = m.flatMap { listOf(it.homeTeam, it.awayTeam) }.distinct().sorted()
        step("${league.name} · reading stats and fixtures")
        val st = repo.loadStats()
        val led = repo.loadLedger()
        val items = buildFixtureItems(repo.loadFixtures(league), m, teams, st, league.id, led, league.name)
        val data = LoadedData(
            m, teams, items,
            repo.importInfo(league, DataKind.MATCHES),
            repo.importInfo(league, DataKind.FIXTURES),
            repo.hasBuiltInFixtures(league),
            st,
            repo.statsInfo(),
            repo.loadAddedResults(league),
            led
        )
        if (gen == cacheGen.get()) {
            cache[league.id] = data
            disk.save(league.id, fingerprint, data)
        }
        return data
    }

    init {
        com.predictengines.app.data.ListChoices.onFinish = { finishPicksEdit() }
        com.predictengines.app.data.ListChoices.onChoose = { source, tp, key -> chooseOption(source, tp, key) }
        viewModelScope.launch { kotlinx.coroutines.delay(60_000); autoBackupIfDue() }
        com.predictengines.app.data.ListChoices.onNotes = { id, notes -> setChoiceNotes(id, notes) }
        com.predictengines.app.data.ListChoices.onChooseCustom = { source, tp, key -> chooseCustom(source, tp, key) }
        loadCustomChoices()
        com.predictengines.app.data.FixtureOverview.fixtures = { l -> repo.loadFixtures(l) }
        com.predictengines.app.data.FixtureOverview.stamp = { l -> repo.fixtureStamp(l) }
        com.predictengines.app.data.SecondaryCheck.mainMatches = { l -> repo.loadMatchesMain(l) }
        com.predictengines.app.data.SecondaryCheck.onChanged = { id ->
            // only the league whose file changed is worked out again; the others keep their saved calculations
            viewModelScope.launch {
                invalidateLeague(id)
                val sel = _state.value.selected
                if (sel != null && sel.id == id) reloadKeepingView(sel) else refreshTopPicks()
            }
        }
        com.predictengines.app.data.NearDates.duplicateCount = { l -> repo.duplicateAddedResults(l).size }
        com.predictengines.app.data.NearDates.removeDuplicates = { l ->
            autoBackupIfDue(force = true)
            val n = repo.removeDuplicateAddedResults(l)
            if (n > 0) viewModelScope.launch { invalidateCache(); _state.value.selected?.let { reloadKeepingView(it) } }
            n
        }
        com.predictengines.app.data.FlexPlan.load = { k -> repo.secPref(k) }
        com.predictengines.app.data.FlexPlan.save = { k, v -> repo.setSecPref(k, v) }
        com.predictengines.app.data.FlexPlan.loadSaved()
        com.predictengines.app.data.SlipLayout.load = { k -> repo.secPref(k) }
        com.predictengines.app.data.SlipLayout.save = { k, v -> repo.setSecPref(k, v) }
        com.predictengines.app.data.SlipLayout.loadSaved()
        com.predictengines.app.ui.lite.PublishedTop.loadSaved()
        com.predictengines.app.data.SlipOdds.loadSaved()
        com.predictengines.app.data.SlipCodes.loadSaved()
        com.predictengines.app.data.PackStamp.loadSaved()
        com.predictengines.app.data.SlipSharing.loadSaved()
        com.predictengines.app.data.SlipSnapshots.loadSaved()
        com.predictengines.app.data.FixtureTimes.loadSaved()
        com.predictengines.app.data.FixtureTimes.onMoved = { league, old, new, h, a ->
            // a game moved to another date: its ticks, recorded list picks, settled flag, result details and chosen options follow it
            val oldKey = fixtureKey(league, old, h, a)
            val newKey = fixtureKey(league, new, h, a)
            val marks = results.load()
            val moving = marks.values.filter { it.leagueId == league && it.date == old && it.home == h && it.away == a }
            if (moving.isNotEmpty()) {
                val out = LinkedHashMap(marks)
                for (r in moving) { out.remove(r.id); val m = r.copy(date = new, id = PredictionRecord.idOf(league, new, h, a, r.source, r.key)); out[m.id] = m }
                results.save(out.values)
            }
            listPicks.rekey(league, old, new, h, a)
            val settled = extrasStore.loadSettled().toMutableMap()
            settled.remove(oldKey)?.let { settled[newKey] = it; extrasStore.saveSettled(settled) }
            val ex = extrasStore.loadExtras().toMutableMap()
            ex.remove(oldKey)?.let { ex[newKey] = it; extrasStore.saveExtras(ex) }
            repo.rekeyChoices(league, old, new, h, a)
            // slip arrangements (which slip a game sits on) follow the game to its new date
            run {
                val ok = "$league|$old|$h|$a"; val nk = "$league|$new|$h|$a"
                val lay = com.predictengines.app.data.SlipLayout.load("flex_layout").orEmpty()
                if (ok in lay) { com.predictengines.app.data.SlipLayout.save("flex_layout", lay.replace(ok, nk)); com.predictengines.app.data.SlipLayout.loadSaved() }
            }
            _state.update { it.copy(marks = results.load(), extras = extrasStore.loadExtras(), listEntries = listPicks.load().values.toList(), listChoices = repo.listChoices(), listChoiceNotes = repo.listChoiceNotes()) }
        }
        com.predictengines.app.data.FixtureTimes.selectedLeagueId = { _state.value.selected?.id }
        com.predictengines.app.data.FixtureTimes.moveWhole = { league, from, to, time ->
            val s = _state.value
            if (s.selected?.id == league) {
                val games = s.fixtures.filter { it.fixture.date == from }.map {
                    com.predictengines.app.data.FixtureTimes.Game(it.fixture.date, it.fixture.homeTeam, it.fixture.awayTeam, it.home ?: it.fixture.homeTeam, it.away ?: it.fixture.awayTeam, it.fixture.time)
                }
                com.predictengines.app.data.FixtureTimes.setMany(league, games, to, time, onlyUnknownTime = true)
            }
        }
        com.predictengines.app.data.FixtureTimes.onChanged = {
            // only the league whose dates changed is worked out again (it may not be the open one)
            val id = com.predictengines.app.data.FixtureTimes.lastLeague
            val sel = _state.value.selected
            if (sel != null && sel.id == id) reloadKeepingView(sel)
            else {
                invalidateLeague(id)
                refreshTopPicks()
            }
        }
        com.predictengines.app.data.ResultText.fileExtras = { league, date, h, a ->
            val d = cache[league]
            if (d == null) null else {
                val idx = fileIdx[league]?.takeIf { it.first === d.matches }?.second
                    ?: com.predictengines.app.data.NearDates.index(d.matches).also { fileIdx[league] = d.matches to it }
                idx[scoreKey(date, h, a)]?.extras
            }
        }
        com.predictengines.app.data.ListRefresh.check = { games -> checkResults(games) }
        com.predictengines.app.data.ListRefresh.checkRefs = { games -> checkRefs(games) }
        com.predictengines.app.data.DateCheck.fix = { items ->
            val todo = items.filter { it.kind == com.predictengines.app.data.DateCheck.DATE }
            if (todo.isNotEmpty() && !_state.value.dateCheckBusy) viewModelScope.launch {
                _state.update { it.copy(dateCheckBusy = true, dateCheckNote = "Fixing ${todo.size} ${if (todo.size == 1) "game" else "games"}…") }
                val changed = withContext(Dispatchers.IO) {
                    val ids = ArrayList<String>()
                    todo.groupBy { it.leagueId }.forEach { (lg, list) ->
                        try {
                            // no reload per league: they are all worked out together once, below
                            com.predictengines.app.data.FixtureTimes.setEach(lg, list.map {
                                Triple(com.predictengines.app.data.FixtureTimes.Game(it.shownDate, it.home, it.away, it.mHome, it.mAway, it.shownTime), it.fileDate, "")
                            }, notify = false)
                            ids += lg
                        } catch (e: Exception) { }
                    }
                    ids
                }
                if (changed.isNotEmpty()) {
                    changed.forEach { invalidateLeague(it) }
                    val sel = _state.value.selected
                    if (sel != null && sel.id in changed) reloadKeepingView(sel) else refreshTopPicks()
                }
                _state.update { it.copy(dateCheckBusy = false, dateCheckNote = "Fixed ${todo.size} ${if (todo.size == 1) "game" else "games"}: now using the matches file date. The list updates in a moment.") }
            }
        }
        com.predictengines.app.data.DateCheck.setTime = { item, time ->
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    try {
                        com.predictengines.app.data.FixtureTimes.setEach(item.leagueId, listOf(
                            Triple(com.predictengines.app.data.FixtureTimes.Game(item.shownDate, item.home, item.away, item.mHome, item.mAway, item.shownTime), item.shownDate, time)
                        ))
                    } catch (e: Exception) { }
                }
                dropMismatches { it.id == item.id }
            }
        }
        com.predictengines.app.data.DateCheck.drop = { item ->
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    try { com.predictengines.app.data.FixtureTimes.drop(item.leagueId, item.shownDate, item.home, item.away) } catch (e: Exception) { }
                }
                // the other copy is no longer a double
                dropMismatches { it.kind == com.predictengines.app.data.DateCheck.DOUBLE && it.leagueId == item.leagueId && it.home == item.home && it.away == item.away }
                postMessage("Copy removed")
            }
        }
        com.predictengines.app.data.DateCheck.scanNow = {
            if (!_state.value.dateCheckBusy) viewModelScope.launch {
                val started = System.currentTimeMillis()
                _state.update { it.copy(dateCheckBusy = true, dateCheckNote = "Scanning…") }
                val found = withContext(Dispatchers.Default) {
                    val post = repo.postponed()
                    val out = ArrayList<com.predictengines.app.data.DateCheck.Item>()
                    val all = _state.value.leagues
                    all.forEachIndexed { i, league ->
                        _state.update { it.copy(dateCheckNote = "Scanning ${league.name} (${i + 1} of ${all.size})…") }
                        val data = cache[league.id] ?: runCatching { computeLeague(league) }.getOrNull()
                        if (data != null) out += com.predictengines.app.data.DateCheck.scan(league, data.fixtures.filter { !it.isPostponed(league.id, post) }, data.matches, post)
                    }
                    out
                }
                // a quick scan would flash by unseen, so the bar stays a moment
                val left = 700L - (System.currentTimeMillis() - started)
                if (left > 0) kotlinx.coroutines.delay(left)
                dateCheckCache = found
                _state.update { it.copy(dateMismatches = found, dateCheckBusy = false, dateCheckNote = if (found.isEmpty()) "Scan done: no mismatches found." else "Scan done: ${found.size} ${if (found.size == 1) "game" else "games"} to look at.") }
            }
        }
        com.predictengines.app.data.FixtureTimes.onSaved = { n -> postMessage(if (n == 1) "Date and time saved" else "Date and time saved for $n games") }
        com.predictengines.app.data.ListRefresh.run = {
            // every league and every list worked out again from the files, so wrongly dated games are picked up
            _state.update { it.copy(listsRefreshing = true, loadStep = "Refreshing all weeks…") }
            invalidateCache()
            val sel = _state.value.selected
            if (sel != null) reloadKeepingView(sel) else refreshTopPicks()
        }
        com.predictengines.app.data.CustomLists.loadSaved()
        com.predictengines.app.data.CustomLists.onChange = { viewModelScope.launch(Dispatchers.IO) { recordCopies() } }
        com.predictengines.app.data.EarlyPack.load = { k -> repo.secPref(k) }
        com.predictengines.app.data.EarlyPack.save = { k, v -> repo.setSecPref(k, v) }
        com.predictengines.app.data.SecondaryCheck.linkNames = { a, b -> linkNames(a, b) }
        com.predictengines.app.data.SecondaryCheck.load = { k -> repo.secPref(k) }
        com.predictengines.app.data.SecondaryCheck.save = { k, v -> repo.setSecPref(k, v) }
        com.predictengines.app.data.KryptoTracker.scores = { id -> trackerScores(id) }
        com.predictengines.app.data.KryptoTracker.mute = { rule, team, on -> muteKryptoTeam(rule, team, on) }
        com.predictengines.app.data.KryptoTracker.leagueRule = { rule, league, on ->
            setKryptoMode("$rule@$league", if (on) com.predictengines.app.data.KryptoMode.FOLLOW else com.predictengines.app.data.KryptoMode.OFF)
        }
        wipeOldGoalLists()
        // Captain Planet re-reads the results whenever a pick is settled or ticked (after a short pause, so a burst counts once)
        viewModelScope.launch {
            _state.map { it.marks }.distinctUntilChanged().collectLatest {
                kotlinx.coroutines.delay(800)
                withContext(Dispatchers.Default) { checkCaptain() }
            }
        }
        val leagues = repo.leagues()
        // The user's name links must be in place before any file is read, so every file sees the same names.
        val links = linksStore.load()
        TeamMatcher.setUserLinks(links.map { it.a to it.b })
        _state.update { it.copy(players = savedPlayers.players, answeredReds = savedPlayers.answered, news = savedPlayers.news, leagues = leagues, kryptoModes = repo.kryptoModes(), liteListModes = repo.liteListModes(), listChoices = repo.listChoices(), listChoiceNotes = repo.listChoiceNotes(), kryptoConfig = repo.loadKryptoConfig(), lokiConfig = repo.loadLokiConfig(), hiddenLeagues = repo.hiddenLeagues(), duplicateLeagues = repo.duplicateLeagues(), marks = results.load(), nameLinks = links, extras = extrasStore.loadExtras(), autoSettleFrom = repo.autoSettleFrom(), listEntries = listPicks.load().values.toList(), cpBans = repo.captainBans(), cpConfig = repo.loadCaptainConfig(), postponed = repo.postponed(), bestOnly = repo.bestOnlyLists(), packAt = backup.packTime(), bets = betStore.load()) }
        // the last known counts show at once; they are refreshed straight away, without scoring anything
        _state.update { it.copy(missingByLeague = repo.loadMissingCounts().filterKeys { id -> leagues.any { l -> l.id == id } }) }
        val start = leagues.firstOrNull { it.id == repo.lastLeagueId() } ?: leagues.first()
        selectLeague(start.id)
        refreshMissing()
        // Show the last finished lists straight away; the fresh ones are worked out behind the scenes and replace them when ready
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) { snapshot.load() } ?: return@launch
            val mo = saved.more
            _state.update {
                if (!it.topPicksLoading) it else it.copy(
                    topPicks = saved.top, handicapPicks = saved.handicap, cornerPicks = saved.corners, trendPicks = saved.trend, listRates = saved.rates,
                    over15Picks = mo["o15"].orEmpty(), lokiPicks = mo["loki"].orEmpty(), h1u15Picks = mo["h15"].orEmpty(), h1u25Picks = mo["h25"].orEmpty(),
                    h1o05Picks = mo["o1"].orEmpty(), h2o05Picks = mo["o2"].orEmpty(), teamGoalPicks = mo["tg"].orEmpty(),
                    teamCornerPicks = mo["tc"].orEmpty(), totalCornerPicks = mo["u35"].orEmpty(), kornerPicks = mo["kor"].orEmpty(), cardPicks = mo["cds"].orEmpty(), bookingPicks = mo["bkp"].orEmpty(), over25Picks = mo["o25"].orEmpty(), ggPicks = mo["gg"].orEmpty(), winDrawPicks = mo["wd"].orEmpty(), under25Picks = mo["u25"].orEmpty(),
                    topPicksLoading = false
                )
            }
        }
    }

    // ---- league selection & loading --------------------------------------------------------

    fun selectLeague(id: String) {
        val league = _state.value.leagues.firstOrNull { it.id == id } ?: return
        repo.setLastLeague(league.id)
        _state.update {
            it.copy(
                selected = league,
                openFixtureId = null,
                fixtureAnalysis = null,
                manualAnalysis = null,
                manualError = null
            )
        }
        load(league, resetTeams = true)
    }

    private fun load(league: League, resetTeams: Boolean, fresh: Boolean = false, awaitSettle: Boolean = false): Job {
        loadJob?.cancel()
        if (fresh) invalidateLeague(league.id)
        val job = viewModelScope.launch {
            val cached = cache[league.id]
            if (cached == null) _state.update { it.copy(isLoading = true, loadStep = "") }
            val data = cached ?: withContext(Dispatchers.IO) {
                computeLeague(league)
            }
            val conflicts = withContext(Dispatchers.IO) { repo.scoreConflicts(league) }
            matches = data.matches
            stats = data.stats
            ledger = data.ledger
            val (usedMarkets, ignoredMarkets) = StatsEngine.marketSupport(data.stats)
            _state.update { s ->
                val keepHome = s.homeTeam?.takeIf { it in data.teams && !resetTeams }
                val keepAway = s.awayTeam?.takeIf { it in data.teams && !resetTeams }
                s.copy(
                    isLoading = false,
                    conflicts = conflicts,
                    teams = data.teams,
                    matchCount = data.matches.size,
                    matchesImport = data.matchesImport,
                    halfTimeCount = data.matches.count { m -> FirstHalfEngine.hasHalfTime(m) },
                    fixturesImport = data.fixturesImport,
                    builtInFixtures = data.builtInFixtures,
                    statsImport = data.statsImport,
                    statsRowCount = data.stats.size,
                    statsUsedMarkets = usedMarkets,
                    statsIgnoredMarkets = ignoredMarkets,
                    fixtures = data.fixtures,
                    scores = com.predictengines.app.data.NearDates.index(data.matches),
                    addedScoreKeys = data.added.map { m -> scoreKey(m.date, m.homeTeam, m.awayTeam) }.toSet(),
                    statsRows = data.stats,
                    homeTeam = keepHome ?: data.teams.getOrNull(0),
                    awayTeam = keepAway ?: data.teams.getOrNull(1),
                    openFixtureId = null,
                    fixtureAnalysis = null,
                    manualAnalysis = null,
                    statsTeams = data.stats.map { it.team }.distinct().sorted()
                )
            }
            refreshReds()
            refreshMissing(league)
            refreshTopPicks()
            val settle = autoSettleLoaded(league)
            if (awaitSettle) settle?.join()
        }
        loadJob = job
        return job
    }

    private fun matchesBefore(all: List<Match>, date: String): List<Match> =
        if (date.isBlank()) all else all.filter { it.date.isBlank() || it.date < date }

    private fun statsAsOf(
        leagueId: String, date: String, home: String, away: String, rows: List<StatRow>, led: List<LedgerEntry>
    ): List<StatRow> {
        if (led.isEmpty()) return rows
        val fx = fixtureKey(leagueId, date, home, away)
        val mine = led.filter { it.fx == fx }
        if (mine.isEmpty()) return rows
        val undone = StatsUpdater.apply(rows, mine.map { StatDelta(it.rowKey, it.dv, it.dg, it.tag) }, sign = -1)
        val byKey = undone.associateBy { StatsUpdater.rowKey(it) }
        return rows.map { byKey[StatsUpdater.rowKey(it)] ?: it }
    }

    /** Re-scores every league's fixtures in the background and keeps the 20 strongest picks. */
    @Volatile private var strongMap: Map<String, Set<String>> = emptyMap()

    /** Picks of a qualifying league of [list] stay in that list even past its limit. */
    private fun keepFor(list: String): (TopPick) -> Boolean {
        val s = strongMap[list].orEmpty()
        return { it.leagueId in s }
    }

    /**
     * A list shows only picks of its best leagues (80%+, at most 4 lost, the 90%+ ones alone when there are any), and the best
     * league's picks come first: each pick's strength gets a bonus that is larger for a better league, so every list, slip and
     * report that sorts by strength follows that order. While no league of the list qualifies yet, it keeps all its normal picks.
     */
    private fun gate(list: String, picks: List<TopPick>): List<TopPick> {
        val s = strongMap[list].orEmpty()
        // the Best mix is built from trend spots, not leagues, so it is left as it is
        if (s.isEmpty() || list == ListPicksStore.TRENDS) return picks
        val place = s.withIndex().associate { (i, id) -> id to i }
        return picks.filter { it.leagueId in place }.map {
            val bonus = (s.size - place.getValue(it.leagueId)) * 1000.0
            it.copy(pick = it.pick.copy(strength = it.pick.strength + bonus))
        }
    }

    private fun refreshTopPicks() {
        strongMap = com.predictengines.app.data.PerformanceReport.strongLeagues(_state.value.marks.values, _state.value.leagues.map { it.id }.toSet())
        topCache?.let { cached ->
            // Games that kicked off since the list was built drop out. The work runs off the main thread (the newest request wins),
            // so the screen never waits for it; the Trends part is reused unless the results, picks or settings changed.
            cachedJob?.cancel()
            cachedJob = viewModelScope.launch(Dispatchers.Default) {
                val lists = composeLists(cached, handicapCache, over15Cache)
                val loki = composeLoki(lokiCache)
                val corners = composeCorners(cornerCache)
                val h15 = composeFirstHalf(ListPicksStore.H1U15, h15Cache)
                val h25 = composeFirstHalf(ListPicksStore.H1U25, h25Cache)
                val o1 = composeFirstHalf(ListPicksStore.H1O05, o1Cache)
                val o2 = composeFirstHalf(ListPicksStore.H2O05, o2Cache)
                val tg = composeFirstHalf(ListPicksStore.TEAM13, tgCache)
                val tc = composeFirstHalf(ListPicksStore.TEAMC65, tcCache)
                val cc = composeFirstHalf(ListPicksStore.UNDER35, ccCache)
                val kor = composeFirstHalf(ListPicksStore.KORNERS, korCache)
                val cds = composeFirstHalf(ListPicksStore.CARDS, cdCache)
                val bkp = composeFirstHalf(ListPicksStore.BOOKINGS, bpCache)
                val o25c = composeFirstHalf(ListPicksStore.OVER25, o25Cache)
                val ggc = composeFirstHalf(ListPicksStore.GG, ggCache)
                val wdc = composeFirstHalf(ListPicksStore.WINDRAW, wdCache)
                val u25c = composeFirstHalf(ListPicksStore.UNDER25, u25Cache)
                val trends = buildTrends(trendCands)
                val cfg = repo.loadTrendConfig()
                val bans = repo.captainBans()
                val capCfg = repo.loadCaptainConfig()
                ensureActive()
                _state.update {
                    it.copy(
                        topPicks = lists.first, topPicksLoading = false, listsRefreshing = false, strongLeagues = strongMap,
                        handicapPicks = lists.second, over15Picks = lists.third,
                        lokiPicks = loki,
                        cornerPicks = corners,
                        h1u15Picks = h15, h1u25Picks = h25, h1o05Picks = o1, h2o05Picks = o2, teamGoalPicks = tg, teamCornerPicks = tc, totalCornerPicks = cc, kornerPicks = kor, cardPicks = cds, bookingPicks = bkp, over25Picks = o25c, ggPicks = ggc, winDrawPicks = wdc, under25Picks = u25c,
                        trendPicks = trends.shown, trendByList = trends.byList, listRates = trends.rates, trendStrong = trends.found.strong, trendCold = trends.found.cold,
                        trendConfig = cfg, trendBacktest = trends.backtest, cpBans = bans, cpConfig = capCfg,
                        missingByLeague = missingCache
                    )
                }
            }
            return
        }
        topJob?.cancel()
        topJob = viewModelScope.launch {
            _state.update { it.copy(topPicksLoading = true, loadStep = if (it.importBusy) it.loadStep else "") }
            val leagues = _state.value.leagues
            val gen = cacheGen.get()
            var held = Triple<List<TopPick>, List<TopPick>, List<TopPick>>(emptyList(), emptyList(), emptyList())
            var loki = emptyList<TopPick>()
            var corners = emptyList<TopPick>()
            var h15 = emptyList<TopPick>()
            var h25 = emptyList<TopPick>()
            var o1 = emptyList<TopPick>()
            var o2 = emptyList<TopPick>()
            var tgl = emptyList<TopPick>()
            var tcl = emptyList<TopPick>()
            var ccl = emptyList<TopPick>()
            var korl = emptyList<TopPick>()
            var cdl = emptyList<TopPick>()
            var bpl = emptyList<TopPick>()
            var o25l = emptyList<TopPick>()
            var ggl = emptyList<TopPick>()
            var wdl = emptyList<TopPick>()
            var u25l = emptyList<TopPick>()
            var trendAll = emptyList<Pair<String?, List<TopPick>>>()
            var capHeld = emptyList<TopPick>()
            val banned = repo.captainBans()
            var post = repo.postponed()
            val top = withContext(Dispatchers.Default) {
                val all = ArrayList<TopPick>()
                val hcp = ArrayList<TopPick>()
                val o15 = ArrayList<TopPick>()
                val lk = ArrayList<TopPick>()
                val cr = ArrayList<TopPick>()
                val u15 = ArrayList<TopPick>()
                val u25 = ArrayList<TopPick>()
                val po1 = ArrayList<TopPick>()
                val po2 = ArrayList<TopPick>()
                val ptg = ArrayList<TopPick>()
                val ptc = ArrayList<TopPick>()
                val pcc = ArrayList<TopPick>()
                val pkor = ArrayList<TopPick>()
                val pcd = ArrayList<TopPick>()
                val pbp = ArrayList<TopPick>()
                val po25 = ArrayList<TopPick>()
                val pgg = ArrayList<TopPick>()
                val pwd = ArrayList<TopPick>()
                val pu25 = ArrayList<TopPick>()
                val tr = ArrayList<TopPick>()
                val dropped = ArrayList<TopPick>()
                // picks of a market Captain Planet dropped are set aside (and still tracked), not listed
                fun keep(src: List<TopPick>): List<TopPick> {
                    dropped += src.filter { com.predictengines.app.data.CaptainPlanet.isBanned(it.pick.key, it.pick.group, banned, it.leagueId) }
                    return src.filter { !com.predictengines.app.data.CaptainPlanet.isBanned(it.pick.key, it.pick.group, banned, it.leagueId) }
                }
                val missing = HashMap<String, Int>()
                val dmAll = ArrayList<com.predictengines.app.data.DateCheck.Item>()
                for ((li, league) in leagues.withIndex()) {
                    try {
                        if (!_state.value.importBusy) step("Top picks · league ${li + 1} of ${leagues.size}")
                        // Uses (and fills) the same per-league cache, so the other leagues are ready before you open them.
                        val data = cache[league.id] ?: computeLeague(league)
                        if (data.fixtures.isEmpty()) continue
                        // a postponed game that now has a score is back to normal
                        val mine = post.filter { it.startsWith(league.id + "|") }
                        if (mine.isNotEmpty()) {
                            val known = com.predictengines.app.data.NearDates.keys(data.matches)
                            post = post - mine.filter { it.substringAfter('|') in known }.toSet()
                        }
                        val fxs = data.fixtures.filter { !it.isPostponed(league.id, post) }
                        // games of a team or league Captain Planet dropped: no picks, but their picks are still recorded as hidden so a recovery can be spotted
                        val heldFx = fxs.filter { com.predictengines.app.data.CaptainPlanet.gameBanned(banned, league.id, it.home.orEmpty(), it.away.orEmpty()) }
                        val live = if (heldFx.isEmpty()) fxs else fxs.filter { it !in heldFx }
                        if (heldFx.isNotEmpty()) dropped += TopPicksEngine.candidates(league, heldFx)
                        missing[league.id] = countMissing(fxs, data.matches)
                        if (!com.predictengines.app.BuildConfig.LITE) dmAll += com.predictengines.app.data.DateCheck.scan(league, fxs, data.matches, post)
                        if (data.matches.isEmpty()) continue
                        if (banned.isNotEmpty()) dropped += TopPicksEngine.candidates(league, live).filter { com.predictengines.app.data.CaptainPlanet.isBanned(it.pick.key, it.pick.group, banned, it.leagueId) }
                        all += TopPicksEngine.candidates(league, live, banned = banned)
                        hcp += keep(TopPicksEngine.handicapCandidates(league, live))
                        o15 += keep(TopPicksEngine.over15Candidates(league, live))
                        lk += keep(TopPicksEngine.lokiCandidates(league, live, data.matches))
                        u25 += keep(TopPicksEngine.firstHalfCandidates(league, live, FirstHalfEngine.KEY_U25))
                        ptg += keep(TopPicksEngine.teamGoalsCandidates(league, live))
                        pcc += keep(TopPicksEngine.under35Candidates(league, live))
                        po25 += keep(TopPicksEngine.over25Candidates(league, live))
                        pgg += keep(TopPicksEngine.ggCandidates(league, live))
                        pwd += keep(TopPicksEngine.winDrawCandidates(league, live))
                        pu25 += keep(TopPicksEngine.under25Candidates(league, live))
                        pkor += keep(TopPicksEngine.cornerLineCandidates(league, live, team = false))
                        pcd += keep(TopPicksEngine.cardLineCandidates(league, live, points = false))
                        pbp += keep(TopPicksEngine.cardLineCandidates(league, live, points = true))
                        tr += TopPicksEngine.trendCandidates(league, live).filter { !com.predictengines.app.data.CaptainPlanet.isBanned(it.pick.key, it.pick.group, banned, it.leagueId) }
                    } catch (e: Exception) {
                        // one unreadable league must not hide the others
                    }
                }
                missingCache = missing
                dateCheckCache = dmAll
                if (!_state.value.importBusy) step("Top picks · ranking and checking Kryptonites")
                val modes = repo.kryptoModes()
                val shown = Triple(TopPicksEngine.rank(gate(ListPicksStore.TOP, all), modes = modes, keep = keepFor(ListPicksStore.TOP)), TopPicksEngine.rank(gate(ListPicksStore.HANDICAP, hcp), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.HANDICAP)), TopPicksEngine.rank(gate(ListPicksStore.OVER15, o15), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.OVER15)))
                held = Triple(
                    TopPicksEngine.heldBack(all, shown.first), TopPicksEngine.heldBack(hcp, shown.second, FIRST_HALF_LIMIT), TopPicksEngine.heldBack(o15, shown.third, FIRST_HALF_LIMIT)
                )
                // Loki ignores the Kryptonite Hide / Push-down switches: it needs the flagged fixtures
                loki = TopPicksEngine.rank(gate(ListPicksStore.LOKI, lk), limit = FIRST_HALF_LIMIT, keep = keepFor(ListPicksStore.LOKI))
                corners = TopPicksEngine.rank(gate(ListPicksStore.CORNERS, cr), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.CORNERS))
                h15 = TopPicksEngine.rank(gate(ListPicksStore.H1U15, u15), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.H1U15))
                h25 = TopPicksEngine.rank(gate(ListPicksStore.H1U25, u25), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.H1U25))
                o1 = TopPicksEngine.rank(gate(ListPicksStore.H1O05, po1), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.H1O05))
                o2 = TopPicksEngine.rank(gate(ListPicksStore.H2O05, po2), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.H2O05))
                tgl = TopPicksEngine.rank(gate(ListPicksStore.TEAM13, ptg), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.TEAM13))
                tcl = TopPicksEngine.rank(gate(ListPicksStore.TEAMC65, ptc), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.TEAMC65))
                ccl = TopPicksEngine.rank(gate(ListPicksStore.UNDER35, pcc), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.UNDER35))
                korl = TopPicksEngine.rank(gate(ListPicksStore.KORNERS, applyChoices(ListPicksStore.KORNERS, pkor)), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.KORNERS))
                cdl = TopPicksEngine.rank(gate(ListPicksStore.CARDS, applyChoices(ListPicksStore.CARDS, pcd)), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.CARDS))
                ggl = TopPicksEngine.rank(gate(ListPicksStore.GG, pgg), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.GG))
                wdl = TopPicksEngine.rank(gate(ListPicksStore.WINDRAW, pwd), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.WINDRAW))
                o25l = TopPicksEngine.rank(gate(ListPicksStore.OVER25, po25), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.OVER25))
                u25l = TopPicksEngine.rank(gate(ListPicksStore.UNDER25, pu25), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.UNDER25))
                bpl = TopPicksEngine.rank(gate(ListPicksStore.BOOKINGS, applyChoices(ListPicksStore.BOOKINGS, pbp)), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.BOOKINGS))
                capHeld = dropped.distinctBy { "${it.leagueId}|${it.date}|${it.home}|${it.away}|${it.pick.key}" }
                trendAll = listOf("Top 20" to all, "Handicap" to hcp, "Over 1.5" to o15, "Loki" to lk, "Corners" to cr, ListPicksStore.H1U15 to u15, ListPicksStore.H1U25 to u25, ListPicksStore.H1O05 to po1, ListPicksStore.H2O05 to po2, ListPicksStore.TEAM13 to ptg, ListPicksStore.TEAMC65 to ptc, ListPicksStore.UNDER35 to pcc, ListPicksStore.OVER25 to po25, ListPicksStore.GG to pgg, ListPicksStore.UNDER25 to pu25, null to tr).map { (n, l) -> n to gate(n ?: ListPicksStore.TOP, l) }
                shown
            }
            val trends = withContext(Dispatchers.IO) {
                trendCands = trendAll
                // built once: the same result is written down and shown below
                buildTrends(trendAll).also { recordListPicks(top.first, top.second, top.third, held, loki, corners, it.ranked, capHeld, h15, h25, o1, o2, tgl, tcl, ccl, korl, cdl, bpl, replacedByChoice.toList(), o25 = o25l, u25 = u25l, gg = ggl, wd = wdl) }
            }
            if (gen == cacheGen.get()) {
                topCache = top.first; handicapCache = top.second; over15Cache = top.third; lokiCache = loki; cornerCache = corners; h15Cache = h15; h25Cache = h25; o1Cache = o1; o2Cache = o2; tgCache = tgl; tcCache = tcl; ccCache = ccl; korCache = korl; cdCache = cdl; bpCache = bpl; o25Cache = o25l; u25Cache = u25l; ggCache = ggl; wdCache = wdl
            }
            if (post != _state.value.postponed) { repo.savePostponed(post); _state.update { it.copy(postponed = post) } }
            val lists = withContext(Dispatchers.IO) { composeLists(top.first, top.second, top.third) }
            val lokiShown = withContext(Dispatchers.IO) { composeLoki(loki) }
            val cornersShown = withContext(Dispatchers.IO) { composeCorners(corners) }
            val h15Shown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.H1U15, h15) }
            val h25Shown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.H1U25, h25) }
            val o1Shown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.H1O05, o1) }
            val o2Shown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.H2O05, o2) }
            val tgShown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.TEAM13, tgl) }
            val tcShown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.TEAMC65, tcl) }
            val ccShown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.UNDER35, ccl) }
            val korShown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.KORNERS, korl) }
            val cdShown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.CARDS, cdl) }
            val bpShown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.BOOKINGS, bpl) }
            val ggShown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.GG, ggl) }
            val wdShown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.WINDRAW, wdl) }
            val o25Shown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.OVER25, o25l) }
            val u25Shown = withContext(Dispatchers.IO) { composeFirstHalf(ListPicksStore.UNDER25, u25l) }
            _state.update {
                it.copy(
                    strongLeagues = strongMap,
                    topPicks = lists.first, handicapPicks = lists.second, over15Picks = lists.third, lokiPicks = lokiShown, cornerPicks = cornersShown, h1u15Picks = h15Shown, h1u25Picks = h25Shown, h1o05Picks = o1Shown, h2o05Picks = o2Shown, teamGoalPicks = tgShown, teamCornerPicks = tcShown, totalCornerPicks = ccShown, kornerPicks = korShown, cardPicks = cdShown, bookingPicks = bpShown, over25Picks = o25Shown, ggPicks = ggShown, winDrawPicks = wdShown, under25Picks = u25Shown,
                    trendPicks = trends.shown, trendByList = trends.byList, listRates = trends.rates, trendStrong = trends.found.strong, trendCold = trends.found.cold,
                    trendConfig = repo.loadTrendConfig(), trendBacktest = trends.backtest, cpBans = repo.captainBans(), cpConfig = repo.loadCaptainConfig(),
                    missingByLeague = missingCache, dateMismatches = dateCheckCache, topPicksLoading = false, listsRefreshing = false
                )
            }
            withContext(Dispatchers.IO) {
                snapshot.save(
                    lists.first, lists.second, cornersShown, trends.shown, trends.rates,
                    mapOf("o15" to lists.third, "loki" to lokiShown, "h15" to h15Shown, "h25" to h25Shown, "o1" to o1Shown, "o2" to o2Shown, "tg" to tgShown, "tc" to tcShown, "u35" to ccShown, "kor" to korShown, "cds" to cdShown, "bkp" to bpShown, "o25" to o25Shown, "gg" to ggShown, "wd" to wdShown, "u25" to u25Shown)
                )
            }
            withContext(Dispatchers.Default) { checkCaptain() }
        }
    }

    /**
     * The weekly lists as shown: the ranked upcoming picks, plus the picks whose games have since been played, which
     * stay in their week (taken from what was written down when the list was built). Each week holds at most the
     * list's usual 20 upcoming-plus-played picks.
     */
    private fun composeLists(top: List<TopPick>, hcp: List<TopPick>, o15: List<TopPick>): Triple<List<TopPick>, List<TopPick>, List<TopPick>> {
        fun merge(source: String, upcoming: List<TopPick>) = mergePlayed(source, upcoming, perGame = true)
        return Triple(
            merge(ListPicksStore.TOP, top), mergePlayed(ListPicksStore.HANDICAP, hcp, perGame = true, limit = FIRST_HALF_LIMIT), mergePlayed(ListPicksStore.OVER15, o15, perGame = true, limit = FIRST_HALF_LIMIT)
        )
    }

    /** The Loki list as shown: a game can have several Loki picks, so played ones are kept per pick, not per game. */
    private fun composeLoki(loki: List<TopPick>): List<TopPick> = mergePlayed(ListPicksStore.LOKI, loki, perGame = false, limit = FIRST_HALF_LIMIT)

    /**
     * Trend picks: the strong league-and-market spots in your settled picks (from the weekly lists), and the upcoming picks
     * that fall in one. Returns the spots, the ranked upcoming picks (what gets written down) and the list as shown.
     */
    private class TrendBundle(
        val found: com.predictengines.app.data.Trends.Found, val ranked: List<TopPick>, val shown: List<TopPick>,
        val backtest: com.predictengines.app.data.Trends.Backtest,
        val byList: Map<String, List<TopPick>> = emptyMap(),
        val rates: Map<String, Map<String, com.predictengines.app.data.PerformanceReport.Tally>> = emptyMap()
    )

    /** What the Trends tab needs that only changes when the results, the picks, the settings or the candidates change. */
    private class TrendCore(
        val found: com.predictengines.app.data.Trends.Found, val ranked: List<TopPick>,
        val backtest: com.predictengines.app.data.Trends.Backtest, val byList: Map<String, List<TopPick>>,
        val rates: Map<String, Map<String, com.predictengines.app.data.PerformanceReport.Tally>> = emptyMap()
    )

    private class TrendKey(
        val marks: Any, val entries: Any, val cands: Any, val cfg: com.predictengines.app.data.Trends.Config,
        val visible: Set<String>, val modes: Map<String, com.predictengines.app.data.KryptoMode>
    ) {
        fun same(o: TrendKey) = marks === o.marks && entries === o.entries && cands === o.cands && cfg == o.cfg && visible == o.visible && modes == o.modes
    }

    @Volatile private var trendMemo: Pair<TrendKey, TrendCore>? = null

    private fun buildTrends(cands: List<Pair<String?, List<TopPick>>>): TrendBundle {
        val visible = _state.value.leagues.map { it.id }.toSet()
        val cfg = repo.loadTrendConfig()
        val marksMap = _state.value.marks
        val entries = _state.value.listEntries
        val modes = repo.kryptoModes()
        val key = TrendKey(marksMap, entries, cands, cfg, visible, modes)
        // the heavy part (Report rows for every list, the picks of every group, the backtest) is kept until something it reads changes
        val core = trendMemo?.takeIf { it.first.same(key) }?.second
            ?: computeTrend(cands, cfg, visible, marksMap.values, entries, modes).also { trendMemo = key to it }
        val found = core.found
        // the list shows played Trend picks too (kept in their week); they follow the same confidence gate as the new picks
        val bandNames = found.strong.filter { it.scope == "band" }.map { it.name }.toSet()
        val gated = cfg.bandGate && bandNames.isNotEmpty()
        val shown = mergePlayed(ListPicksStore.TRENDS, core.ranked, perGame = false, limit = FIRST_HALF_LIMIT).filter { tp ->
            !gated || tp.pick.averageConfidence.let { c -> !c.isNaN() && com.predictengines.app.data.PerformanceReport.confidenceBand(c) in bandNames }
        }
        return TrendBundle(found, core.ranked, shown, core.backtest, core.byList, core.rates)
    }

    private fun computeTrend(
        cands: List<Pair<String?, List<TopPick>>>, cfg: com.predictengines.app.data.Trends.Config, visible: Set<String>,
        marks: Collection<com.predictengines.app.data.PredictionRecord>, listEntries: List<ListPicksStore.Entry>,
        modes: Map<String, com.predictengines.app.data.KryptoMode>
    ): TrendCore {
        // the Report's own all-leagues rows (strong markets, strong confidence bands), built the way the Data screen builds them
        val hide = com.predictengines.app.data.PerformanceReport.HIDDEN_SUFFIX
        val meta = HashMap<String, com.predictengines.app.data.PerformanceReport.PickMeta>()
        listEntries.forEach { e ->
            val conf = if (e.backers.isEmpty()) null else e.backers.map { b -> b.second }.average()
            meta[e.id] = com.predictengines.app.data.PerformanceReport.PickMeta(
                e.krypto, conf, e.backers.size, e.modelCount, e.source.endsWith(hide),
                if (e.source == "Loki") e.backers.map { b -> b.first } else emptyList()
            )
        }
        val records = marks.map { if (it.source.endsWith(hide)) it.copy(source = it.source.removeSuffix(hide)) else it }
        val reports = com.predictengines.app.data.PerformanceReport.build(
            records, meta, visible, cfg.window, java.time.LocalDate.now(),
            com.predictengines.app.data.PerformanceReport.LISTS.filter { it != com.predictengines.app.data.Trends.SOURCE } + com.predictengines.app.data.PerformanceReport.ALL_LISTS
        )
        val found = com.predictengines.app.data.Trends.spots(marks, visible, cfg, java.time.LocalDate.now(), reports)
        val ranked = TopPicksEngine.rank(com.predictengines.app.data.Trends.pick(cands, found, cfg), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(ListPicksStore.TRENDS))
        // one group per list: each judged only against that list's own Report rows (the consensus pool counts as Top 20)
        val byList = ListPicksStore.GROUPS.associateWith { name ->
            val own = cands.filter { it.first == name || (name == "Top 20" && it.first == null) }
            TopPicksEngine.rank(com.predictengines.app.data.Trends.pick(own, found, cfg), limit = FIRST_HALF_LIMIT, modes = modes, keep = keepFor(name))
        }.filterValues { it.isNotEmpty() }
        val rates = reports.associate { r -> r.source to r.markets.flatMap { it.keys }.associate { row -> row.name to row.tally } }
        return TrendCore(found, ranked, com.predictengines.app.data.Trends.backtest(marks, visible, cfg), byList, rates)
    }

    /** The Corners list as shown: one pick per game, played ones kept in their week. */
    private fun composeCorners(corners: List<TopPick>): List<TopPick> = mergePlayed(ListPicksStore.CORNERS, corners, perGame = true, limit = FIRST_HALF_LIMIT)

    /** Every list except Top 20 shows all its picks (up to this many a week), not just the best 20. */
    private val FIRST_HALF_LIMIT = 200

    private fun composeFirstHalf(source: String, picks: List<TopPick>): List<TopPick> = mergePlayed(source, picks, perGame = true, limit = FIRST_HALF_LIMIT)

    private fun mergePlayed(source: String, upcoming: List<TopPick>, perGame: Boolean, limit: Int = TopPicksEngine.DEFAULT_LIMIT): List<TopPick> {
        val visible = _state.value.leagues.map { it.id }.toSet()
        val postponedNow = _state.value.postponed
        // a recorded pick keeps the time it had when it was recorded; the fixture's present time (after you fixed it) wins
        val nowTimes = HashMap<String, String>()
        for ((id, d) in cache) for (f in d.fixtures) { val h = f.home; val a = f.away; if (h != null && a != null) nowTimes["$id|${f.fixture.date}|$h|$a"] = f.fixture.time }
        val played = listPicks.load().values.map { e ->
            val t = nowTimes["${e.leagueId}|${e.date}|${e.home}|${e.away}"]
            if (t != null && t != e.time) e.copy(time = t) else e
        }.filter {
            // a game whose date or time you corrected keeps its place in the list even though it is no longer played: it shows as a normal pick again
            val back = !DateUtils.isPlayed(it.date, it.time) &&
                com.predictengines.app.data.FixtureTimes.isEdited(it.leagueId, it.date, it.homeDisplay.ifBlank { it.home }, it.awayDisplay.ifBlank { it.away }) &&
                upcoming.none { u -> u.leagueId == it.leagueId && u.date == it.date && u.home == it.home && u.away == it.away }
            it.leagueId in visible && (DateUtils.isPlayed(it.date, it.time) || back) && fixtureKey(it.leagueId, it.date, it.home, it.away) !in postponedNow
        }
        // one pick per game: the one that first made the list
        val past = played.filter { it.source == source }
                .distinctBy { if (perGame) "${it.leagueId}|${it.date}|${it.home}|${it.away}" else it.id }.map { e ->
                TopPick(
                    leagueId = e.leagueId, leagueName = e.leagueName, date = e.date, time = e.time,
                    homeDisplay = e.homeDisplay.ifBlank { e.home }, awayDisplay = e.awayDisplay.ifBlank { e.away },
                    home = e.home, away = e.away,
                    pick = ConsensusPick(
                        key = e.key, label = e.label, group = e.group,
                        backers = e.backers.map { (m, c) -> ConsensusVote(m, c) },
                        against = emptyList(), abstain = emptyList(), modelCount = e.modelCount, strength = e.strength
                    )
                )
            }
        val live = gate(source, upcoming.filter { !DateUtils.isPlayed(it.date, it.time) })
        return TopPicksEngine.withPlayed(live, past, limit = limit, modes = if (source == ListPicksStore.LOKI) emptyMap() else _state.value.kryptoModes, keep = keepFor(source))
    }

    /**
     * Counts, for each league (or just [only]), the played games that have no result yet, from the fixtures and results
     * files alone (no predictions), all leagues at the same time. The counts are kept for the next start.
     */
    private fun refreshMissing(only: League? = null) {
        val leagues = if (only != null) listOf(only) else _state.value.leagues
        if (leagues.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(missingChecking = it.missingChecking + leagues.map { l -> l.id }) }
            val counts = withContext(Dispatchers.IO) {
                leagues.map { l -> async { l.id to runCatching { countMissingFor(l) }.getOrDefault(0) } }.awaitAll().toMap()
            }
            _state.update { it.copy(missingByLeague = it.missingByLeague + counts, missingChecking = it.missingChecking - counts.keys) }
            withContext(Dispatchers.IO) { repo.saveMissingCounts(_state.value.missingByLeague) }
        }
    }

    private fun countMissingFor(league: League): Int {
        val fixtures = repo.loadFixtures(league)
        if (fixtures.isEmpty()) return 0
        val played = repo.loadMatches(league)
        if (played.isEmpty()) return 0
        val teams = played.flatMap { listOf(it.homeTeam, it.awayTeam) }.distinct().sorted()
        val known = com.predictengines.app.data.NearDates.keys(played)
        val now = java.time.LocalDateTime.now()
        val postponedNow = _state.value.postponed
        return fixtures.count { f ->
            val h = TeamMatcher.resolve(f.homeTeam, teams)
            val a = TeamMatcher.resolve(f.awayTeam, teams)
            h != null && a != null && f.date.isNotBlank() && DateUtils.isPlayed(f.date, f.time, now) &&
                scoreKey(f.date, h, a) !in known && fixtureKey(league.id, f.date, h, a) !in postponedNow
        }
    }

    /** Played games of a league that have no score in the matches file or among your entries. */
    private fun countMissing(fixtures: List<FixtureItem>, matches: List<Match>): Int {
        val now = java.time.LocalDateTime.now()
        val known = com.predictengines.app.data.NearDates.keys(matches)
        return fixtures.count { fx ->
            val h = fx.home; val a = fx.away
            h != null && a != null && fx.fixture.date.isNotBlank() &&
                DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now) &&
                scoreKey(fx.fixture.date, h, a) !in known
        }
    }

    /** Writes down the picks on the three weekly lists, so they can be settled and reported after their games. */
    /** Writes down the picks of the copies (changed markets) while their games are still to be played, so they are judged like any list. */
    private fun recordCopies() {
        if (com.predictengines.app.BuildConfig.LITE) return
        val st = _state.value
        val out = ArrayList<ListPicksStore.Entry>()
        for (c in com.predictengines.app.data.CustomLists.copies.values) {
            val src = com.predictengines.app.data.CustomLists.sourceOf(c.id)
            for (tp in com.predictengines.app.data.CustomLists.picksOf(st, c)) {
                if (DateUtils.isPlayed(tp.date, tp.time)) continue
                out += ListPicksStore.Entry(
                    src, tp.leagueId, tp.leagueName, tp.date, tp.home, tp.away, tp.pick.key, tp.pick.label, tp.pick.group, tp.time,
                    tp.homeDisplay, tp.awayDisplay, tp.pick.strength, tp.pick.backers.map { it.model to it.confidence }, tp.pick.modelCount
                )
            }
        }
        if (out.isNotEmpty() && listPicks.add(out)) _state.update { it.copy(listEntries = listPicks.load().values.toList()) }
    }

    private fun recordListPicks(
        top: List<TopPick>, hcp: List<TopPick>, o15: List<TopPick>,
        held: Triple<List<TopPick>, List<TopPick>, List<TopPick>> = Triple(emptyList(), emptyList(), emptyList()),
        loki: List<TopPick> = emptyList(),
        corners: List<TopPick> = emptyList(),
        trends: List<TopPick> = emptyList(),
        captain: List<TopPick> = emptyList(),
        h15: List<TopPick> = emptyList(),
        h25: List<TopPick> = emptyList(),
        o1: List<TopPick> = emptyList(),
        o2: List<TopPick> = emptyList(),
        tg: List<TopPick> = emptyList(),
        tc: List<TopPick> = emptyList(),
        cc: List<TopPick> = emptyList(),
        kor: List<TopPick> = emptyList(),
        cds: List<TopPick> = emptyList(),
        bkp: List<TopPick> = emptyList(),
        replaced: List<Pair<String, List<TopPick>>> = emptyList(),
        o25: List<TopPick> = emptyList(),
        u25: List<TopPick> = emptyList(),
        gg: List<TopPick> = emptyList(),
        wd: List<TopPick> = emptyList()
    ) {
        fun entries(source: String, list: List<TopPick>) = list.map { tp ->
            ListPicksStore.Entry(
                source, tp.leagueId, tp.leagueName, tp.date, tp.home, tp.away,
                tp.pick.key, tp.pick.label, tp.pick.group, tp.time,
                tp.homeDisplay, tp.awayDisplay, tp.pick.strength,
                tp.pick.backers.map { it.model to it.confidence }, tp.pick.modelCount,
                com.predictengines.app.data.Kryptonites.relevant(tp.flags, tp.pick.group).map { f -> f.ruleId }.distinct(),
                com.predictengines.app.data.Kryptonites.relevant(tp.flags, tp.pick.group).map { f -> "${f.ruleId}|${f.team}" }.distinct()
            )
        }
        val hide = PerformanceReport.HIDDEN_SUFFIX
        if (!com.predictengines.app.BuildConfig.LITE) listPicks.add(
            entries(ListPicksStore.TOP, top) + entries(ListPicksStore.HANDICAP, hcp) + entries(ListPicksStore.OVER15, o15) +
                entries(ListPicksStore.TOP + hide, held.first) + entries(ListPicksStore.HANDICAP + hide, held.second) +
                entries(ListPicksStore.OVER15 + hide, held.third) + entries(ListPicksStore.LOKI, loki) + entries(ListPicksStore.CORNERS, corners) + entries(ListPicksStore.H1U15, h15) + entries(ListPicksStore.H1U25, h25) + entries(ListPicksStore.H1O05, o1) + entries(ListPicksStore.H2O05, o2) + entries(ListPicksStore.TEAM13, tg) + entries(ListPicksStore.TEAMC65, tc) + entries(ListPicksStore.UNDER35, cc) + entries(ListPicksStore.OVER25, o25) + entries(ListPicksStore.GG, gg) + entries(ListPicksStore.WINDRAW, wd) + entries(ListPicksStore.UNDER25, u25) + entries(ListPicksStore.KORNERS, kor) + replaced.flatMap { (src, l) -> entries(src, l) } + entries(ListPicksStore.CARDS, cds) + entries(ListPicksStore.BOOKINGS, bkp) + entries(ListPicksStore.TRENDS, trends) + entries(ListPicksStore.GOALSMIX, com.predictengines.app.data.GoalsMix.merge(o15, o25, u25)) +
                entries(com.predictengines.app.data.CaptainPlanet.HIDDEN_SOURCE, captain)
        )
        recordCopies()
        _state.update { it.copy(listEntries = listPicks.load().values.toList(), cpBans = repo.captainBans(), cpConfig = repo.loadCaptainConfig()) }
    }

    /** Opens a Top-picks entry: switches to its league if needed, then opens that fixture's analysis. */
    private var openPickJob: Job? = null

    /** [onFail] runs if the game can't be opened, so the screen doesn't wait for it forever. */
    fun openTopPick(pick: TopPick, onFail: () -> Unit = {}) {
        openPickJob?.cancel()
        openPickJob = viewModelScope.launch {
            val current = _state.value.selected
            if (current?.id != pick.leagueId) {
                val league = _state.value.leagues.firstOrNull { it.id == pick.leagueId } ?: run { onFail(); return@launch }
                repo.setLastLeague(league.id)
                _state.update { it.copy(selected = league, openFixtureId = null, fixtureAnalysis = null, manualAnalysis = null, manualError = null) }
                load(league, resetTeams = true).join()
            }
            val item = _state.value.fixtures.firstOrNull {
                it.fixture.date == pick.date && it.home == pick.home && it.away == pick.away
            } ?: run { onFail(); return@launch }
            openFixture(item.id)
        }
    }

    private fun buildFixtureItems(
        fixtures: List<Fixture>,
        matches: List<Match>,
        teams: List<String>,
        statRows: List<StatRow>,
        leagueId: String = "",
        led: List<LedgerEntry> = emptyList(),
        leagueName: String = ""
    ): List<FixtureItem> {
        val sorted = fixtures.sortedBy { DateUtils.sortKey(it.date, it.time) }
        return sorted.mapIndexed { index, f ->
            if (leagueName.isNotEmpty() && index % 4 == 0) step("$leagueName · scoring fixture ${index + 1} of ${sorted.size}")
            val home = TeamMatcher.resolve(f.homeTeam, teams)
            val away = TeamMatcher.resolve(f.awayTeam, teams)
            val summary = if (home != null && away != null && home != away) {
                // A fixture is always predicted from what was known BEFORE it: earlier games only, and the
                // stats without the changes this very game made to them (once its score is in).
                val before = matchesBefore(matches, f.date)
                val st = statsAsOf(leagueId, f.date, home, away, statRows, led)
                val brymo = BrymoEngine.predict(home, away, before)
                val poisson = PoissonEngine.predict(home, away, before)
                val stats = StatsEngine.predict(home, away, st)
                val consensus = ConsensusEngine.compute(home, away, brymo, poisson, stats)
                val gl = BrymoEngine.goalLine(home, away, before)
                fun glVote(k: String) = gl?.takeIf { it.first == k }?.let { listOf(com.predictengines.app.data.ConsensusVote("Brymo", it.second)) }.orEmpty()
                // first-half goals chances (from the matches file's HTHG/HTAG) for their own two lists; none without half-time data
                val h1 = FirstHalfEngine.predict(home, away, before)
                val tg = BrymoEngine.teamGoals(home, away, before)
                val wd = BrymoEngine.winOrDraw(home, away, before)
                FixtureSummary(
                    consensus,
                    ConsensusEngine.handicapPick(home, away, brymo),
                    glVote("O1.5"),
                    Kryptonites.forFixture(
                        home, away, before, f.time, f.date, consensus,
                        savedPlayers.players.filter { it.leagueId == leagueId },
                        savedPlayers.news.filter { it.leagueId == leagueId }
                    ),
                    ConsensusEngine.cornerBest(home, away, poisson, stats),
                    h1?.u15?.takeIf { it >= FirstHalfEngine.BAR_U15 },
                    FirstHalfEngine.brymoU25(home, away, before),
                    h1?.o05h1?.takeIf { it >= FirstHalfEngine.BAR_O05 },
                    h1?.o05h2?.takeIf { it >= FirstHalfEngine.BAR_2H_O05 },
                    tg?.first, tg?.second,
                    ConsensusEngine.cornerOver(home, away, poisson, stats),
                    com.predictengines.app.engine.KornersEngine.best(home, away, before),
                    glVote("U3.5"),
                    com.predictengines.app.engine.KornersEngine.trendList(home, away, before),
                    com.predictengines.app.engine.CardsEngine.best(com.predictengines.app.engine.CardsEngine.Mode.CARDS, home, away, before),
                    com.predictengines.app.engine.CardsEngine.trendList(com.predictengines.app.engine.CardsEngine.Mode.CARDS, home, away, before),
                    com.predictengines.app.engine.CardsEngine.best(com.predictengines.app.engine.CardsEngine.Mode.POINTS, home, away, before),
                    com.predictengines.app.engine.CardsEngine.trendList(com.predictengines.app.engine.CardsEngine.Mode.POINTS, home, away, before),
                    over25 = glVote("O2.5"), under25 = glVote("U2.5"),
                    gg = BrymoEngine.gg(home, away, before)?.let { listOf(com.predictengines.app.data.ConsensusVote("Brymo", it)) }.orEmpty(),
                    wdKey = wd?.first, wdPct = wd?.second
                )
            } else null
            FixtureItem(index, f, home, away, summary)
        }
    }

    // ---- importing -------------------------------------------------------------------------

    private fun scoreMap(ms: List<Match>) = ms.associate { "${it.date}|${it.homeTeam}|${it.awayTeam}" to (it.homeGoals to it.awayGoals) }

    /** New, changed and removed games between two sets of results (keyed by date and teams). */
    private fun compareResults(before: List<Match>, after: List<Match>): Triple<Int, Int, Int> {
        val b = scoreMap(before); val a = scoreMap(after)
        val added = a.keys.count { it !in b }
        val changed = a.count { (k, v) -> b[k] != null && b[k] != v }
        val removed = b.keys.count { it !in a }
        return Triple(added, changed, removed)
    }

    private fun setOp(league: League, text: String) {
        _state.update { it.copy(importBusy = true, loadStep = text, matchesOp = MatchesOp(league.id, true, text)) }
    }

    /** Recounts the selected league's Kryptonite flags from the matches file as it is now, and compares them with what is shown. */
    fun checkKryptonites() {
        val league = _state.value.selected ?: return
        viewModelScope.launch {
            _state.update { it.copy(kryptoAuditBusy = true) }
            val report = withContext(Dispatchers.IO) {
                runCatching {
                    val all = repo.loadMatches(league)
                    val teams = all.flatMap { listOf(it.homeTeam, it.awayTeam) }.distinct().sorted()
                    val shown = _state.value.fixtures
                    val now = java.time.LocalDateTime.now()
                    val refs = repo.loadFixtures(league).filter { !DateUtils.isPlayed(it.date, it.time, now) }.map { f ->
                        val h = TeamMatcher.resolve(f.homeTeam, teams)
                        val a = TeamMatcher.resolve(f.awayTeam, teams)
                        val ok = h != null && a != null && h != a
                        val stored = shown.firstOrNull {
                            it.fixture.date == f.date && it.fixture.homeTeam == f.homeTeam && it.fixture.awayTeam == f.awayTeam
                        }?.summary?.flags
                        com.predictengines.app.data.KryptoAudit.FixtureRef(f.date, f.homeTeam, f.awayTeam, if (ok) h else null, if (ok) a else null, stored)
                    }
                    com.predictengines.app.data.KryptoAudit.check(
                        league.id, league.name, refs, all,
                        savedPlayers.players.filter { it.leagueId == league.id },
                        savedPlayers.news.filter { it.leagueId == league.id }
                    )
                }.getOrNull()
            }
            _state.update {
                it.copy(
                    kryptoAudit = report, kryptoAuditBusy = false,
                    message = if (report == null) "Could not check the flags (no matches file for ${league.name}?)." else it.message
                )
            }
        }
    }

    private fun plural(n: Int, one: String, many: String) = if (n == 1) one else many

    fun importFile(kind: DataKind, uri: Uri) {
        val league = _state.value.selected ?: return
        viewModelScope.launch {
            val isMatches = kind == DataKind.MATCHES
            if (isMatches) setOp(league, "${league.name} \u00b7 reading the matches file")
            try {
                val before = if (isMatches) withContext(Dispatchers.IO) { runCatching { repo.loadMatches(league) }.getOrDefault(emptyList()) } else emptyList()
                val result = withContext(Dispatchers.IO) { repo.importFile(league, kind, uri) }
                when (result) {
                    is ImportResult.Success -> {
                        val what = when (kind) {
                            DataKind.MATCHES -> "matches"
                            DataKind.FIXTURES -> "fixtures"
                            DataKind.STATS -> "stat rows (merged)"
                        }
                        val skippedN = result.info.skipped
                        val skipped = if (skippedN > 0) " ($skippedN rows skipped)" else ""
                        val columns = result.note?.let { " \u00b7 $it" }.orEmpty()
                        if (!isMatches) {
                            postMessage("Loaded ${result.info.rows} $what from ${result.info.fileName}$skipped$columns")
                            load(league, resetTeams = false, fresh = true)
                            return@launch
                        }
                        val after = withContext(Dispatchers.IO) { runCatching { repo.loadMatches(league) }.getOrDefault(emptyList()) }
                        val (added, changed, _) = compareResults(before, after)
                        val known = (result.info.rows - added - changed).coerceAtLeast(0)
                        setOp(league, "${league.name} \u00b7 importing ${result.info.rows} matches from ${result.info.fileName}")
                        postMessage("Loaded ${result.info.rows} $what from ${result.info.fileName}: $added new$skipped$columns")
                        lastSettledCount = 0
                        load(league, resetTeams = true, fresh = true, awaitSettle = true).join()
                        val settled = lastSettledCount
                        val summary = "${league.name}: ${result.info.rows} matches in the file \u00b7 $added new \u00b7 $changed ${plural(changed, "score", "scores")} changed" +
                            " \u00b7 $known already known" + (if (skippedN > 0) " \u00b7 $skippedN rows skipped" else "") +
                            (if (settled > 0) " \u00b7 $settled played ${plural(settled, "game", "games")} settled" else "")
                        _state.update { it.copy(matchesOp = MatchesOp(league.id, false, summary = summary)) }
                        autoBackupIfDue(force = true)
                    }
                    is ImportResult.Failure -> {
                        postMessage(result.message)
                        _state.update { it.copy(matchesOp = null) }
                    }
                }
            } finally {
                _state.update { it.copy(importBusy = false) }
            }
        }
    }

    fun clearImport(kind: DataKind) {
        val league = _state.value.selected ?: return
        viewModelScope.launch {
            val isMatches = kind == DataKind.MATCHES
            if (isMatches) setOp(league, "${league.name} \u00b7 restoring the results")
            try {
                val before = if (isMatches) withContext(Dispatchers.IO) { runCatching { repo.loadMatches(league) }.getOrDefault(emptyList()) } else emptyList()
                withContext(Dispatchers.IO) {
                    if (kind == DataKind.STATS) repo.clearStats() else repo.clearImport(league, kind)
                }
                postMessage(
                    when (kind) {
                        DataKind.MATCHES ->
                            if (league.assetFile != null) "Restored the built-in match results" else "Match results removed"
                        DataKind.FIXTURES ->
                            if (_state.value.builtInFixtures) "Restored the built-in fixtures" else "Fixtures removed"
                        DataKind.STATS -> "Back to the built-in stats"
                    }
                )
                if (!isMatches) {
                    load(league, resetTeams = false, fresh = true)
                    return@launch
                }
                val after = withContext(Dispatchers.IO) { runCatching { repo.loadMatches(league) }.getOrDefault(emptyList()) }
                val (added, changed, removed) = compareResults(before, after)
                lastSettledCount = 0
                load(league, resetTeams = true, fresh = true, awaitSettle = true).join()
                val settled = lastSettledCount
                val summary = "${league.name}: " + (if (league.assetFile != null) "back to the built-in file" else "results removed") +
                    " \u00b7 ${after.size} matches \u00b7 $added new \u00b7 $changed ${plural(changed, "score", "scores")} changed \u00b7 $removed no longer there" +
                    (if (settled > 0) " \u00b7 $settled played ${plural(settled, "game", "games")} settled" else "")
                _state.update { it.copy(matchesOp = MatchesOp(league.id, false, summary = summary)) }
            } finally {
                _state.update { it.copy(importBusy = false) }
            }
        }
    }

    /** One tap: this league's imported files, entered scores, their settled ticks and stats changes are wiped. */
    fun resetLeague(league: League) {
        viewModelScope.launch {
            val marks = withContext(Dispatchers.IO) {
                repo.resetLeague(league)
                val prefix = "${league.id}|"
                val kept = _state.value.marks.filterValues { !(it.id.startsWith(prefix) && it.auto) }
                results.save(kept.values)
                extrasStore.saveExtras(extrasStore.loadExtras().filterKeys { !it.startsWith(prefix) })
                extrasStore.saveSettled(extrasStore.loadSettled().filterKeys { !it.startsWith(prefix) })
                kept
            }
            invalidateCache()
            _state.update { it.copy(marks = marks, extras = extrasStore.loadExtras()) }
            postMessage("${league.name} was reset to its built-in data")
            if (_state.value.selected?.id == league.id) load(league, resetTeams = true, fresh = true) else refreshTopPicks()
        }
    }

    // ---- custom leagues --------------------------------------------------------------------

    fun addLeague(name: String) {
        if (name.isBlank()) return
        if (repo.nameTaken(name)) {
            postMessage("A league called \"${name.trim()}\" already exists. Two leagues can't share a name.")
            return
        }
        val league = repo.addCustomLeague(name)
        _state.update { it.copy(leagues = repo.leagues(), hiddenLeagues = repo.hiddenLeagues(), duplicateLeagues = repo.duplicateLeagues()) }
        selectLeague(league.id)
        postMessage("League added. Now load its match results file.")
    }

    fun deleteLeague(league: League) {
        if (!league.isCustom) return
        repo.deleteCustomLeague(league)
        invalidateCache()
        val leagues = repo.leagues()
        _state.update { it.copy(leagues = leagues, hiddenLeagues = repo.hiddenLeagues(), duplicateLeagues = repo.duplicateLeagues()) }
        if (_state.value.selected?.id == league.id) selectLeague(leagues.first().id)
        postMessage("Deleted ${league.name}")
    }

    /** Takes a league out of the app's lists (chips, Top 20, reports of the open league...). Nothing is deleted. */
    /** Priwin: shows a league under a name you chose. An empty name brings the original back. */
    fun renameLeague(league: League, name: String) {
        viewModelScope.launch {
            // only this league is worked out again (the others stay in memory), and off the main thread
            val (leagues, hidden, dup) = withContext(Dispatchers.IO) {
                repo.renameLeague(league.id, name)
                Triple(repo.leagues(), repo.hiddenLeagues(), repo.duplicateLeagues())
            }
            invalidateLeague(league.id)
            _state.update { it.copy(leagues = leagues, hiddenLeagues = hidden, duplicateLeagues = dup) }
            val sel = _state.value.selected
            if (sel != null && sel.id == league.id) leagues.firstOrNull { it.id == sel.id }?.let { renamed -> _state.update { it.copy(selected = renamed) }; reloadKeepingView(renamed) }
            else refreshTopPicks()
        }
        postMessage(if (name.isBlank()) "Original name back" else "Renamed to ${name.trim()}")
    }

    fun hideLeague(league: League) {
        if (_state.value.leagues.size <= 1) {
            postMessage("Keep at least one league showing")
            return
        }
        repo.hideLeague(league)
        invalidateCache()
        val leagues = repo.leagues()
        _state.update { it.copy(leagues = leagues, hiddenLeagues = repo.hiddenLeagues(), duplicateLeagues = repo.duplicateLeagues()) }
        if (_state.value.selected?.id == league.id) selectLeague(leagues.first().id) else refreshTopPicks()
        postMessage("${league.name} is hidden. Bring it back under Data > Leagues.")
    }

    fun showLeague(league: League) {
        repo.showLeague(league)
        invalidateCache()
        _state.update { it.copy(leagues = repo.leagues(), hiddenLeagues = repo.hiddenLeagues(), duplicateLeagues = repo.duplicateLeagues()) }
        refreshTopPicks()
        postMessage("${league.name} is showing again")
    }

    // ---- manual matchup --------------------------------------------------------------------

    fun selectHome(team: String) = _state.update { it.copy(homeTeam = team, manualAnalysis = null) }
    fun selectAway(team: String) = _state.update { it.copy(awayTeam = team, manualAnalysis = null) }
    fun swapTeams() = _state.update {
        it.copy(homeTeam = it.awayTeam, awayTeam = it.homeTeam, manualAnalysis = null)
    }

    fun runManual() {
        val home = _state.value.homeTeam
        val away = _state.value.awayTeam
        if (home == null || away == null) {
            _state.update { it.copy(manualError = "Pick both a home and an away team.") }
            return
        }
        if (home == away) {
            _state.update { it.copy(manualError = "Home and away teams must be different.") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(manualError = null) }
            val analysis = withContext(Dispatchers.Default) { analyze(home, away, null) }
            _state.update { it.copy(manualAnalysis = analysis) }
        }
    }

    // ---- fixture detail --------------------------------------------------------------------

    fun openFixture(id: Int) {
        val item = _state.value.fixtures.firstOrNull { it.id == id } ?: return
        val home = item.home
        val away = item.away
        if (home == null || away == null || home == away) return
        _state.update { it.copy(openFixtureId = id, fixtureAnalysis = null) }
        viewModelScope.launch {
            val kickoff = DateUtils.kickoffLabel(item.fixture.date, item.fixture.time).ifBlank { null }
            val analysis = withContext(Dispatchers.Default) { analyze(home, away, kickoff, item.fixture.date, true) }
            _state.update { if (it.openFixtureId == id) it.copy(fixtureAnalysis = analysis) else it }
        }
    }

    fun closeFixture() { openPickJob?.cancel(); _state.update { it.copy(openFixtureId = null, fixtureAnalysis = null) } }

    // ---- misc ------------------------------------------------------------------------------

    fun consumeMessage() = _state.update { it.copy(message = null) }

    private fun postMessage(text: String) = _state.update { it.copy(message = text) }

    // ---- name links ------------------------------------------------------------------------

    /** Tells the app that [name] and [target] are the same club, saves it, and re-reads the data. */
    fun linkNames(name: String, target: String) {
        val league = _state.value.selected ?: return
        if (name.isBlank() || target.isBlank() || name == target) return
        val current = _state.value.nameLinks
        if (current.any { (it.a == name && it.b == target) || (it.a == target && it.b == name) }) return
        applyLinks(current + NameLink(name, target))
        postMessage("Linked \"$name\" to \"$target\"")
        reloadKeepingView(league)
    }

    fun unlinkNames(link: NameLink) {
        val league = _state.value.selected ?: return
        applyLinks(_state.value.nameLinks.filter { it != link })
        postMessage("Removed the link between \"${link.a}\" and \"${link.b}\"")
        reloadKeepingView(league)
    }

    private fun applyLinks(links: List<NameLink>) {
        TeamMatcher.setUserLinks(links.map { it.a to it.b })
        _state.update { it.copy(nameLinks = links) }
        viewModelScope.launch(Dispatchers.IO) { linksStore.save(links) }
    }

    /** Reloads the data, then re-opens the fixture / matchup the user was looking at. */
    private fun reloadKeepingView(league: League): Job {
        val reopen = _state.value.openFixtureId
        val hadManual = _state.value.manualAnalysis != null
        return viewModelScope.launch {
            load(league, resetTeams = false, fresh = true).join()
            if (reopen != null) openFixture(reopen)
            if (hadManual) runManual()
        }
    }

    // ---- ticks and crosses -----------------------------------------------------------------

    /** Marks a prediction correct (true), wrong (false) or clears it (null), and saves it on the phone. */
    fun setMark(date: String, home: String, away: String, pick: TrackablePick, correct: Boolean?) {
        val league = _state.value.selected ?: return
        val id = PredictionRecord.idOf(league.id, date, home, away, pick.source, pick.key)
        val updated = _state.value.marks.toMutableMap()
        if (correct == null) {
            updated.remove(id)
        } else {
            updated[id] = PredictionRecord(
                id, league.id, league.name, date, home, away,
                pick.source, pick.key, pick.label, pick.group, correct, System.currentTimeMillis()
            )
        }
        _state.update { it.copy(marks = updated) }
        viewModelScope.launch(Dispatchers.IO) { results.save(updated.values) }
        if (pick.source == "Stats") updateStatsFromTick(league, date, home, away, pick, correct)
    }

    // ---- keeping matches and stats current -------------------------------------------------

    /**
     * Ticking a Stats pick for corners, cards or first-to-score feeds that result into the stats data
     * (a score can't say). Picks the score decides are updated when the score is entered instead.
     */
    private fun updateStatsFromTick(league: League, date: String, home: String, away: String, pick: TrackablePick, correct: Boolean?) {
        if (StatsUpdater.isScoreDecided(pick.key)) {
            if (correct != null && !_state.value.scores.containsKey(scoreKey(date, home, away))) {
                postMessage("Add this game's score to update the Stats data")
            }
            return
        }
        viewModelScope.launch {
            val fx = fixtureKey(league.id, date, home, away)
            val tag = "tick:${pick.key}"
            val score = _state.value.scores[scoreKey(date, home, away)]
            val allowed = withContext(Dispatchers.IO) { date >= repo.autoSettleFrom() && !repo.countedUnderAnotherKey(fx) }
            if (!allowed) {
                if (correct != null) postMessage("Not added to the stats: this game is already in the stats file (played before ${repo.autoSettleFrom()}) or already counted")
                return@launch
            }
            val changed = withContext(Dispatchers.IO) {
                val deltas = if (correct == null) emptyList()
                else StatsUpdater.tickDeltas(pick.key, correct, home, away, score, repo.loadStats())
                repo.updateStatsForFixture(fx, { it == tag }, deltas)
            }
            if (correct != null) postMessage(if (changed > 0) "Stats data updated ($changed rows)" else "No stats rows to update for this pick")
            reloadKeepingView(league)
        }
    }

    // ---- key players -----------------------------------------------------------------------

    /** Red cards of the open league's teams (last game, recent) that still wait for "who was sent off?". */
    private fun refreshReds() {
        val league = _state.value.selected ?: return
        val pending = KeyPlayers.pendingReds(league.id, matches, savedPlayers.answered, java.time.LocalDate.now())
        _state.update { it.copy(pendingReds = pending, players = savedPlayers.players, answeredReds = savedPlayers.answered, news = savedPlayers.news) }
    }

    private fun persistPlayers(next: PlayersStore.Saved) {
        savedPlayers = next
        playersStore.save(next)
        _state.update { it.copy(players = next.players, answeredReds = next.answered, news = next.news) }
    }

    private fun afterPlayersChanged() {
        invalidateCache()
        _state.value.selected?.let { reloadKeepingView(it) }
    }

    /** Adds or updates a key player (with a new photo when [photoUri] is given). */
    fun savePlayer(player: KeyPlayer, photoUri: Uri?) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                var p = player
                if (photoUri != null &&
                    playersStore.savePhoto(p.id, getApplication<Application>().contentResolver, photoUri)
                ) p = p.copy(photoStamp = System.currentTimeMillis())
                if (p.status == PlayerStatus.SUSPENDED && p.banGames > 0 && p.banFrom.isBlank()) {
                    p = p.copy(banFrom = java.time.LocalDate.now().toString())
                }
                persistPlayers(savedPlayers.copy(players = savedPlayers.players.filter { it.id != p.id } + p))
            }
            afterPlayersChanged()
            postMessage("Saved ${player.name}")
        }
    }

    private var pendingPlayerRows: List<com.predictengines.app.data.PlayersCsv.Resolved> = emptyList()

    /** Reads a key players CSV, matches its leagues and teams to the app's names and shows what an import would do. Nothing is saved yet. */
    fun previewPlayersCsv(uri: Uri) {
        viewModelScope.launch {
            val preview = withContext(Dispatchers.IO) {
                val (text, err) = repo.readPickedText(uri)
                if (text == null) { postMessage(err ?: "Couldn't read that file"); return@withContext null }
                val parsed = com.predictengines.app.data.PlayersCsv.parse(text)
                if (parsed.error != null) { postMessage(parsed.error); return@withContext null }
                val leagues = _state.value.leagues
                val open = _state.value.selected
                fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }
                val teamCache = HashMap<String, List<String>>()
                fun teamsOf(l: League): List<String> = teamCache.getOrPut(l.id) {
                    if (l.id == open?.id && _state.value.teams.isNotEmpty()) _state.value.teams
                    else repo.loadMatches(l).flatMap { listOf(it.homeTeam, it.awayTeam) }.distinct().sorted()
                }
                val resolved = ArrayList<com.predictengines.app.data.PlayersCsv.Resolved>()
                val unmatched = LinkedHashSet<String>(); val unknown = LinkedHashSet<String>()
                for (r in parsed.rows) {
                    val league = if (r.league.isBlank()) open else leagues.firstOrNull { norm(it.id) == norm(r.league) || norm(it.name) == norm(r.league) }
                    if (league == null) { unknown += r.league.ifBlank { "(no league open)" }; continue }
                    val team = TeamMatcher.resolve(r.team, teamsOf(league))
                    if (team == null) { unmatched += "${r.team} (${league.name})"; continue }
                    resolved += com.predictengines.app.data.PlayersCsv.Resolved(league.id, team, r.player, r.position, r.status, r.returnDate)
                }
                pendingPlayerRows = resolved
                val keep = com.predictengines.app.data.PlayersCsv.merge(savedPlayers.players, resolved, false)
                val repl = com.predictengines.app.data.PlayersCsv.merge(savedPlayers.players, resolved, true)
                com.predictengines.app.data.PlayersCsv.Preview(
                    resolved.size, resolved.map { it.leagueId to it.team }.distinct().size, keep.added, keep.updated, repl.removed.size,
                    unmatched.toList(), unknown.toList(), parsed.skipped
                )
            }
            if (preview != null) _state.update { it.copy(playersPreview = preview) }
        }
    }

    fun cancelPlayersImport() {
        pendingPlayerRows = emptyList()
        _state.update { it.copy(playersPreview = null) }
    }

    /** Saves the CSV that was previewed: new players added, existing ones updated, and with [replace] the other players of the teams in the file removed. */
    fun confirmPlayersImport(replace: Boolean) {
        val rows = pendingPlayerRows
        _state.update { it.copy(playersPreview = null) }
        pendingPlayerRows = emptyList()
        if (rows.isEmpty()) return
        viewModelScope.launch {
            val m = withContext(Dispatchers.IO) {
                val m = com.predictengines.app.data.PlayersCsv.merge(savedPlayers.players, rows, replace)
                m.removed.forEach { playersStore.deletePhoto(it.id) }
                persistPlayers(savedPlayers.copy(players = m.players))
                m
            }
            afterPlayersChanged()
            postMessage("Key players: ${m.added} added, ${m.updated} updated" + if (m.removed.isNotEmpty()) ", ${m.removed.size} removed" else "")
        }
    }

    /** Writes every key player (all leagues) to a CSV the import reads back. */
    fun exportPlayers(uri: Uri) = export(uri) { com.predictengines.app.data.PlayersCsv.export(savedPlayers.players) }

    fun deletePlayer(id: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                playersStore.deletePhoto(id)
                persistPlayers(savedPlayers.copy(players = savedPlayers.players.filter { it.id != id }))
            }
            afterPlayersChanged()
        }
    }

    /** Adds or updates a piece of team news; the team's flags are rebuilt. */
    fun saveNews(item: com.predictengines.app.data.TeamNews) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                persistPlayers(savedPlayers.copy(news = savedPlayers.news.filter { it.id != item.id } + item))
            }
            afterPlayersChanged()
            postMessage("Saved: ${item.team} · ${item.type.label}")
        }
    }

    fun deleteNews(id: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { persistPlayers(savedPlayers.copy(news = savedPlayers.news.filter { it.id != id })) }
            afterPlayersChanged()
        }
    }

    /** Answers "who was sent off?": a key player (suspended for [games] games from that game) or nobody listed. */
    fun answerRed(event: RedEvent, playerId: String?, games: Int) {
        // the prompt closes at once; the reload below would only take it away after the whole league is recomputed
        _state.update { it.copy(pendingReds = it.pendingReds.filter { r -> r.key != event.key }) }
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val players = if (playerId == null) savedPlayers.players else savedPlayers.players.map {
                    if (it.id == playerId) it.copy(
                        status = PlayerStatus.SUSPENDED, banGames = games.coerceIn(1, 50), banFrom = event.date, returnDate = ""
                    ) else it
                }
                persistPlayers(savedPlayers.copy(players = players, answered = savedPlayers.answered + event.key))
            }
            afterPlayersChanged()
            postMessage(if (playerId == null) "Noted: someone else was sent off" else "Suspension saved")
        }
    }

    /** Chooses whether Priwin Picks shows a list: automatic, always or never. */
    fun setLiteListMode(source: String, mode: com.predictengines.app.data.LiteLists.Mode) {
        repo.setLiteListMode(source, mode)
        _state.update { it.copy(liteListModes = repo.liteListModes(), listChoices = repo.listChoices(), listChoiceNotes = repo.listChoiceNotes()) }
    }

    /** Model picks replaced by the user's own choice during the current list build; they are recorded as "<list> · model". */
    private val replacedByChoice = java.util.concurrent.CopyOnWriteArrayList<Pair<String, List<TopPick>>>()

    /** Swaps in the line the user chose for each game of [source]; the model's own pick goes to [replacedByChoice]. */
    private fun applyChoices(source: String, picks: List<TopPick>): List<TopPick> {
        replacedByChoice.removeAll { it.first == source + com.predictengines.app.data.ListChoices.MODEL }
        val choices = repo.listChoices()
        if (choices.isEmpty()) return picks
        val originals = ArrayList<TopPick>()
        val out = picks.map { tp ->
            val key = choices[com.predictengines.app.data.ListChoices.id(source, tp)] ?: return@map tp
            val chosen = com.predictengines.app.data.ListChoices.apply(source, tp, key)
            if (chosen == null) tp else { originals += tp; chosen }
        }
        if (originals.isNotEmpty()) replacedByChoice += (source + com.predictengines.app.data.ListChoices.MODEL) to originals
        return out
    }

    /**
     * The user picks [key] for a game of [source] (their app does not offer the model's pick), or null to go back to the model's pick.
     * The model's pick stays recorded under "<list> · model" next to the user's choice.
     */
    /** Saves why the user chose a line (several reasons allowed; empty clears them). */
    fun setChoiceNotes(gameId: String, notes: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            repo.setListChoiceNotes(gameId, notes)
            _state.update { it.copy(listChoiceNotes = repo.listChoiceNotes()) }
        }
    }

    private fun loadCustomChoices() {
        com.predictengines.app.data.ListChoices.custom.clear()
        repo.listChoiceCustom().forEach { (id, s) -> com.predictengines.app.data.ListChoices.custom[id] = com.predictengines.app.data.ListChoices.decode(s) }
    }

    /** The user's own line for a game (not one the model offered): checks how often each team's games passed it, then chooses it. */
    fun chooseCustom(source: String, tp: TopPick, key: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val league = _state.value.leagues.firstOrNull { it.id == tp.leagueId } ?: return@launch
            val matches = matchesBefore(runCatching { repo.loadMatches(league) }.getOrDefault(emptyList()), tp.date)
            val trends = when (source) {
                ListPicksStore.CARDS -> com.predictengines.app.engine.CardsEngine.customTrends(com.predictengines.app.engine.CardsEngine.Mode.CARDS, tp.home, tp.away, matches, key)
                ListPicksStore.BOOKINGS -> com.predictengines.app.engine.CardsEngine.customTrends(com.predictengines.app.engine.CardsEngine.Mode.POINTS, tp.home, tp.away, matches, key)
                else -> com.predictengines.app.engine.KornersEngine.customTrends(tp.home, tp.away, matches, key)
            }
            if (trends.isEmpty()) { postMessage("Not enough past games with this data to check that line."); return@launch }
            val id = com.predictengines.app.data.ListChoices.id(source, tp)
            com.predictengines.app.data.ListChoices.custom[id] = trends
            repo.setListChoiceCustom(id, com.predictengines.app.data.ListChoices.encode(trends))
            chooseOption(source, tp, key)
        }
    }

    /** The user finished editing options: the lists are ranked again with the new picks. */
    fun finishPicksEdit() {
        if (com.predictengines.app.data.ListChoices.pending.isEmpty()) return
        com.predictengines.app.data.ListChoices.pending = emptySet<String>()
        topCache = null
        refreshTopPicks()
    }

    fun chooseOption(source: String, tp: TopPick, key: String?) {
        val gameId = com.predictengines.app.data.ListChoices.id(source, tp)
        if (key == null) com.predictengines.app.data.ListChoices.custom.remove(gameId)
        val old = repo.listChoices()[gameId]
        val model = source + com.predictengines.app.data.ListChoices.MODEL
        viewModelScope.launch(Dispatchers.IO) {
            repo.setListChoice(gameId, key)
            if (key != null) {
                // the model's recorded pick (anything but the chosen line) moves aside
                listPicks.relabel(tp.leagueId, tp.date, tp.home, tp.away, source, model) { it != key }
            } else {
                // back to the model: the user's line moves aside, the model's pick returns
                if (old != null) listPicks.relabel(tp.leagueId, tp.date, tp.home, tp.away, source, "$source · yours") { it == old }
                listPicks.relabel(tp.leagueId, tp.date, tp.home, tp.away, model, source) { true }
            }
            _state.update { it.copy(listChoices = repo.listChoices(), listChoiceNotes = repo.listChoiceNotes(), listEntries = listPicks.load().values.toList()) }
            if (com.predictengines.app.data.ListChoices.paused(source)) {
                // the ranking waits: it is worked out again when the user finishes editing
                com.predictengines.app.data.ListChoices.pending = com.predictengines.app.data.ListChoices.pending + gameId
            } else {
                topCache = null
                refreshTopPicks()
            }
        }
        postMessage(if (key != null) "Your pick is now the pick for ${tp.homeDisplay} v ${tp.awayDisplay}." else "Back to the model's pick.")
    }

    /** Chooses what a Kryptonite does: warn only, push flagged picks to the bottom of their week, or hide them. */
    fun setKryptoMode(ruleId: String, mode: KryptoMode) {
        repo.setKryptoMode(ruleId, mode)
        _state.update { it.copy(kryptoModes = repo.kryptoModes(), liteListModes = repo.liteListModes(), listChoices = repo.listChoices(), listChoiceNotes = repo.listChoiceNotes()) }
        topCache = null
        refreshTopPicks()
        postMessage("Kryptonite set to: ${mode.label}")
    }

    fun setLokiOn(id: String, on: Boolean) {
        repo.setLokiOn(id, on)
        _state.update { it.copy(lokiConfig = repo.loadLokiConfig()) }
        topCache = null
        refreshTopPicks()
    }

    // ---- Captain Planet ------------------------------------------------------------------------

    /** Looks for markets to drop (or bring back), shows the proposals, and tells you once by phone notification. */
    private fun checkCaptain() {
        val cfg = repo.loadCaptainConfig()
        val visible = _state.value.leagues.map { it.id }.toSet()
        val props = com.predictengines.app.data.CaptainPlanet.proposals(_state.value.marks.values, visible, cfg, repo.captainBans(), repo.captainDeclined(),
            entries = _state.value.listEntries, banDates = repo.captainBanDates())
        _state.update { it.copy(cpProposals = props, cpBans = repo.captainBans(), cpConfig = cfg) }
        if (!cfg.notify) return
        val seen = repo.captainSeen()
        val fresh = props.filter { it.id !in seen }
        if (fresh.isEmpty()) return
        val text = fresh.joinToString("\n") { it.text } + "\nOpen Data > Captain Planet to approve or say not now."
        if (com.predictengines.app.reminders.CaptainNotice.notify(getApplication<Application>(), text)) repo.saveCaptainSeen(seen + fresh.map { it.id })
    }

    /** Approve: drop the market (or bring it back). Not now: ask again only after 10 more settled picks. */
    fun captainDecide(p: com.predictengines.app.data.CaptainPlanet.Proposal, approve: Boolean) {
        if (approve) {
            val bans = repo.captainBans()
            repo.saveCaptainBans(if (p.lift) bans - p.key else bans + p.key)
            repo.saveCaptainDeclined(repo.captainDeclined() - ("ban:" + p.key) - ("lift:" + p.key))
            _state.update { it.copy(cpBans = repo.captainBans(), cpProposals = it.cpProposals.filter { x -> x.key != p.key }) }
            topCache = null
            refreshTopPicks()
            postMessage(if (p.isList) (if (p.lift) "The ${p.listName} tab is back." else "The ${p.listName} tab is hidden. Its picks are still tracked.") else if (p.lift) "${p.name} is back on the lists." else "${p.name} picks are now dropped from every list.")
        } else {
            repo.saveCaptainDeclined(repo.captainDeclined() + (p.id to p.count))
            _state.update { it.copy(cpProposals = it.cpProposals.filter { x -> x.id != p.id }) }
        }
    }

    /** Hides a list's tab (or brings it back) by hand; its picks are still tracked, as when Captain Planet hides one. */
    fun setListHidden(name: String, hidden: Boolean) {
        val entry = com.predictengines.app.data.CaptainPlanet.listEntry(name)
        val bans = repo.captainBans()
        repo.saveCaptainBans(if (hidden) bans + entry else bans - entry)
        _state.update { it.copy(cpBans = repo.captainBans()) }
        topCache = null
        refreshTopPicks()
        postMessage(if (hidden) "The $name tab is hidden. Its picks are still tracked." else "The $name tab is back.")
    }

    /** Lifts a ban you approved earlier, without waiting for a recovery proposal. */
    fun captainLift(key: String) {
        repo.saveCaptainBans(repo.captainBans() - key)
        _state.update { it.copy(cpBans = repo.captainBans()) }
        topCache = null
        refreshTopPicks()
    }

    fun setCaptainConfig(c: com.predictengines.app.data.CaptainPlanet.Config) {
        repo.saveCaptainConfig(c)
        _state.update { it.copy(cpConfig = repo.loadCaptainConfig()) }
        checkCaptain()
    }

    /** The one "Results counted" window: the Report, Trends and Captain Planet all follow it. */
    fun setWindow(w: com.predictengines.app.data.PerformanceReport.Window) {
        repo.saveWindow(w)
        _state.update { it.copy(trendConfig = repo.loadTrendConfig(), cpConfig = repo.loadCaptainConfig()) }
        refreshTopPicks()
        checkCaptain()
    }

    /** Trends: which results count and how much model support a Trend pick needs. */
    fun setTrend(config: com.predictengines.app.data.Trends.Config) {
        repo.saveTrendConfig(config)
        _state.update { it.copy(trendConfig = repo.loadTrendConfig()) }
        refreshTopPicks()
    }

    fun setLokiParam(id: String, value: Int) {
        repo.setLokiParam(id, value)
        _state.update { it.copy(lokiConfig = repo.loadLokiConfig()) }
        topCache = null
        refreshTopPicks()
    }

    /** Re-reads the Kryptonite numbers and pick types, and rebuilds the flags when numbers changed. */
    private fun kryptoConfigChanged(numbersChanged: Boolean) {
        _state.update { it.copy(kryptoModes = repo.kryptoModes(), liteListModes = repo.liteListModes(), listChoices = repo.listChoices(), listChoiceNotes = repo.listChoiceNotes(), kryptoConfig = repo.loadKryptoConfig()) }
        if (numbersChanged) afterPlayersChanged() else { topCache = null; refreshTopPicks() }
    }

    /** Takes a flag off its team until the rule triggers again (the next occurrence has a new date). */
    fun dismissKryptoFlag(flag: com.predictengines.app.data.KryptoFlag) {
        val key = flag.dismissKey
        if (key.isEmpty()) return
        repo.dismissKryptoFlag(key)
        kryptoConfigChanged(true)
        postMessage("Flag dismissed")
    }

    /** Once: the old Over 1.5 and Under 3.5 lists (Poisson / Stats) are replaced by the Brymo goals lists, so their history goes. */
    private fun wipeOldGoalLists() {
        val sp = getApplication<android.app.Application>().getSharedPreferences("predict_engines", android.content.Context.MODE_PRIVATE)
        if (sp.getBoolean("wiped_goal_lists_v1", false)) return
        runCatching {
            val gone = setOf(ListPicksStore.OVER15, ListPicksStore.OVER15 + PerformanceReport.HIDDEN_SUFFIX, ListPicksStore.UNDER35, ListPicksStore.UNDER35 + PerformanceReport.HIDDEN_SUFFIX)
            listPicks.removeSources(gone)
            val marks = results.load()
            if (marks.values.any { it.source in gone }) results.save(marks.values.filter { it.source !in gone })
            sp.edit().putBoolean("wiped_goal_lists_v1", true).apply()
        }
    }

    /** Removes (or brings back) one rule's tag on one team, everywhere. */
    fun muteKryptoTeam(ruleId: String, team: String, on: Boolean) {
        repo.setKryptoMuted("$ruleId|$team", on)
        kryptoConfigChanged(true)
        postMessage(if (on) "Tag removed from $team" else "Tag is back on $team")
    }

    /** Scores of one league, for the Kryptonite tracker. */
    private fun trackerScores(leagueId: String): List<com.predictengines.app.data.Match> =
        _state.value.leagues.firstOrNull { it.id == leagueId }?.let { runCatching { repo.loadMatches(it) }.getOrDefault(emptyList()) } ?: emptyList()

    fun restoreDismissedFlags() {
        repo.clearDismissedFlags()
        kryptoConfigChanged(true)
        postMessage("Dismissed flags are back")
    }

    fun setKryptoParam(ruleId: String, key: String, value: Int) {
        repo.setKryptoParam(ruleId, key, value)
        kryptoConfigChanged(true)
    }

    fun setKryptoMarkets(ruleId: String, markets: Set<String>) {
        repo.setKryptoMarkets(ruleId, markets)
        kryptoConfigChanged(false)
    }

    fun resetKryptoRule(rule: com.predictengines.app.data.KryptoRule) {
        repo.resetKryptoRule(rule)
        kryptoConfigChanged(true)
        postMessage("${rule.name} set back to its defaults")
    }

    /** Takes back stats changes that were counted twice for one game. */
    fun repairStatsChanges() {
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) { repo.repairLedger() }
            postMessage(if (n == 0) "Checked: no stats change was counted twice" else "Fixed: $n duplicate stats changes taken back")
            _state.value.selected?.let { reloadKeepingView(it) }
        }
    }

    // ---- scores, settling and auto-ticks ---------------------------------------------------

    /** One score typed in for a fixture, with the optional extras. */
    data class ScoreEntry(val fixtureId: Int, val homeGoals: Int, val awayGoals: Int, val extras: MatchExtras? = null)

    fun saveScore(fixtureId: Int, homeGoals: Int, awayGoals: Int, extras: MatchExtras? = null) =
        saveScores(listOf(ScoreEntry(fixtureId, homeGoals, awayGoals, extras)))

    /**
     * Saves scores into this league's matches, then settles each game: every stat the score decides is updated,
     * and every pick the score (and extras) decide is ticked or crossed. Picks you ticked yourself are left alone.
     */
    /** Marks a game of the open league postponed (or takes the mark back). Postponed games leave every list and stop waiting for a result. */
    /** Shows a list's every pick, or only its best 20 a week. */
    /** Adds a slip to My Bets, or removes it when it is already there. */
    fun toggleBet(bet: com.predictengines.app.data.Bet) {
        val cur = _state.value.bets
        val has = cur.any { it.id == bet.id }
        val next = if (has) cur.filter { it.id != bet.id } else listOf(bet) + cur
        betStore.save(next)
        _state.update { it.copy(bets = next, message = if (has) "Removed from My Bets" else "Added to My Bets") }
    }

    private var betUndo: List<com.predictengines.app.data.Bet>? = null

    /** Saves the bets as they are now so the next change can be undone for a few seconds. */
    private fun changeBets(next: List<com.predictengines.app.data.Bet>) {
        val before = _state.value.bets
        betUndo = before
        betStore.save(next)
        _state.update { it.copy(bets = next, canUndoBets = true) }
        viewModelScope.launch {
            kotlinx.coroutines.delay(10000)
            if (betUndo === before) { betUndo = null; _state.update { it.copy(canUndoBets = false) } }
        }
    }

    fun undoBets() {
        val back = betUndo ?: return
        betUndo = null
        betStore.save(back)
        _state.update { it.copy(bets = back, canUndoBets = false) }
    }

    fun removeBet(id: String) = changeBets(_state.value.bets.filter { it.id != id })

    /** Takes one game out of a bet; a bet left with no games is removed. */
    fun removeBetLeg(id: String, index: Int) {
        changeBets(_state.value.bets.mapNotNull { b ->
            if (b.id != id) b else b.copy(legs = b.legs.filterIndexed { i, _ -> i != index }).takeIf { it.legs.isNotEmpty() }
        })
    }

    /** Merges two or more bets into one holding all their games (a game in several of them counts once). */
    fun combineBets(ids: Set<String>) {
        val cur = _state.value.bets
        val picked = cur.filter { it.id in ids }
        if (picked.size < 2) return
        val seen = HashSet<String>()
        val legs = picked.flatMap { b -> b.legs.map { it.copy(src = it.src.ifBlank { b.source }) } }
            .filter { seen.add("${it.leagueId}|${it.date}|${it.home}|${it.away}|${it.key}") }
        val merged = com.predictengines.app.data.Bet(
            id = "combo#" + System.nanoTime(), title = "Combined bet · ${picked.size} slips", source = "Combined",
            addedAt = System.currentTimeMillis(), legs = legs
        )
        changeBets(listOf(merged) + cur.filter { it.id !in ids })
    }

    fun setBetMoney(id: String, stake: Double?, odds: Double?) {
        val next = _state.value.bets.map { if (it.id == id) it.copy(stake = stake, odds = odds) else it }
        betStore.save(next)
        _state.update { it.copy(bets = next) }
    }

    fun setBestOnly(list: String, on: Boolean) {
        val next = if (on) repo.bestOnlyLists() + list else repo.bestOnlyLists() - list
        repo.saveBestOnlyLists(next)
        _state.update { it.copy(bestOnly = next) }
    }

    fun setPostponed(fixtureId: Int, on: Boolean) {
        val league = _state.value.selected ?: return
        val item = _state.value.fixtures.firstOrNull { it.id == fixtureId } ?: return
        val home = item.home ?: return
        val away = item.away ?: return
        val key = fixtureKey(league.id, item.fixture.date, home, away)
        val set = if (on) _state.value.postponed + key else _state.value.postponed - key
        repo.savePostponed(set)
        _state.update { it.copy(postponed = set) }
        topCache = null
        refreshTopPicks()
        refreshMissing(league)
    }

    fun saveScores(entries: List<ScoreEntry>) {
        val league = _state.value.selected ?: return
        if (entries.isEmpty()) return
        // a score for a postponed game means it was played: the mark comes off
        val back = entries.mapNotNull { e ->
            _state.value.fixtures.firstOrNull { it.id == e.fixtureId }?.let { fx ->
                if (fx.home != null && fx.away != null) fixtureKey(league.id, fx.fixture.date, fx.home, fx.away) else null
            }
        }.filter { it in _state.value.postponed }
        if (back.isNotEmpty()) {
            val set = _state.value.postponed - back.toSet()
            repo.savePostponed(set)
            _state.update { it.copy(postponed = set) }
        }
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                val marks = _state.value.marks.toMutableMap()
                val extrasMap = _state.value.extras.toMutableMap()
                val settled = extrasStore.loadSettled().toMutableMap()
                var rows = 0
                var games = 0
                for (e in entries) {
                    val item = _state.value.fixtures.firstOrNull { it.id == e.fixtureId } ?: continue
                    val home = item.home ?: continue
                    val away = item.away ?: continue
                    val date = item.fixture.date
                    if (date.isBlank()) continue
                    val fx = fixtureKey(league.id, date, home, away)
                    repo.saveResult(league, Match(date, home, away, e.homeGoals, e.awayGoals))
                    // You just chose this score on purpose, so don't ask about the file's different score for it.
                    repo.scoreConflicts(league).filter { it.key == "$date|$home|$away" }.forEach { repo.keepMyScore(league, it) }
                    if (e.extras == null || e.extras.isEmpty) extrasMap.remove(fx) else extrasMap[fx] = e.extras
                    rows += settleOne(league, date, home, away, e.homeGoals, e.awayGoals, extrasMap[fx], marks)
                    settled[fx] = settleSignature(e.homeGoals, e.awayGoals, extrasMap[fx])
                    games++
                }
                results.save(marks.values)
                extrasStore.saveExtras(extrasMap)
                extrasStore.saveSettled(settled)
                Triple(games, rows, Pair(marks.toMap(), extrasMap.toMap()))
            }
            val (games, rows, state) = result
            _state.update { it.copy(marks = state.first, extras = state.second) }
            postMessage(
                if (games == 0) "Nothing to save"
                else "Saved $games ${if (games == 1) "score" else "scores"} · picks settled · $rows stats rows updated"
            )
            reloadKeepingView(league)
        }
    }

    /**
     * Settles one game: stats from the score, then each pick of the fixture that the result decides gets an
     * automatic tick or cross. Returns how many stats rows were touched. [marks] is updated in place.
     */
    /** What you entered, with the matches file's corners/cards filling anything you left empty. */
    private fun effectiveExtras(typed: MatchExtras?, m: Match): MatchExtras? =
        typed?.orElse(m.extras) ?: m.extras

    private fun settleOne(
        league: League, date: String, home: String, away: String, hg: Int, ag: Int,
        extras: MatchExtras?, marks: MutableMap<String, PredictionRecord>
    ): Int {
        val fx = fixtureKey(league.id, date, home, away)
        // The stats change only for a game that is newer than the stats file and not yet counted under another key.
        val countStats = date >= repo.autoSettleFrom() && !repo.countedUnderAnotherKey(fx)
        var rows = if (countStats) repo.updateStatsForFixture(fx, { it == "score" }, StatsUpdater.scoreDeltas(home, away, hg, ag, repo.loadStats())) else 0
        val played = Match(date, home, away, hg, ag)
        val analysis = analyze(home, away, null, date, true)
        for (pick in analysis.trackable) {
            val id = PredictionRecord.idOf(league.id, date, home, away, pick.source, pick.key)
            val existing = marks[id]
            if (existing != null && !existing.auto) continue // the user's own tick always wins
            val verdict = ResultJudge.judge(pick.key, home, away, hg, ag, extras)
            val statsFeed = countStats && pick.source == "Stats" && !StatsUpdater.isScoreDecided(pick.key)
            if (verdict == null) {
                if (existing != null) {
                    marks.remove(id)
                    if (statsFeed) rows += repo.updateStatsForFixture(fx, { it == "tick:${pick.key}" }, emptyList())
                }
                continue
            }
            marks[id] = PredictionRecord(
                id, league.id, league.name, date, home, away, pick.source, pick.key, pick.label, pick.group,
                verdict, System.currentTimeMillis(), auto = true
            )
            if (statsFeed) {
                val deltas = StatsUpdater.tickDeltas(pick.key, verdict, home, away, played, repo.loadStats())
                rows += repo.updateStatsForFixture(fx, { it == "tick:${pick.key}" }, deltas)
            }
        }
        // The weekly lists' picks for this game (Top 20 / Handicap / Over 1.5): judged from the result, automatic only.
        val recorded = listPicks.forGame(listPicks.load(), league.id, date, home, away)
        for (e in recorded) {
            val id = e.id
            val verdict = ResultJudge.judge(e.key, home, away, hg, ag, extras)
            if (verdict == null) { marks.remove(id); continue }
            marks[id] = PredictionRecord(
                id, league.id, league.name, date, home, away, e.source, e.key, e.label, e.group,
                verdict, System.currentTimeMillis(), auto = true
            )
        }
        return rows
    }

    fun removeScore(fixtureId: Int) {
        val league = _state.value.selected ?: return
        val item = _state.value.fixtures.firstOrNull { it.id == fixtureId } ?: return
        val home = item.home ?: return
        val away = item.away ?: return
        val date = item.fixture.date
        viewModelScope.launch {
            val (marks, extras) = withContext(Dispatchers.IO) {
                val fx = fixtureKey(league.id, date, home, away)
                repo.removeResult(league, Match(date, home, away, 0, 0))
                repo.updateStatsForFixture(fx, { it == "score" }, emptyList())
                // take back what this score did: its automatic ticks (and the stats those fed)
                val marks = _state.value.marks.toMutableMap()
                val prefix = "${league.id}|$date|$home|$away|"
                for (rec in marks.values.filter { it.id.startsWith(prefix) && it.auto }) {
                    marks.remove(rec.id)
                    if (rec.source == "Stats" && !StatsUpdater.isScoreDecided(rec.key)) {
                        repo.updateStatsForFixture(fx, { it == "tick:${rec.key}" }, emptyList())
                    }
                }
                results.save(marks.values)
                val extras = _state.value.extras.toMutableMap().also { it.remove(fx) }
                extrasStore.saveExtras(extras)
                extrasStore.saveSettled(extrasStore.loadSettled().toMutableMap().also { it.remove(fx) })
                marks.toMap() to extras.toMap()
            }
            _state.update { it.copy(marks = marks, extras = extras) }
            postMessage("Score removed; its automatic ticks and stats changes were taken back")
            reloadKeepingView(league)
        }
    }

    /** The model's most likely scorelines for a game, offered as quick picks in the result dialog. */
    fun scoreHints(home: String, away: String): List<ScoreCell> =
        if (home.isBlank() || away.isBlank()) emptyList()
        else PoissonEngine.predict(home, away, matches)?.topScores.orEmpty()

    /**
     * Your decision for a game whose hand-entered score differs from the matches file.
     * [useFile] = true: the file's score is used (your entry for that game is removed) and the game is settled again
     * with it; false: your entry stays and you aren't asked again unless the file's score for that game changes.
     * Corners, cards and first scorer you entered are kept either way.
     */
    fun resolveConflict(conflict: ScoreConflict, useFile: Boolean) {
        val league = _state.value.selected ?: return
        viewModelScope.launch {
            val marks = withContext(Dispatchers.IO) {
                if (useFile) {
                    repo.useFileScore(league, conflict)
                    // Settle the game again right away with the file's score (whatever the auto-settle start date is).
                    val updated = _state.value.marks.toMutableMap()
                    val fx = fixtureKey(league.id, conflict.date, conflict.home, conflict.away)
                    val x = _state.value.extras[fx]?.orElse(_state.value.scores[scoreKey(conflict.date, conflict.home, conflict.away)]?.extras)
                    settleOne(league, conflict.date, conflict.home, conflict.away, conflict.csvHome, conflict.csvAway, x, updated)
                    results.save(updated.values)
                    val settled = extrasStore.loadSettled().toMutableMap()
                    settled[fx] = settleSignature(conflict.csvHome, conflict.csvAway, x)
                    extrasStore.saveSettled(settled)
                    updated.toMap()
                } else {
                    repo.keepMyScore(league, conflict)
                    null
                }
            }
            if (marks != null) _state.update { it.copy(marks = marks) }
            postMessage(
                if (useFile) "Using the file's score ${conflict.csvHome}-${conflict.csvAway} for ${conflict.home} v ${conflict.away}"
                else "Keeping your score ${conflict.mineHome}-${conflict.mineAway} for ${conflict.home} v ${conflict.away}"
            )
            reloadKeepingView(league)
        }
    }

    /**
     * Scores that arrived through a matches file are settled like typed ones: stats updated, picks ticked.
     * Only games on or after [AppUiState.autoSettleFrom], once each, and only when the score changes.
     */
    private fun autoSettleLoaded(league: League): Job? {
        // Priwin Picks never settles: it shows the results that come in the data pack
        if (com.predictengines.app.BuildConfig.LITE) return null
        if (!settling.compareAndSet(false, true)) return null
        return viewModelScope.launch {
            try {
                val st = _state.value
                val since = st.autoSettleFrom.ifBlank { repo.autoSettleFrom() }
                val now = java.time.LocalDateTime.now()
                val todo = st.fixtures.filter { fx ->
                    val h = fx.home; val a = fx.away
                    h != null && a != null && fx.fixture.date.isNotBlank() && fx.fixture.date >= since &&
                        DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now) &&
                        st.scores.containsKey(scoreKey(fx.fixture.date, h, a))
                }
                if (todo.isEmpty()) return@launch
                step("${league.name} · settling ${todo.size} played ${if (todo.size == 1) "game" else "games"}")
                val changed = withContext(Dispatchers.IO) {
                    val settled = extrasStore.loadSettled().toMutableMap()
                    val marks = _state.value.marks.toMutableMap()
                    var did = 0
                    for (fx in todo) {
                        val h = fx.home ?: continue
                        val a = fx.away ?: continue
                        val m = st.scores[scoreKey(fx.fixture.date, h, a)] ?: continue
                        val key = fixtureKey(league.id, fx.fixture.date, h, a)
                        val x = effectiveExtras(st.extras[key], m)
                        val sig = settleSignature(m.homeGoals, m.awayGoals, x)
                        if (settled[key] == sig) continue
                        settleOne(league, fx.fixture.date, h, a, m.homeGoals, m.awayGoals, x, marks)
                        settled[key] = sig
                        did++
                    }
                    if (did > 0) {
                        results.save(marks.values)
                        extrasStore.saveSettled(settled)
                    }
                    did to marks.toMap()
                }
                if (changed.first > 0) {
                    lastSettledCount = changed.first
                    _state.update { it.copy(marks = changed.second) }
                    postMessage("Settled ${changed.first} played ${if (changed.first == 1) "game" else "games"} from your matches file")
                    step("${league.name} · ticking results and updating predictions")
                    reloadKeepingView(league).join()
                }
            } finally {
                settling.set(false)
            }
        }
    }

    /**
     * Settles the played games of EVERY league from its matches file (what opening each league does), one after another,
     * then says how many were settled and which played games still wait, and why.
     */
    fun settleAllLeagues(onlyId: String? = null) {
        if (_state.value.settleAllBusy) return
        val original = _state.value.selected
        val leagues = _state.value.leagues.filter { onlyId == null || it.id == onlyId }
        if (leagues.isEmpty()) return
        _state.update { it.copy(settleAllBusy = true, settleProgress = 0f, settleAllNote = "Starting…", settleAllSummary = emptyList()) }
        viewModelScope.launch {
            var total = 0
            val lines = ArrayList<String>()
            var noScore = 0; var noName = 0; var tooOld = 0
            val since = _state.value.autoSettleFrom.ifBlank { repo.autoSettleFrom() }
            try {
                for ((i, league) in leagues.withIndex()) {
                    _state.update { it.copy(settleProgress = if (leagues.size == 1) -1f else i.toFloat() / leagues.size, settleAllNote = "${league.name} · settling… (${i + 1} of ${leagues.size})", selected = league, openFixtureId = null, fixtureAnalysis = null, manualAnalysis = null, manualError = null) }
                    lastSettledCount = 0
                    load(league, resetTeams = false, fresh = true, awaitSettle = true).join()
                    val did = lastSettledCount
                    total += did
                    val st = _state.value
                    if (st.selected?.id != league.id) continue
                    val settled = withContext(Dispatchers.IO) { extrasStore.loadSettled() }
                    val now = java.time.LocalDateTime.now()
                    var a = 0; var b = 0; var c = 0
                    for (fx in st.fixtures) {
                        if (fx.fixture.date.isBlank() || !DateUtils.isPlayed(fx.fixture.date, fx.fixture.time, now)) continue
                        if (fx.fixture.date < since) { c++; continue }
                        val h = fx.home; val aw = fx.away
                        if (h == null || aw == null) { b++; continue }
                        val m = st.scores[scoreKey(fx.fixture.date, h, aw)]
                        if (m == null) { a++; continue }
                        val key = fixtureKey(league.id, fx.fixture.date, h, aw)
                        val sig = settleSignature(m.homeGoals, m.awayGoals, effectiveExtras(st.extras[key], m))
                        if (settled[key] != sig) a++ // has a score but did not settle: counted as waiting
                    }
                    noScore += a; noName += b; tooOld += c
                    if (did > 0 || a > 0 || b > 0) lines += "${league.name}: $did settled" + (if (a + b > 0) " · ${a + b} waiting" else "")
                }
            } finally {
                original?.let { o -> _state.update { it.copy(selected = o) }; load(o, resetTeams = false) }
                val head = "$total played ${if (total == 1) "game" else "games"} settled in " + (if (leagues.size == 1) leagues[0].name else "${leagues.size} leagues")
                val wait = ArrayList<String>()
                if (noScore > 0) wait += "$noScore waiting for a score (not in the matches file yet)"
                if (noName > 0) wait += "$noName with a team name that doesn't match the matches file (link the names in Data)"
                if (tooOld > 0) wait += "$tooOld before the counting date $since (left alone on purpose)"
                _state.update { it.copy(settleAllBusy = false, settleProgress = 1f, settleAllNote = "", settleAllSummary = listOf(head) + wait + lines) }
            }
        }
    }

    fun setAutoSettleFrom(date: String) {
        repo.setAutoSettleFrom(date)
        _state.update { it.copy(autoSettleFrom = date) }
        postMessage("Played games from $date on are settled automatically")
        _state.value.selected?.let { autoSettleLoaded(it) }
    }

    // ---- backup & restore ------------------------------------------------------------------

    /** Saves an automatic backup to Downloads/Priwin when the last one is over 20 hours old (or [force]). */
    fun autoBackupIfDue(force: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            if (force || System.currentTimeMillis() - backup.autoBackupAt() > 20L * 3600_000L) backup.autoBackup()
        }
    }

    fun backupTo(uri: Uri, pack: Boolean = false) {
        viewModelScope.launch {
            val n = withContext(Dispatchers.IO) {
                try {
                    // Priwin decides each list's 50 games for Priwin Picks when the pack is made
                    if (pack) { recordCopies(); com.predictengines.app.data.PackStamp.write(); com.predictengines.app.ui.lite.PublishedTop.refresh(_state.value); com.predictengines.app.data.SlipSnapshots.autoSave(_state.value); com.predictengines.app.data.CustomLists.publish() }
                    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use { backup.write(it, forPack = pack) }
                } catch (e: Exception) {
                    null
                }
            }
            postMessage(if (n != null) "Backup saved ($n files)" else "Couldn't save the backup")
        }
    }

    /** Re-reads everything a restore (or a data pack) replaced, then reopens the last league. */
    private suspend fun reloadAfterRestore() {
                    val links = withContext(Dispatchers.IO) { linksStore.load() }
                    TeamMatcher.setUserLinks(links.map { it.a to it.b })
                    val leagues = withContext(Dispatchers.IO) { repo.leagues() }
                    kotlinx.coroutines.yield()
                    val marks = withContext(Dispatchers.IO) { results.load() }
                    val extras = withContext(Dispatchers.IO) { extrasStore.loadExtras() }
                    savedPlayers = withContext(Dispatchers.IO) { playersStore.load() }
                    kotlinx.coroutines.yield()
                    com.predictengines.app.data.FlexPlan.loadSaved()
                    com.predictengines.app.data.SlipLayout.loadSaved()
                    kotlinx.coroutines.yield()
                    com.predictengines.app.ui.lite.PublishedTop.loadSaved()
                    kotlinx.coroutines.yield()
                    com.predictengines.app.data.SlipOdds.loadSaved()
                    com.predictengines.app.data.SlipCodes.loadSaved()
                    com.predictengines.app.data.PackStamp.loadSaved()
                    com.predictengines.app.data.SlipSharing.loadSaved()
                    kotlinx.coroutines.yield()
                    com.predictengines.app.data.SlipSnapshots.loadSaved()
                    com.predictengines.app.data.FixtureTimes.loadSaved()
                    com.predictengines.app.data.CustomLists.loadSaved()
                    loadCustomChoices()
                    invalidateCache()
                    val r_listPicks = withContext(Dispatchers.IO) { listPicks.load().values.toList() }
                    val r_autoSettleFrom = withContext(Dispatchers.IO) { repo.autoSettleFrom() }
                    val r_bestOnlyLists = withContext(Dispatchers.IO) { repo.bestOnlyLists() }
                    val r_captainBans = withContext(Dispatchers.IO) { repo.captainBans() }
                    val r_duplicateLeagues = withContext(Dispatchers.IO) { repo.duplicateLeagues() }
                    val r_hiddenLeagues = withContext(Dispatchers.IO) { repo.hiddenLeagues() }
                    val r_kryptoModes = withContext(Dispatchers.IO) { repo.kryptoModes() }
                    val r_listChoiceNotes = withContext(Dispatchers.IO) { repo.listChoiceNotes() }
                    val r_listChoices = withContext(Dispatchers.IO) { repo.listChoices() }
                    val r_liteListModes = withContext(Dispatchers.IO) { repo.liteListModes() }
                    val r_loadCaptainConfig = withContext(Dispatchers.IO) { repo.loadCaptainConfig() }
                    val r_loadKryptoConfig = withContext(Dispatchers.IO) { repo.loadKryptoConfig() }
                    val r_loadLokiConfig = withContext(Dispatchers.IO) { repo.loadLokiConfig() }
                    val r_loadTrendConfig = withContext(Dispatchers.IO) { repo.loadTrendConfig() }
                    val r_postponed = withContext(Dispatchers.IO) { repo.postponed() }
                    _state.update { it.copy(players = savedPlayers.players, answeredReds = savedPlayers.answered, news = savedPlayers.news, leagues = leagues, kryptoModes = r_kryptoModes, liteListModes = r_liteListModes, listChoices = r_listChoices, listChoiceNotes = r_listChoiceNotes, kryptoConfig = r_loadKryptoConfig, lokiConfig = r_loadLokiConfig, hiddenLeagues = r_hiddenLeagues, duplicateLeagues = r_duplicateLeagues, marks = marks, nameLinks = links, extras = extras, autoSettleFrom = r_autoSettleFrom, listEntries = r_listPicks, cpBans = r_captainBans, cpConfig = r_loadCaptainConfig, trendConfig = r_loadTrendConfig, postponed = r_postponed, bestOnly = r_bestOnlyLists, packAt = backup.packTime()) }
                    val start = leagues.firstOrNull { it.id == repo.lastLeagueId() } ?: leagues.first()
                    selectLeague(start.id)
    }

    /** Priwin Picks: checks the data pack link and installs a newer pack. [force] downloads even if nothing seems to have changed. */
    fun clearCelebration() { _state.update { it.copy(packCelebration = null) } }

    fun updatePack(force: Boolean = false, quick: Boolean = false, manual: Boolean = false) {
        if (_state.value.packChecking || (quick && quickPackBusy)) return
        viewModelScope.launch {
            if (quick) quickPackBusy = true else _state.update { it.copy(packChecking = true) }
            // first launch: the pack bundled with the app, then the newest one online
            if (withContext(Dispatchers.IO) { packUpdater.installStarter() }) reloadAfterRestore()
            val r = withContext(Dispatchers.IO) { packUpdater.update(com.predictengines.app.BuildConfig.PACK_URL, force, if (quick) 45_000L else if (manual) 0L else 30 * 60_000L) }
            when (r) {
                is com.predictengines.app.data.PackUpdater.Result.Updated -> {
                    reloadAfterRestore()
                    run {
                        val cel = com.predictengines.app.reminders.PackWatch.celebration(getApplication<Application>(), com.predictengines.app.data.PackStamp.week, com.predictengines.app.data.PackStamp.part)
                        if (cel != null) _state.update { it.copy(packCelebration = cel) } else postMessage("Picks updated")
                    }
                }
                is com.predictengines.app.data.PackUpdater.Result.UpToDate -> if (force) postMessage("You already have the latest data")
                is com.predictengines.app.data.PackUpdater.Result.NoSource -> if (force) postMessage("No data link is set in this build")
                // a background check that fails stays silent; only a check the person asked for says so
                is com.predictengines.app.data.PackUpdater.Result.Failed -> if (manual || force) postMessage(r.message)
                is com.predictengines.app.data.PackUpdater.Result.Skipped -> {}
            }
            quickPackBusy = false
            _state.update { it.copy(packChecking = false, packAt = backup.packTime()) }
        }
    }

    private var quickPackBusy = false

    fun restoreFrom(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    getApplication<Application>().contentResolver.openInputStream(uri)?.use { backup.restore(it) }
                        ?: BackupManager.Restored.Failed("Couldn't open that file.")
                } catch (e: Exception) {
                    BackupManager.Restored.Failed("Couldn't read that file.")
                }
            }
            when (result) {
                is BackupManager.Restored.Failed -> postMessage(result.message)
                is BackupManager.Restored.Ok -> {
                    reloadAfterRestore()
                    postMessage("Backup restored (${result.files} files)")
                }
            }
        }
    }

    // ---- stats editor ----------------------------------------------------------------------

    fun editStat(row: StatRow, value: Double, games: Int) = statsChange("Updated ${row.team} · ${row.market}") { repo.editStatRow(row, value, games) }

    fun addStat(row: StatRow) = statsChange("Added ${row.team} · ${row.market}") { repo.addStatRow(row) }

    fun deleteStats(rows: List<StatRow>) =
        statsChange(if (rows.size == 1) "Deleted ${rows[0].team} · ${rows[0].market}" else "Deleted ${rows.size} records") { repo.deleteStatRows(rows) }

    private fun statsChange(message: String, block: () -> Unit) {
        val league = _state.value.selected ?: return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { block() }
            postMessage(message)
            reloadKeepingView(league)
        }
    }

    fun exportStats(uri: Uri) = export(uri) { repo.statsCsv() }

    fun exportMatches(uri: Uri) {
        val league = _state.value.selected ?: return
        export(uri) { repo.matchesCsv(league) }
    }

    private fun export(uri: Uri, text: () -> String) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) { repo.writeTo(uri, text()) }
            postMessage(if (ok) "File saved" else "Couldn't save the file")
        }
    }

    private fun analyze(
        home: String,
        away: String,
        kickoff: String?,
        date: String = "",
        forFixture: Boolean = false
    ): Analysis {
        val m = if (forFixture) matchesBefore(matches, date) else matches
        val league = _state.value.selected?.id.orEmpty()
        val statRows = if (forFixture) statsAsOf(league, date, home, away, stats, ledger) else stats
        val brymo = BrymoEngine.predict(home, away, m)
        val poisson = PoissonEngine.predict(home, away, m)
        val statsResult = StatsEngine.predict(home, away, statRows)
        val consensus = ConsensusEngine.compute(home, away, brymo, poisson, statsResult, DETAIL_MAX_PICKS)
        return Analysis(
            homeTeam = home,
            awayTeam = away,
            kickoff = kickoff,
            brymo = brymo,
            poisson = poisson,
            homeStats = TeamStatsEngine.stats(home, m),
            awayStats = TeamStatsEngine.stats(away, m),
            stats = statsResult,
            consensus = consensus,
            modelBest = ConsensusEngine.modelBest(home, away, brymo, poisson, statsResult),
            date = date,
            trackable = if (forFixture) {
                ConsensusEngine.trackable(home, away, brymo, poisson, statsResult, consensus)
            } else emptyList()
        )
    }

    private companion object {
        const val DETAIL_MAX_PICKS = 5
    }
}

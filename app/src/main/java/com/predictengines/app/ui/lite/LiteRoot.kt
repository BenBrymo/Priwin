package com.predictengines.app.ui.lite

import android.app.Activity
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.predictengines.app.ui.components.AppCard
import com.predictengines.app.ui.components.LocalKeyPlayers
import com.predictengines.app.ui.components.PillChip
import com.predictengines.app.ui.components.PrimaryButton
import com.predictengines.app.ui.screens.FixturesScreen
import com.predictengines.app.ui.theme.DeepSpace
import com.predictengines.app.ui.theme.DrawAmber
import com.predictengines.app.ui.theme.IndigoPrimary
import com.predictengines.app.ui.theme.MidnightSurface
import com.predictengines.app.ui.theme.TextMuted
import com.predictengines.app.ui.theme.TextPrimary
import com.predictengines.app.ui.theme.TextSecondary
import com.predictengines.app.viewmodel.AppViewModel

private enum class LiteTab(val label: String, val icon: ImageVector, val iconOff: ImageVector) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    SLIPS("Slips", Icons.Filled.ConfirmationNumber, Icons.Outlined.ConfirmationNumber),
    BUILD("Build", Icons.Filled.Shuffle, Icons.Outlined.Shuffle),
    BETS("Bets", Icons.Filled.Bookmarks, Icons.Outlined.Bookmarks),
    LEAGUES("Leagues", Icons.Filled.SportsSoccer, Icons.Outlined.SportsSoccer),
    ABOUT("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

private fun ageConfirmed(ctx: Context) = ctx.getSharedPreferences("lite", Context.MODE_PRIVATE).getBoolean("age_ok", false)

private fun introSeen(ctx: Context) = ctx.getSharedPreferences("lite", Context.MODE_PRIVATE).getBoolean("intro_done", false)

private fun markIntroSeen(ctx: Context) { ctx.getSharedPreferences("lite", Context.MODE_PRIVATE).edit().putBoolean("intro_done", true).apply() }

private fun confirmAge(ctx: Context) { ctx.getSharedPreferences("lite", Context.MODE_PRIVATE).edit().putBoolean("age_ok", true).apply() }

/** Priwin Picks: the simple app for people who want predictions and slips. */
@Composable
fun LiteRoot(vm: AppViewModel) {
    val ctx = LocalContext.current
    var adult by remember { mutableStateOf(ageConfirmed(ctx)) }
    if (!adult) {
        Column(
            Modifier.fillMaxSize().background(DeepSpace).padding(24.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text("Priwin Picks", style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Spacer(Modifier.height(12.dp))
            Text(
                "This app shows football predictions and ready-made slips for people who bet. It does not take bets, and no pick is guaranteed to win. " +
                    "You must be 18 or older to use it. Only bet what you can afford to lose.",
                style = MaterialTheme.typography.bodyLarge, color = TextSecondary
            )
            Spacer(Modifier.height(20.dp))
            PrimaryButton(text = "I am 18 or older", onClick = { confirmAge(ctx); adult = true }, modifier = Modifier.fillMaxWidth())
            TextButton(onClick = { (ctx as? Activity)?.finish() }, modifier = Modifier.fillMaxWidth()) {
                Text("I am under 18 (close the app)", color = TextMuted)
            }
        }
        return
    }

    val state by vm.state.collectAsState()
    com.predictengines.app.ui.screens.StakePlanPrompt(state)
    com.predictengines.app.ui.screens.ReleaseNotesPrompt()
    val insights = rememberLiteInsights(state)
    val mixer = remember { MixerState() }
    var intro by remember { mutableStateOf(!introSeen(ctx)) }
    fun endIntro() { markIntroSeen(ctx); intro = false }
    var tabIndex by rememberSaveable { mutableIntStateOf(LiteTab.HOME.ordinal) }
    // Leagues is no longer a tab: it only hosts a game's analysis, and Back returns to where the pick was opened
    var backTab by rememberSaveable { mutableIntStateOf(LiteTab.HOME.ordinal) }
    fun closeAnalysis() { vm.closeFixture(); tabIndex = backTab }
    fun openAnalysis(p: com.predictengines.app.data.TopPick) {
        backTab = tabIndex.takeIf { it != LiteTab.LEAGUES.ordinal } ?: backTab
        vm.openTopPick(p) { tabIndex = backTab }
        tabIndex = LiteTab.LEAGUES.ordinal
    }
    val tab = LiteTab.entries[tabIndex.coerceIn(0, LiteTab.entries.size - 1)]
    androidx.compose.runtime.SideEffect { com.predictengines.app.data.PremiumLite.goSettings = { tabIndex = LiteTab.ABOUT.ordinal } }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        val msg = state.message
        if (msg != null) {
            snackbar.showSnackbar(msg)
            vm.consumeMessage()
        }
    }
    // look for a newer data pack whenever the app opens
    LaunchedEffect(Unit) { vm.updatePack() }
    // while the app is open and on screen, look for a new pack every minute (the check only asks "did it change?")
    val packOwner = LocalContext.current as? androidx.lifecycle.LifecycleOwner
    LaunchedEffect(packOwner) {
        packOwner?.lifecycle?.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) { kotlinx.coroutines.delay(60_000); vm.updatePack(quick = true) }
        }
    }
    state.packCelebration?.let { PackCelebration(it, onClose = { vm.clearCelebration() }) }

    val detailOpen = tab == LiteTab.LEAGUES && state.openFixtureId != null
    BackHandler(enabled = intro) { endIntro() }
    BackHandler(enabled = tab == LiteTab.LEAGUES) { closeAnalysis() }
    BackHandler(enabled = tab != LiteTab.LEAGUES && tabIndex != LiteTab.HOME.ordinal) { tabIndex = LiteTab.HOME.ordinal }

    com.predictengines.app.ui.components.ProvideClock {
        CompositionLocalProvider(
            LocalKeyPlayers provides state.players,
            com.predictengines.app.ui.screens.LocalCaptainBans provides state.cpBans,
            com.predictengines.app.ui.screens.LocalCaptainLeague provides state.selected?.id.orEmpty()
        ) {
            CompositionLocalProvider(
                com.predictengines.app.ui.screens.LocalBetActions provides com.predictengines.app.ui.screens.BetActions(state.bets.map { it.id }.toSet(), vm::toggleBet)
            ) {
            Box(Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = DeepSpace,
                snackbarHost = { SnackbarHost(snackbar) },
                bottomBar = {
                    NavigationBar(containerColor = Color(0xFF0A0A0A), tonalElevation = 0.dp) {
                        LiteTab.entries.filter { it != LiteTab.ABOUT && it != LiteTab.LEAGUES }.forEach { t ->
                            val shownTab = if (tab == LiteTab.LEAGUES) LiteTab.entries[backTab] else tab
                            val on = t == shownTab || (t == LiteTab.HOME && shownTab == LiteTab.ABOUT)
                            NavigationBarItem(
                                selected = on,
                                onClick = { tabIndex = t.ordinal },
                                icon = { Icon(if (on) t.icon else t.iconOff, contentDescription = t.label) },
                                label = { Text(t.label) },
                                alwaysShowLabel = true,
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = TextPrimary, selectedTextColor = TextPrimary, indicatorColor = Color.Transparent,
                                    unselectedIconColor = TextMuted, unselectedTextColor = TextMuted
                                )
                            )
                        }
                    }
                }
            ) { inner: PaddingValues ->
                Column(Modifier.fillMaxSize().background(DeepSpace).padding(inner)) {
                    if (tab != LiteTab.HOME && tab != LiteTab.LEAGUES) Spacer(Modifier.height(8.dp))
                    AnimatedContent(
                        targetState = tab,
                        transitionSpec = { (fadeIn(tween(220, delayMillis = 60)) + slideInVertically(tween(260)) { it / 24 }) togetherWith fadeOut(tween(120)) },
                        label = "liteTab",
                        modifier = Modifier.fillMaxSize()
                    ) { t ->
                        Box(Modifier.fillMaxSize()) {
                            when (t) {
                                LiteTab.HOME -> LiteHomeScreen(
                                    state, insights,
                                    onOpenPick = { openAnalysis(it) },
                                    onSlips = { tabIndex = LiteTab.SLIPS.ordinal },
                                    onSingles = {},
                                    onAbout = { tabIndex = LiteTab.ABOUT.ordinal },
                                    onBuild = { tabIndex = LiteTab.BUILD.ordinal }
                                )
                                LiteTab.SLIPS -> LockedGate(Modifier.fillMaxSize()) { LiteSlipsScreen(state, insights, onOpenPick = { openAnalysis(it) }) }
                                LiteTab.BUILD -> LockedGate(Modifier.fillMaxSize()) { LiteBuilderScreen(state, insights, mixer, onOpenPick = { openAnalysis(it) }) }
                                LiteTab.BETS -> LiteBetsScreen(state, onMoney = vm::setBetMoney, onRemove = vm::removeBet, onRemoveLeg = vm::removeBetLeg, onCombine = vm::combineBets, onUndo = vm::undoBets, onOpenSlips = { tabIndex = LiteTab.SLIPS.ordinal })
                                LiteTab.LEAGUES -> if (state.openFixtureId == null) {
                                    // the game is still opening: show a blank wait, never the league's fixtures list
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                                } else FixturesScreen(
                                    state = state,
                                    onOpen = vm::openFixture,
                                    onClose = { closeAnalysis() },
                                    onGoToData = { tabIndex = LiteTab.ABOUT.ordinal },
                                    onMark = vm::setMark,
                                    onLink = vm::linkNames,
                                    onOpenTopPick = vm::openTopPick,
                                    onSaveScore = { id, h, a, x -> vm.saveScore(id, h, a, x) },
                                    onRemoveScore = vm::removeScore,
                                    onSaveScores = vm::saveScores,
                                    scoreHints = vm::scoreHints
                                )
                                LiteTab.ABOUT -> LiteSettingsScreen(state, onCheck = { vm.updatePack(manual = true) })
                            }
                        }
                    }
                }
            }
            LiteLoader(ready = !state.topPicksLoading)
            if (intro) LiteOnboarding(onDone = { endIntro() })
            }
            }
        }
    }
}

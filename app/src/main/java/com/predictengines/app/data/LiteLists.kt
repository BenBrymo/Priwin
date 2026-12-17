package com.predictengines.app.data

import com.predictengines.app.viewmodel.AppUiState

/** Which lists Priwin Picks shows. Chosen in Pro (Data tab), carried to Priwin Picks inside the data pack. */
object LiteLists {
    enum class Mode(val label: String) { AUTO("Automatic"), ALWAYS("Always show"), NEVER("Never show") }

    /** Every list that can be shown, as (name on screen, saved source name). */
    val ALL: List<Pair<String, String>> = listOf(
        "Best mix" to ListPicksStore.TRENDS,
        "Top 20" to ListPicksStore.TOP,
        "Handicap" to ListPicksStore.HANDICAP,
        "Goals mix" to ListPicksStore.GOALSMIX,
        "Win or Draw" to ListPicksStore.WINDRAW,
        "Over 1.5" to ListPicksStore.OVER15,
        "Loki" to ListPicksStore.LOKI,
        "Corners" to ListPicksStore.KORNERS,
        "Cards" to ListPicksStore.CARDS,
        "Booking points" to ListPicksStore.BOOKINGS,
        "Over 2.5" to ListPicksStore.OVER25,
        "GG" to ListPicksStore.GG,
        "Under 3.5" to ListPicksStore.UNDER35,
        "Under 2.5" to ListPicksStore.UNDER25,
        "1H Under 2.5" to ListPicksStore.H1U25,
        "Team 1-3 goals" to ListPicksStore.TEAM13
    )

    /** The lists that were shown before this choice existed: they stay automatic (shown when their slips earn a place). */
    val DEFAULT_AUTO = setOf(ListPicksStore.TRENDS, ListPicksStore.HANDICAP)

    const val TAG = "Small stake only"
    const val TAG_NOTE = "This list hasn't proven itself yet."

    fun mode(state: AppUiState, source: String): Mode =
        state.liteListModes[source]?.let { runCatching { Mode.valueOf(it) }.getOrNull() } ?: Mode.AUTO

    /** Lists that take part in the automatic check: the original three, or any list set to Always show. */
    fun candidates(state: AppUiState): List<String> =
        ALL.map { it.second }.filter { s ->
            when (mode(state, s)) { Mode.NEVER -> false; Mode.ALWAYS -> true; Mode.AUTO -> s in DEFAULT_AUTO }
        }

    fun label(source: String) = ALL.firstOrNull { it.second == source }?.first ?: source

    fun picksOf(state: AppUiState, source: String): List<TopPick> = when (source) {
        ListPicksStore.TRENDS -> state.trendPicks
        ListPicksStore.TOP -> state.topPicks
        ListPicksStore.HANDICAP -> if (com.predictengines.app.BuildConfig.LITE && PremiumLite.useEarly()) PremiumLite.tops else state.handicapPicks
        ListPicksStore.OVER15 -> state.over15Picks
        ListPicksStore.LOKI -> state.lokiPicks
        ListPicksStore.CORNERS -> state.cornerPicks
        ListPicksStore.TEAMC65 -> state.teamCornerPicks
        ListPicksStore.KORNERS -> state.kornerPicks
        ListPicksStore.CARDS -> state.cardPicks
        ListPicksStore.BOOKINGS -> state.bookingPicks
        ListPicksStore.UNDER35 -> state.totalCornerPicks
        ListPicksStore.OVER25 -> state.over25Picks
        ListPicksStore.GG -> state.ggPicks
        ListPicksStore.WINDRAW -> state.winDrawPicks
        ListPicksStore.GOALSMIX -> GoalsMix.merge(state.over15Picks, state.over25Picks, state.under25Picks)
        ListPicksStore.UNDER25 -> state.under25Picks
        ListPicksStore.H1U15 -> state.h1u15Picks
        ListPicksStore.H1U25 -> state.h1u25Picks
        ListPicksStore.H1O05 -> state.h1o05Picks
        ListPicksStore.H2O05 -> state.h2o05Picks
        ListPicksStore.TEAM13 -> state.teamGoalPicks
        else -> if (CustomLists.isCopy(source)) CustomLists.byId(source)?.let { CustomLists.picksOf(state, it) }.orEmpty() else emptyList()
    }
}

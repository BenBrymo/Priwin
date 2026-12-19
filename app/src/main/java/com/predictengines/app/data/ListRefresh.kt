package com.predictengines.app.data

/** Set by the view model: works every league and every week of every list out again from the files. */
object ListRefresh {
    var run: (() -> Unit)? = null
    /** Looks for the results of these played games in the matches files (and your typed scores), and settles the ones found. */
    var check: ((List<TopPick>) -> Unit)? = null
    /** Same as [check], for games described only by league, date and names. */
    var checkRefs: ((List<GameRef>) -> Unit)? = null
}

class GameRef(val leagueId: String, val date: String, val home: String, val away: String)

package com.predictengines.app.data

/** Set by the view model: works every league and every week of every list out again from the files. */
object ListRefresh {
    var run: (() -> Unit)? = null
    /** Looks for the results of these played games in the matches files (and your typed scores), and settles the ones found. */
    var check: ((List<TopPick>) -> Unit)? = null
}

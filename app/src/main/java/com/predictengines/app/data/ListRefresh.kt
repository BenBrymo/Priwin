package com.predictengines.app.data

/** Set by the view model: works every league and every week of every list out again from the files. */
object ListRefresh {
    var run: (() -> Unit)? = null
}

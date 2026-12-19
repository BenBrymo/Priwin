package com.predictengines.app.data

/** Set by the Priwin home: opens the results screen of a league (used by the "Results needed" notice in the lists). */
object ResultsNeeded {
    var open: ((String) -> Unit)? = null
}

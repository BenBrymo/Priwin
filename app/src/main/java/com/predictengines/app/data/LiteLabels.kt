package com.predictengines.app.data

/** Plain-language labels for Priwin Picks: no model jargon, just how strong a pick is and why. */
object LiteLabels {
    enum class Grade(val label: String) { STRONG("Strong"), GOOD("Good"), RISKY("Risky") }

    /**
     * Strong: this kind of pick has landed 65%+ in the record (and held up after allowing for few picks).
     * Good: 55%+. Risky: below that. A pick with no record yet is Good only when the models are very confident.
     */
    fun grade(tp: TopPick): Grade {
        val p = tp.pick
        return when {
            p.hit > 0 -> if (p.hit >= 65 && p.hitSafe >= 50) Grade.STRONG else if (p.hit >= 55) Grade.GOOD else Grade.RISKY
            p.backers.isNotEmpty() && p.averageConfidence >= 75 -> Grade.GOOD
            else -> Grade.RISKY
        }
    }

    /** The pick's name without the technical reasons. */
    /** Priwin Picks shows "Man United +2" instead of "Man United +2 Handicap Likely". */
    fun clean(s: String): String = if (com.predictengines.app.BuildConfig.LITE) s.replace(" +2 Handicap Likely", " +2").replace(" Handicap Likely", "") else s
    fun pickName(tp: TopPick): String = clean(tp.pick.label.substringBefore(" · "))

    /** One short plain line under a pick, no numbers. */
    fun why(tp: TopPick): String = when (grade(tp)) {
        Grade.STRONG -> "One of our most reliable kinds of pick"
        Grade.GOOD -> "A solid pick"
        Grade.RISKY -> "A bit of a gamble"
    }

    /** A slip's outlook as a tag instead of a percentage ([chance] is every pick landing, 0-100). */
    fun slipTag(chance: Double?): String = when {
        chance == null -> "New picks"
        chance >= 10.0 -> "Safer slip"
        chance >= 4.0 -> "Balanced"
        else -> "Long shot"
    }
}

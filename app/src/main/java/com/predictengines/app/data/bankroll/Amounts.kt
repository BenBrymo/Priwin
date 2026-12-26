package com.predictengines.app.data.bankroll

import java.math.BigDecimal
import java.math.RoundingMode

/** Money in the bankroll ledger is a whole number of hundredths, so sums never drift. No currency is attached. */
object Amounts {
    /** Far above anything the stake field can hold, and far below where Long sums could overflow. */
    const val MAX = 1_000_000_000_000_000L

    /** A stake or amount held as a Double (as bets store it), in hundredths; null if it is not a usable amount. */
    fun fromDouble(value: Double): Long? {
        if (value.isNaN() || value.isInfinite() || value < 0) return null
        return rounded(BigDecimal.valueOf(value).movePointRight(2))
    }

    /** What a stake pays back at decimal odds (stake included), rounded half up to a hundredth. */
    fun atOdds(stake: Long, odds: Double): Long? {
        if (stake < 0 || odds.isNaN() || odds.isInfinite() || odds < 0) return null
        return rounded(BigDecimal.valueOf(stake).multiply(BigDecimal.valueOf(odds)))
    }

    private fun rounded(v: BigDecimal): Long? {
        val r = v.setScale(0, RoundingMode.HALF_UP)
        return if (r > BigDecimal.valueOf(MAX)) null else r.toLong()
    }
}

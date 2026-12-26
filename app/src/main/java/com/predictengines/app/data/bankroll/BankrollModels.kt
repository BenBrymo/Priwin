package com.predictengines.app.data.bankroll

/** One bet as it is known to the ledger: the app's bet id plus the time it was added, so re-adding a slip is a new bet. */
data class BetKey(val betId: String, val addedAt: Long) {
    override fun toString() = "$addedAt|$betId"
}

/** One pick as it stood when the entry was written; [result] is null while it had no verdict. */
data class PickSnapshot(
    val markId: String, val home: String, val away: String, val label: String,
    val day: String, val time: String, val result: Boolean?
)

/** Enough of a bet to explain a transaction after the bet itself has been removed. */
data class BetSnapshot(val key: BetKey, val title: String, val flex: Int, val picks: List<PickSnapshot>)

/** How a settled bet ended. SETTLED = closed by hand with an amount that is none of the others. */
enum class Outcome { WON, CLOSE, LOST, REFUNDED, SETTLED }

enum class Method { AUTOMATIC, MANUAL }

/** The money facts of a settlement, or of a correction to it. [actualReturn] is everything paid back, stake included. */
data class SettlementRecord(
    val outcome: Outcome,
    val stake: Long,
    val odds: Double?,
    val actualReturn: Long,
    /** The settlement date, yyyy-MM-dd. */
    val day: String,
    val method: Method
) {
    val profitLoss: Long get() = actualReturn - stake
}

enum class EntryType { START, DEPOSIT, WITHDRAWAL, COMMITTED, RELEASED, SETTLEMENT, CORRECTION }

/**
 * One line of the ledger. What [amount] means depends on [type]:
 * START, DEPOSIT, WITHDRAWAL: the sum moved (never negative). COMMITTED, RELEASED: the stake.
 * SETTLEMENT: its profit or loss (signed). CORRECTION: the change to the profit/loss or funds in effect (signed).
 *
 * Entries are only ever added, with one exception: while its bet is unsettled, a COMMITTED entry is updated in place to
 * follow the bet (its stake, picks and results so far).
 */
data class LedgerEntry(
    val id: String,
    val type: EntryType,
    val amount: Long,
    val day: String,
    val createdAt: Long,
    val note: String = "",
    val key: BetKey? = null,
    /** Which life of a bet's commitment this belongs to (1, or more after a release or a reopening). 0 for funds. */
    val cycle: Int = 0,
    val snapshot: BetSnapshot? = null,
    /** On a settlement or a correction of one. A correction with no record put the bet back to "not settled". */
    val record: SettlementRecord? = null,
    /** On a correction: the id of the entry it follows. */
    val corrects: String? = null,
    val revision: Int = 0
)

enum class BudgetPeriod { WEEK, MONTH }

/** [budgetLimit] is Bankroll's own budget, used only when there is no Stake Plan. */
data class BankrollSettings(val startDay: String, val budgetLimit: Long? = null, val budgetPeriod: BudgetPeriod = BudgetPeriod.WEEK)

enum class ReviewKind { EXCLUDED_AT_SETUP, IGNORED_ALREADY_DECIDED, KEPT_RESULT }

/** Something the user decided that must not be asked or posted again. [keptResult] names the rejected new result. */
data class ReviewChoice(val key: BetKey, val kind: ReviewKind, val keptResult: String? = null)

data class Ledger(
    val settings: BankrollSettings? = null,
    val entries: List<LedgerEntry> = emptyList(),
    val choices: List<ReviewChoice> = emptyList()
) {
    val isSetUp: Boolean get() = entries.any { it.type == EntryType.START }
}

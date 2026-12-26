package com.predictengines.app.data.bankroll

/** When something happened, given by the caller so these functions stay pure. */
data class Stamp(val day: String, val at: Long)

enum class Refusal { NOT_SET_UP, ALREADY_SET_UP, BAD_AMOUNT, MORE_THAN_AVAILABLE, ID_IN_USE, NOT_FOUND, SETTLED, NOT_COMMITTED, NOT_SETTLED, EXCLUDED, UNREADABLE, SAVE_FAILED }

/** Every operation returns the ledger to keep: a new one for [Changed], the one it was given otherwise. */
sealed class LedgerResult {
    abstract val ledger: Ledger

    data class Changed(override val ledger: Ledger) : LedgerResult()
    data class Unchanged(override val ledger: Ledger) : LedgerResult()
    data class Refused(override val ledger: Ledger, val why: Refusal) : LedgerResult()
}

/**
 * The only ways the ledger changes. Each one is safe to run again with the same input: it then returns
 * [LedgerResult.Unchanged] (or a refusal) and writes no second commitment, settlement or correction.
 */
object LedgerOps {

    fun start(ledger: Ledger, amount: Long, stamp: Stamp): LedgerResult {
        ledger.entries.firstOrNull { it.type == EntryType.START }?.let {
            return if (it.amount == amount) same(ledger) else refuse(ledger, Refusal.ALREADY_SET_UP)
        }
        if (amount < 0 || amount > Amounts.MAX) return refuse(ledger, Refusal.BAD_AMOUNT)
        val entry = LedgerEntry("start", EntryType.START, amount, stamp.day, stamp.at)
        return LedgerResult.Changed(ledger.copy(settings = ledger.settings ?: BankrollSettings(stamp.day), entries = ledger.entries + entry))
    }

    fun setBudget(ledger: Ledger, limit: Long?, period: BudgetPeriod): LedgerResult {
        val settings = ledger.settings ?: return refuse(ledger, Refusal.NOT_SET_UP)
        if (limit != null && (limit <= 0 || limit > Amounts.MAX)) return refuse(ledger, Refusal.BAD_AMOUNT)
        val next = settings.copy(budgetLimit = limit, budgetPeriod = period)
        return if (next == settings) same(ledger) else LedgerResult.Changed(ledger.copy(settings = next))
    }

    /** [requestId] is made once when the amount sheet opens, so a double tap on Save adds one deposit. */
    fun deposit(ledger: Ledger, requestId: String, amount: Long, stamp: Stamp, note: String = ""): LedgerResult =
        funds(ledger, EntryType.DEPOSIT, requestId, amount, stamp, note)

    fun withdraw(ledger: Ledger, requestId: String, amount: Long, stamp: Stamp, note: String = ""): LedgerResult =
        funds(ledger, EntryType.WITHDRAWAL, requestId, amount, stamp, note)

    private fun funds(ledger: Ledger, type: EntryType, requestId: String, amount: Long, stamp: Stamp, note: String): LedgerResult {
        if (!ledger.isSetUp) return refuse(ledger, Refusal.NOT_SET_UP)
        val id = "f:$requestId"
        ledger.entries.firstOrNull { it.id == id }?.let {
            return if (it.type == type && it.amount == amount) same(ledger) else refuse(ledger, Refusal.ID_IN_USE)
        }
        if (amount <= 0 || amount > Amounts.MAX) return refuse(ledger, Refusal.BAD_AMOUNT)
        if (type == EntryType.WITHDRAWAL && amount > BankrollMath.balances(ledger).available) return refuse(ledger, Refusal.MORE_THAN_AVAILABLE)
        return add(ledger, LedgerEntry(id, type, amount, stamp.day, stamp.at, note))
    }

    /** Changes what a deposit or withdrawal was, by adding the difference; the original stays. [newAmount] 0 cancels it. */
    fun correctFunds(ledger: Ledger, entryId: String, newAmount: Long, stamp: Stamp): LedgerResult {
        val inEffect = BankrollMath.fundsInEffect(ledger, entryId) ?: return refuse(ledger, Refusal.NOT_FOUND)
        if (newAmount < 0 || newAmount > Amounts.MAX) return refuse(ledger, Refusal.BAD_AMOUNT)
        val type = ledger.entries.first { it.id == entryId }.type
        val wanted = if (type == EntryType.WITHDRAWAL) -newAmount else newAmount
        if (wanted == inEffect) return same(ledger)
        var last = entryId
        var revision = 0
        for (e in ledger.entries) if (e.type == EntryType.CORRECTION && e.key == null && e.corrects == last) { last = e.id; revision = e.revision }
        val entry = LedgerEntry(
            "k:$entryId:${revision + 1}", EntryType.CORRECTION, wanted - inEffect, stamp.day, stamp.at,
            corrects = last, revision = revision + 1
        )
        return add(ledger, entry)
    }

    /** Holds [stake] for an unsettled bet, or moves the held amount to a changed stake. */
    fun commit(ledger: Ledger, bet: BetSnapshot, stake: Long, stamp: Stamp): LedgerResult {
        if (!ledger.isSetUp) return refuse(ledger, Refusal.NOT_SET_UP)
        if (stake <= 0 || stake > Amounts.MAX) return refuse(ledger, Refusal.BAD_AMOUNT)
        val key = bet.key
        if (ledger.choices.any { it.key == key && it.kind != ReviewKind.KEPT_RESULT }) return refuse(ledger, Refusal.EXCLUDED)
        if (BankrollMath.currentSettlements(ledger).containsKey(key)) return refuse(ledger, Refusal.SETTLED)
        val held = BankrollMath.openCommitments(ledger)[key]
        if (held != null) {
            if (held.amount == stake && held.snapshot == bet) return same(ledger)
            val moved = held.copy(amount = stake, snapshot = bet)
            return LedgerResult.Changed(ledger.copy(entries = ledger.entries.map { if (it.id == held.id) moved else it }))
        }
        return add(ledger, commitment(ledger, bet, stake, stamp))
    }

    /** Gives a held stake back (the bet was removed or its stake cleared). A settled bet is never touched. */
    fun release(ledger: Ledger, key: BetKey, stamp: Stamp): LedgerResult {
        val held = BankrollMath.openCommitments(ledger)[key] ?: return same(ledger)
        return add(
            ledger,
            LedgerEntry("r:$key:${held.cycle}", EntryType.RELEASED, held.amount, stamp.day, stamp.at, key = key, cycle = held.cycle, snapshot = held.snapshot)
        )
    }

    /**
     * The first settlement of a held stake; [stamp]'s day is the settlement date. An already settled bet is left as it
     * is: changing it takes [correct].
     */
    fun settle(
        ledger: Ledger, key: BetKey, outcome: Outcome, actualReturn: Long, odds: Double?, method: Method, stamp: Stamp,
        bet: BetSnapshot? = null
    ): LedgerResult {
        if (BankrollMath.currentSettlements(ledger).containsKey(key)) return same(ledger)
        val held = BankrollMath.openCommitments(ledger)[key] ?: return refuse(ledger, Refusal.NOT_COMMITTED)
        if (actualReturn < 0 || actualReturn > Amounts.MAX) return refuse(ledger, Refusal.BAD_AMOUNT)
        val record = SettlementRecord(outcome, held.amount, odds, actualReturn, stamp.day, method)
        return add(
            ledger,
            LedgerEntry(
                "s:$key:${held.cycle}", EntryType.SETTLEMENT, record.profitLoss, stamp.day, stamp.at,
                key = key, cycle = held.cycle, snapshot = bet ?: held.snapshot, record = record
            )
        )
    }

    /**
     * Records that a settled bet's money facts are now different. The entry holds new profit/loss minus the profit/loss
     * in effect. An automatic correction never overrides what the user entered by hand.
     */
    fun correct(
        ledger: Ledger, key: BetKey, outcome: Outcome, stake: Long, odds: Double?, actualReturn: Long, method: Method,
        stamp: Stamp, settlementDay: String? = null, bet: BetSnapshot? = null
    ): LedgerResult {
        val now = BankrollMath.currentSettlements(ledger)[key] ?: return refuse(ledger, Refusal.NOT_SETTLED)
        if (method == Method.AUTOMATIC && now.record.method == Method.MANUAL) return same(ledger)
        if (stake <= 0 || stake > Amounts.MAX || actualReturn < 0 || actualReturn > Amounts.MAX) return refuse(ledger, Refusal.BAD_AMOUNT)
        val record = SettlementRecord(outcome, stake, odds, actualReturn, settlementDay ?: now.record.day, method)
        if (record.copy(method = now.record.method) == now.record) return same(ledger)
        return add(ledger, correction(now, record, record.profitLoss - now.record.profitLoss, stamp, bet ?: now.snapshot))
    }

    /** Puts a settled bet back to "not settled": takes its profit/loss out and holds the stake again. */
    fun reopen(ledger: Ledger, key: BetKey, method: Method, stamp: Stamp, bet: BetSnapshot? = null): LedgerResult {
        val now = BankrollMath.currentSettlements(ledger)[key] ?: return same(ledger)
        if (method == Method.AUTOMATIC && now.record.method == Method.MANUAL) return same(ledger)
        val snapshot = bet ?: now.snapshot ?: return refuse(ledger, Refusal.NOT_FOUND)
        val undone = add(ledger, correction(now, null, -now.record.profitLoss, stamp, snapshot)).ledger
        return add(undone, commitment(undone, snapshot, now.record.stake, stamp))
    }

    fun choose(ledger: Ledger, choice: ReviewChoice): LedgerResult {
        if (choice in ledger.choices) return same(ledger)
        val others = ledger.choices.filterNot { it.key == choice.key && it.kind == choice.kind }
        return LedgerResult.Changed(ledger.copy(choices = others + choice))
    }

    private fun commitment(ledger: Ledger, bet: BetSnapshot, stake: Long, stamp: Stamp): LedgerEntry {
        val cycle = 1 + (ledger.entries.filter { it.key == bet.key }.maxOfOrNull { it.cycle } ?: 0)
        return LedgerEntry("c:${bet.key}:$cycle", EntryType.COMMITTED, stake, stamp.day, stamp.at, key = bet.key, cycle = cycle, snapshot = bet)
    }

    private fun correction(now: CurrentSettlement, record: SettlementRecord?, amount: Long, stamp: Stamp, bet: BetSnapshot?) = LedgerEntry(
        "k:${now.key}:${now.cycle}:${now.corrections + 1}", EntryType.CORRECTION, amount, stamp.day, stamp.at,
        key = now.key, cycle = now.cycle, snapshot = bet, record = record, corrects = now.lastEntryId, revision = now.corrections + 1
    )

    private fun add(ledger: Ledger, entry: LedgerEntry) = LedgerResult.Changed(ledger.copy(entries = ledger.entries + entry))
    private fun same(ledger: Ledger) = LedgerResult.Unchanged(ledger)
    private fun refuse(ledger: Ledger, why: Refusal) = LedgerResult.Refused(ledger, why)
}

package com.predictengines.app.data.bankroll

/** [available] is always total minus committed, and may be negative. */
data class Balances(val total: Long, val committed: Long) {
    val available: Long get() = total - committed
}

/** A settled bet with its values in effect: the settlement after any corrections. */
data class CurrentSettlement(
    val key: BetKey,
    val cycle: Int,
    /** The id of the latest entry of the chain, which the next correction follows. */
    val lastEntryId: String,
    val record: SettlementRecord,
    val snapshot: BetSnapshot?,
    val corrections: Int
)

data class Performance(val staked: Long, val returned: Long, val count: Int) {
    val profitLoss: Long get() = returned - staked
}

/** Sums over the ledger. Pure: nothing here reads the clock, the phone or the bets. */
object BankrollMath {

    fun balances(ledger: Ledger): Balances {
        var total = 0L
        for (e in ledger.entries) total = Math.addExact(
            total,
            when (e.type) {
                EntryType.START, EntryType.DEPOSIT, EntryType.SETTLEMENT, EntryType.CORRECTION -> e.amount
                EntryType.WITHDRAWAL -> -e.amount
                EntryType.COMMITTED, EntryType.RELEASED -> 0L
            }
        )
        return Balances(total, openCommitments(ledger).values.fold(0L) { sum, e -> Math.addExact(sum, e.amount) })
    }

    /** The stake still held for each unsettled bet. */
    fun openCommitments(ledger: Ledger): Map<BetKey, LedgerEntry> {
        val open = LinkedHashMap<BetKey, LedgerEntry>()
        for (e in ledger.entries) {
            val key = e.key ?: continue
            when (e.type) {
                EntryType.COMMITTED -> open[key] = e
                EntryType.RELEASED, EntryType.SETTLEMENT -> open.remove(key)
                else -> {}
            }
        }
        return open
    }

    fun currentSettlements(ledger: Ledger): Map<BetKey, CurrentSettlement> {
        val now = LinkedHashMap<BetKey, CurrentSettlement>()
        for (e in ledger.entries) {
            val key = e.key ?: continue
            if (e.type == EntryType.SETTLEMENT) {
                e.record?.let { now[key] = CurrentSettlement(key, e.cycle, e.id, it, e.snapshot, 0) }
            } else if (e.type == EntryType.CORRECTION) {
                val before = now[key] ?: continue
                val record = e.record
                if (record == null) now.remove(key)
                else now[key] = CurrentSettlement(key, e.cycle, e.id, record, e.snapshot ?: before.snapshot, e.revision)
            }
        }
        return now
    }

    /** Settled bets whose settlement date is within [fromDay]..[toDay] (yyyy-MM-dd, either end open). */
    fun performance(ledger: Ledger, fromDay: String? = null, toDay: String? = null): Performance {
        val records = currentSettlements(ledger).values.map { it.record }
            .filter { (fromDay == null || it.day >= fromDay) && (toDay == null || it.day <= toDay) }
        return Performance(records.sumOf { it.stake }, records.sumOf { it.actualReturn }, records.size)
    }

    /** A deposit (positive) or withdrawal (negative) after its corrections; null if there is no such entry. */
    fun fundsInEffect(ledger: Ledger, entryId: String): Long? {
        val original = ledger.entries.firstOrNull { it.id == entryId } ?: return null
        var value = when (original.type) {
            EntryType.DEPOSIT -> original.amount
            EntryType.WITHDRAWAL -> -original.amount
            else -> return null
        }
        var last = entryId
        for (e in ledger.entries) if (e.type == EntryType.CORRECTION && e.key == null && e.corrects == last) {
            value += e.amount
            last = e.id
        }
        return value
    }

    /**
     * Budget left, negative when over. It is planned money, not a balance: [stakesAdded] are the stakes of the bets added
     * in the period (running or settled), taken from the bet list as the Stake Plan does, never from the ledger.
     */
    fun budgetRemaining(limit: Long, stakesAdded: List<Long>): Long = limit - stakesAdded.sum()
}

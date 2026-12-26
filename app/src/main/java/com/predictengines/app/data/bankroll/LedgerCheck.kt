package com.predictengines.app.data.bankroll

/** Finds a ledger that does not hang together, so a damaged one is never used or written. */
object LedgerCheck {
    /** Empty when the ledger is sound. */
    fun problems(ledger: Ledger): List<String> {
        val found = ArrayList<String>()
        val entries = ledger.entries
        if (entries.map { it.id }.toSet().size != entries.size) found.add("two entries share an id")
        val starts = entries.count { it.type == EntryType.START }
        if (starts > 1) found.add("more than one starting amount")
        if (starts == 0 && entries.isNotEmpty()) found.add("entries without a starting amount")
        if (starts == 1 && ledger.settings == null) found.add("no settings")

        val seen = HashMap<String, LedgerEntry>()
        val open = HashMap<BetKey, Int>()
        val settled = HashMap<BetKey, LedgerEntry>()
        for (e in entries) {
            val key = e.key
            when (e.type) {
                EntryType.START, EntryType.DEPOSIT, EntryType.WITHDRAWAL -> if (e.amount < 0) found.add("negative funds: ${e.id}")
                EntryType.COMMITTED -> {
                    if (key == null || e.snapshot == null || e.amount <= 0) found.add("incomplete commitment: ${e.id}")
                    else if (key in open || key in settled) found.add("bet held twice: ${e.id}")
                    else open[key] = e.cycle
                }
                EntryType.RELEASED -> if (key == null || open.remove(key) != e.cycle) found.add("release without a commitment: ${e.id}")
                EntryType.SETTLEMENT -> {
                    val r = e.record
                    if (key == null || r == null || r.profitLoss != e.amount) found.add("incomplete settlement: ${e.id}")
                    else if (open.remove(key) != e.cycle) found.add("settlement without a commitment: ${e.id}")
                    else settled[key] = e
                }
                EntryType.CORRECTION -> if (key == null) {
                    val before = seen[e.corrects]
                    if (before == null || before.key != null) found.add("correction without its original: ${e.id}")
                } else {
                    val before = settled[key]
                    val record = e.record
                    if (before == null || before.id != e.corrects || e.revision != before.revision + 1) found.add("correction without its original: ${e.id}")
                    else {
                        val change = (record?.profitLoss ?: 0L) - (before.record?.profitLoss ?: 0L)
                        if (change != e.amount) found.add("correction does not add up: ${e.id}")
                        if (record == null) settled.remove(key) else settled[key] = e
                    }
                }
            }
            seen[e.id] = e
        }
        return found
    }
}

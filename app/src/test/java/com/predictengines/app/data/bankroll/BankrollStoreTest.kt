package com.predictengines.app.data.bankroll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class BankrollStoreTest {
    @get:Rule val folder = TemporaryFolder()

    private val day = Stamp("2026-12-26", 1L)
    private val bet = BetSnapshot(
        BetKey("list|a", 100L), "Slip \"A\"", 1,
        listOf(
            PickSnapshot("m1", "Home", "Away", "1X", "2026-12-26", "15:00", true),
            PickSnapshot("m2", "Home2", "Away2", "Over 1.5", "", "", null)
        )
    )

    private fun sample(store: BankrollStore) {
        store.update { LedgerOps.start(it, 50_000, day) }
        store.update { LedgerOps.setBudget(it, 10_000, BudgetPeriod.MONTH) }
        store.update { LedgerOps.deposit(it, "d", 100, day, "note") }
        store.update { LedgerOps.commit(it, bet, 5_000, day) }
        store.update { LedgerOps.settle(it, bet.key, Outcome.WON, 11_000, 2.2, Method.AUTOMATIC, day) }
        store.update { LedgerOps.reopen(it, bet.key, Method.MANUAL, day) }
        store.update { LedgerOps.choose(it, ReviewChoice(bet.key, ReviewKind.KEPT_RESULT, "LOST")) }
    }

    private fun ledgerOf(store: BankrollStore) = (store.load() as BankrollStore.Load.Ok).ledger

    @Test fun noFileIsAnEmptyLedger() {
        assertEquals(Ledger(), ledgerOf(BankrollStore(File(folder.root, "l.json"))))
    }

    @Test fun whatIsSavedComesBack() {
        val file = File(folder.root, "l.json")
        sample(BankrollStore(file))
        val l = ledgerOf(BankrollStore(file))
        assertEquals(6, l.entries.size)
        assertEquals(l, LedgerCodec.decode(LedgerCodec.encode(l)))
        assertEquals(Balances(50_100, 5_000), BankrollMath.balances(l))
        assertEquals(BudgetPeriod.MONTH, l.settings?.budgetPeriod)
    }

    @Test fun aDamagedFileIsNeverOverwritten() {
        val file = File(folder.root, "l.json")
        val store = BankrollStore(file)
        sample(store)
        val whole = file.readText()
        for (damaged in listOf("", "{", whole.dropLast(20), whole.replace("\"count\":6", "\"count\":7"), whole.replace("\"amount\":50000", "\"amount\":-1"))) {
            file.writeText(damaged)
            assertEquals(BankrollStore.Load.Unreadable, store.load())
            val r = store.update { LedgerOps.start(it, 1, day) }
            assertEquals(Refusal.UNREADABLE, (r as LedgerResult.Refused).why)
            assertEquals(damaged, file.readText())
        }
    }

    @Test fun brokenChainsAreFound() {
        val file = File(folder.root, "l.json")
        sample(BankrollStore(file))
        val l = ledgerOf(BankrollStore(file))
        for (dropped in listOf(EntryType.START, EntryType.SETTLEMENT)) {
            assertTrue(LedgerCheck.problems(l.copy(entries = l.entries.filter { it.type != dropped })).isNotEmpty())
        }
        assertTrue(LedgerCheck.problems(l.copy(entries = l.entries + l.entries.last())).isNotEmpty())
    }
}

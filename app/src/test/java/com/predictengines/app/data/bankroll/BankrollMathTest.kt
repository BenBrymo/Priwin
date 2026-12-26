package com.predictengines.app.data.bankroll

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Amounts are in hundredths: 500.00 is 50_000. */
class BankrollMathTest {
    private val day1 = Stamp("2026-12-26", 1L)
    private val day2 = Stamp("2026-12-27", 2L)

    private fun bet(id: String, added: Long = 100L) = BetSnapshot(
        BetKey(id, added), "Slip $id", 0,
        listOf(PickSnapshot("m-$id", "Home", "Away", "Over 1.5", "2026-12-26", "15:00", null))
    )

    private fun Ledger.then(op: (Ledger) -> LedgerResult): Ledger {
        val r = op(this)
        assertTrue("expected a change, got $r", r is LedgerResult.Changed)
        assertEquals(emptyList<String>(), LedgerCheck.problems(r.ledger))
        return r.ledger
    }

    private fun Ledger.unchangedBy(op: (Ledger) -> LedgerResult) {
        val r = op(this)
        assertTrue("expected no change, got $r", r !is LedgerResult.Changed)
        assertEquals(this, r.ledger)
    }

    private fun Ledger.refusedBy(why: Refusal, op: (Ledger) -> LedgerResult) {
        val r = op(this)
        assertEquals(why, (r as LedgerResult.Refused).why)
        assertEquals(this, r.ledger)
    }

    private fun assertMoney(l: Ledger, available: Long, committed: Long, total: Long) {
        val b = BankrollMath.balances(l)
        assertEquals("available", available, b.available)
        assertEquals("committed", committed, b.committed)
        assertEquals("total", total, b.total)
    }

    private fun started(amount: Long = 50_000) = Ledger().then { LedgerOps.start(it, amount, day1) }

    private fun held(stake: Long = 5_000, id: String = "a") = started().then { LedgerOps.commit(it, bet(id), stake, day1) }

    private val key = BetKey("a", 100L)

    private fun won(l: Ledger) = l.then { LedgerOps.settle(it, key, Outcome.WON, 15_000, 3.0, Method.AUTOMATIC, day1) }
    private fun lost(l: Ledger) = l.then { LedgerOps.settle(it, key, Outcome.LOST, 0, 3.0, Method.AUTOMATIC, day1) }

    private fun toWin(l: Ledger) = LedgerOps.correct(l, key, Outcome.WON, 5_000, 3.0, 15_000, Method.AUTOMATIC, day2)
    private fun toLoss(l: Ledger) = LedgerOps.correct(l, key, Outcome.LOST, 5_000, 3.0, 0, Method.AUTOMATIC, day2)

    @Test fun emptyLedgerAndZeroValues() {
        assertMoney(Ledger(), 0, 0, 0)
        assertEquals(Performance(0, 0, 0), BankrollMath.performance(Ledger()))
        assertEquals(emptyList<String>(), LedgerCheck.problems(Ledger()))
        assertMoney(started(0), 0, 0, 0)
        val l = started()
        l.refusedBy(Refusal.BAD_AMOUNT) { LedgerOps.deposit(it, "d", 0, day1) }
        l.refusedBy(Refusal.BAD_AMOUNT) { LedgerOps.commit(it, bet("a"), 0, day1) }
        Ledger().refusedBy(Refusal.NOT_SET_UP) { LedgerOps.deposit(it, "d", 100, day1) }
        Ledger().refusedBy(Refusal.NOT_SET_UP) { LedgerOps.commit(it, bet("a"), 100, day1) }
    }

    @Test fun initialBankrollIsSetOnce() {
        val l = started()
        assertMoney(l, 50_000, 0, 50_000)
        l.unchangedBy { LedgerOps.start(it, 50_000, day2) }
        l.refusedBy(Refusal.ALREADY_SET_UP) { LedgerOps.start(it, 60_000, day2) }
    }

    @Test fun existingStakesAreCommittedNotDeductedTwice() {
        val l = started().then { LedgerOps.commit(it, bet("a"), 3_000, day1) }.then { LedgerOps.commit(it, bet("b"), 2_000, day1) }
        assertMoney(l, 45_000, 5_000, 50_000)
    }

    @Test fun depositsAndWithdrawals() {
        val l = held()
            .then { LedgerOps.deposit(it, "d1", 10_000, day1) }
            .then { LedgerOps.withdraw(it, "w1", 2_500, day1) }
        assertMoney(l, 52_500, 5_000, 57_500)
        l.unchangedBy { LedgerOps.deposit(it, "d1", 10_000, day2) }
        l.unchangedBy { LedgerOps.withdraw(it, "w1", 2_500, day2) }
        l.refusedBy(Refusal.ID_IN_USE) { LedgerOps.deposit(it, "d1", 999, day2) }
        l.refusedBy(Refusal.MORE_THAN_AVAILABLE) { LedgerOps.withdraw(it, "w2", 52_501, day2) }
    }

    @Test fun fundsAreCorrectedByTheDifference() {
        val l = started().then { LedgerOps.deposit(it, "d1", 10_000, day1) }
        val a = l.then { LedgerOps.correctFunds(it, "f:d1", 7_000, day2) }
        assertMoney(a, 57_000, 0, 57_000)
        a.unchangedBy { LedgerOps.correctFunds(it, "f:d1", 7_000, day2) }
        val b = a.then { LedgerOps.correctFunds(it, "f:d1", 0, day2) }
        assertMoney(b, 50_000, 0, 50_000)
        assertEquals(10_000L, b.entries.first { it.id == "f:d1" }.amount)
        val w = started().then { LedgerOps.withdraw(it, "w1", 1_000, day1) }.then { LedgerOps.correctFunds(it, "f:w1", 1_500, day2) }
        assertMoney(w, 48_500, 0, 48_500)
    }

    @Test fun commitmentAndRelease() {
        val l = held()
        assertMoney(l, 45_000, 5_000, 50_000)
        l.unchangedBy { LedgerOps.commit(it, bet("a"), 5_000, day2) }
        val edited = l.then { LedgerOps.commit(it, bet("a"), 8_000, day2) }
        assertEquals(l.entries.size, edited.entries.size)
        assertMoney(edited, 42_000, 8_000, 50_000)
        val released = edited.then { LedgerOps.release(it, key, day2) }
        assertMoney(released, 50_000, 0, 50_000)
        released.unchangedBy { LedgerOps.release(it, key, day2) }
        val undone = released.then { LedgerOps.commit(it, bet("a"), 8_000, day2) }
        assertMoney(undone, 42_000, 8_000, 50_000)
        assertEquals(4, undone.entries.size)
    }

    @Test fun winningLosingAndRefunded() {
        assertMoney(won(held()), 60_000, 0, 60_000)
        assertMoney(lost(held()), 45_000, 0, 45_000)
        val refunded = held().then { LedgerOps.settle(it, key, Outcome.REFUNDED, 5_000, null, Method.MANUAL, day1) }
        assertMoney(refunded, 50_000, 0, 50_000)
        assertEquals(Performance(5_000, 5_000, 1), BankrollMath.performance(refunded))
    }

    @Test fun manualActualReturnsNeedNoOdds() {
        for ((returned, total) in listOf(9_000L to 54_000L, 3_000L to 48_000L, 0L to 45_000L)) {
            val l = held().then { LedgerOps.settle(it, key, Outcome.SETTLED, returned, null, Method.MANUAL, day1) }
            assertMoney(l, total, 0, total)
        }
        held().refusedBy(Refusal.BAD_AMOUNT) { LedgerOps.settle(it, key, Outcome.SETTLED, -1, null, Method.MANUAL, day1) }
        started().refusedBy(Refusal.NOT_COMMITTED) { LedgerOps.settle(it, key, Outcome.WON, 1, null, Method.MANUAL, day1) }
    }

    @Test fun lossToWinAddsOnlyTheDifference() {
        val before = lost(held())
        val l = before.then(::toWin)
        assertMoney(l, 60_000, 0, 60_000)
        assertEquals(15_000L, l.entries.last().amount)
        assertEquals(before.entries, l.entries.dropLast(1))
        assertEquals("2026-12-26", BankrollMath.currentSettlements(l).getValue(key).record.day)
    }

    @Test fun winToLossRemovesTheWin() {
        val l = won(held()).then(::toLoss)
        assertMoney(l, 45_000, 0, 45_000)
        assertEquals(-15_000L, l.entries.last().amount)
    }

    @Test fun successiveCorrectionsUseThePlInEffect() {
        var l = lost(held()).then(::toWin)
        l = l.then { LedgerOps.correct(it, key, Outcome.REFUNDED, 5_000, 3.0, 5_000, Method.MANUAL, day2) }
        assertEquals(-10_000L, l.entries.last().amount)
        assertMoney(l, 50_000, 0, 50_000)
        l = l.then { LedgerOps.correct(it, key, Outcome.SETTLED, 5_000, 3.0, 8_000, Method.MANUAL, day2) }
        assertEquals(3_000L, l.entries.last().amount)
        assertMoney(l, 53_000, 0, 53_000)
        assertEquals(listOf(1, 2, 3), l.entries.filter { it.type == EntryType.CORRECTION }.map { it.revision })
        assertEquals(Performance(5_000, 8_000, 1), BankrollMath.performance(l))
    }

    @Test fun aCorrectedStakeIsCounted() {
        val l = lost(held()).then { LedgerOps.correct(it, key, Outcome.LOST, 4_000, 3.0, 0, Method.MANUAL, day2) }
        assertMoney(l, 46_000, 0, 46_000)
    }

    @Test fun repeatedSynchronisationAddsNothing() {
        val settled = won(held())
        settled.refusedBy(Refusal.SETTLED) { LedgerOps.commit(it, bet("a"), 5_000, day2) }
        settled.unchangedBy { LedgerOps.settle(it, key, Outcome.WON, 15_000, 3.0, Method.AUTOMATIC, day2) }
        settled.unchangedBy { LedgerOps.settle(it, key, Outcome.LOST, 0, 3.0, Method.AUTOMATIC, day2) }
        settled.unchangedBy(::toWin)
        settled.unchangedBy { LedgerOps.release(it, key, day2) }
        settled.then(::toLoss).unchangedBy(::toLoss)
    }

    @Test fun syncNeverOverridesAHandEntry() {
        val l = held().then { LedgerOps.settle(it, key, Outcome.SETTLED, 3_000, null, Method.MANUAL, day1) }
        l.unchangedBy(::toWin)
        l.unchangedBy { LedgerOps.reopen(it, key, Method.AUTOMATIC, day2) }
    }

    @Test fun reopeningHoldsTheStakeAgainAndCanSettleOnceMore() {
        for (settled in listOf(won(held()), lost(held()))) {
            val l = settled.then { LedgerOps.reopen(it, key, Method.AUTOMATIC, day2) }
            assertMoney(l, 45_000, 5_000, 50_000)
            assertNull(BankrollMath.currentSettlements(l)[key])
            l.unchangedBy { LedgerOps.reopen(it, key, Method.AUTOMATIC, day2) }
            l.unchangedBy { LedgerOps.commit(it, bet("a"), 5_000, day2) }
            assertMoney(won(l), 60_000, 0, 60_000)
        }
    }

    @Test fun availableCanBeNegative() {
        val over = started(10_000).then { LedgerOps.commit(it, bet("a"), 12_000, day1) }
        assertMoney(over, -2_000, 12_000, 10_000)
        val corrected = won(held()).then { LedgerOps.withdraw(it, "all", 60_000, day1) }.then(::toLoss)
        assertMoney(corrected, -15_000, 0, -15_000)
    }

    @Test fun excludedBetsNeverPost() {
        val l = started().then { LedgerOps.choose(it, ReviewChoice(key, ReviewKind.EXCLUDED_AT_SETUP)) }
        l.refusedBy(Refusal.EXCLUDED) { LedgerOps.commit(it, bet("a"), 5_000, day1) }
        l.unchangedBy { LedgerOps.choose(it, ReviewChoice(key, ReviewKind.EXCLUDED_AT_SETUP)) }
    }

    @Test fun aReAddedSlipIsANewBet() {
        val l = lost(held()).then { LedgerOps.commit(it, bet("a", added = 200L), 5_000, day2) }
        assertMoney(l, 40_000, 5_000, 45_000)
    }

    @Test fun performanceUsesTheSettlementDay() {
        val l = won(held())
        assertEquals(10_000L, BankrollMath.performance(l, "2026-12-26", "2026-12-26").profitLoss)
        assertEquals(0, BankrollMath.performance(l, "2026-12-27").count)
    }

    @Test fun budgetRemainingIsSeparateFromAvailable() {
        assertEquals(0L, BankrollMath.budgetRemaining(10_000, listOf(6_000, 4_000)))
        assertEquals(-2_000L, BankrollMath.budgetRemaining(10_000, listOf(12_000)))
        assertEquals(10_000L, BankrollMath.budgetRemaining(10_000, emptyList()))
    }

    @Test fun amountsDoNotDrift() {
        assertEquals(10L, Amounts.fromDouble(0.1))
        assertEquals(101L, Amounts.fromDouble(1.005))
        assertEquals(5_000L, Amounts.fromDouble(50.0))
        assertNull(Amounts.fromDouble(-1.0))
        assertNull(Amounts.fromDouble(Double.NaN))
        assertEquals(58L, Amounts.atOdds(50, 1.15))
        var l = started(0)
        for (i in 1..10) l = l.then { LedgerOps.deposit(it, "d$i", Amounts.fromDouble(0.1)!!, day1) }
        assertMoney(l, 100, 0, 100)
    }
}

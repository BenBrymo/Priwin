package com.predictengines.app.data.bankroll

import com.predictengines.app.data.Bet
import com.predictengines.app.data.PredictionRecord

/** Reads a saved bet into the ledger's terms. The bet itself and how it is stored are not changed. */
fun Bet.ledgerKey() = BetKey(id, addedAt)

fun Bet.ledgerSnapshot(marks: Map<String, PredictionRecord>) = BetSnapshot(
    ledgerKey(), title, flex,
    legs.map { l ->
        val mark = l.markId(source)
        PickSnapshot(mark, l.homeDisplay, l.awayDisplay, l.label, l.date, l.time, marks[mark]?.correct)
    }
)

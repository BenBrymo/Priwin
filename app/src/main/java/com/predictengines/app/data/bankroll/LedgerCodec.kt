package com.predictengines.app.data.bankroll

import org.json.JSONArray
import org.json.JSONObject

/** The ledger as JSON text. [decode] throws on anything it does not fully understand: money is never half read. */
object LedgerCodec {
    private const val VERSION = 1

    fun encode(ledger: Ledger): String {
        val o = JSONObject().put("v", VERSION)
        ledger.settings?.let { s ->
            val j = JSONObject().put("start", s.startDay).put("period", s.budgetPeriod.name)
            s.budgetLimit?.let { j.put("limit", it) }
            o.put("settings", j)
        }
        o.put("entries", JSONArray().also { a -> ledger.entries.forEach { a.put(entry(it)) } })
        o.put("choices", JSONArray().also { a ->
            ledger.choices.forEach { c ->
                val j = key(c.key).put("kind", c.kind.name)
                c.keptResult?.let { j.put("kept", it) }
                a.put(j)
            }
        })
        o.put("count", ledger.entries.size)
        return o.toString()
    }

    fun decode(text: String): Ledger {
        val o = JSONObject(text)
        require(o.getInt("v") == VERSION) { "unknown ledger version" }
        val settings = o.optJSONObject("settings")?.let { s ->
            BankrollSettings(s.getString("start"), if (s.has("limit")) s.getLong("limit") else null, BudgetPeriod.valueOf(s.getString("period")))
        }
        val entries = list(o.getJSONArray("entries"), ::entry)
        require(entries.size == o.getInt("count")) { "entries are missing" }
        val choices = list(o.getJSONArray("choices")) { c ->
            ReviewChoice(key(c), ReviewKind.valueOf(c.getString("kind")), text(c, "kept"))
        }
        return Ledger(settings, entries, choices)
    }

    private fun <T> list(a: JSONArray, read: (JSONObject) -> T): List<T> = (0 until a.length()).map { read(a.getJSONObject(it)) }

    private fun text(o: JSONObject, name: String): String? = if (o.has(name)) o.getString(name) else null

    private fun key(k: BetKey) = JSONObject().put("bet", k.betId).put("added", k.addedAt)

    private fun key(o: JSONObject) = BetKey(o.getString("bet"), o.getLong("added"))

    private fun entry(e: LedgerEntry): JSONObject {
        val j = JSONObject().put("id", e.id).put("type", e.type.name).put("amount", e.amount).put("day", e.day)
            .put("at", e.createdAt).put("note", e.note).put("cycle", e.cycle).put("rev", e.revision)
        e.key?.let { j.put("key", key(it)) }
        e.corrects?.let { j.put("corrects", it) }
        e.snapshot?.let { s ->
            j.put(
                "bet", key(s.key).put("title", s.title).put("flex", s.flex).put("picks", JSONArray().also { a ->
                    s.picks.forEach { p ->
                        val q = JSONObject().put("mark", p.markId).put("home", p.home).put("away", p.away).put("label", p.label)
                            .put("day", p.day).put("time", p.time)
                        p.result?.let { q.put("result", it) }
                        a.put(q)
                    }
                })
            )
        }
        e.record?.let { r ->
            val q = JSONObject().put("outcome", r.outcome.name).put("stake", r.stake).put("return", r.actualReturn)
                .put("day", r.day).put("method", r.method.name)
            r.odds?.let { q.put("odds", it) }
            j.put("record", q)
        }
        return j
    }

    private fun entry(j: JSONObject): LedgerEntry = LedgerEntry(
        id = j.getString("id"), type = EntryType.valueOf(j.getString("type")), amount = j.getLong("amount"),
        day = j.getString("day"), createdAt = j.getLong("at"), note = j.getString("note"),
        key = j.optJSONObject("key")?.let { key(it) }, cycle = j.getInt("cycle"),
        snapshot = j.optJSONObject("bet")?.let { s ->
            BetSnapshot(key(s), s.getString("title"), s.getInt("flex"), list(s.getJSONArray("picks")) { p ->
                PickSnapshot(
                    p.getString("mark"), p.getString("home"), p.getString("away"), p.getString("label"),
                    p.getString("day"), p.getString("time"), if (p.has("result")) p.getBoolean("result") else null
                )
            })
        },
        record = j.optJSONObject("record")?.let { r ->
            SettlementRecord(
                Outcome.valueOf(r.getString("outcome")), r.getLong("stake"), if (r.has("odds")) r.getDouble("odds") else null,
                r.getLong("return"), r.getString("day"), Method.valueOf(r.getString("method"))
            )
        },
        corrects = text(j, "corrects"), revision = j.getInt("rev")
    )
}

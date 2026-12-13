package com.predictengines.app.data

/** What a week's slips of one list look like when they leave the app as text or a picture. */
object SlipShare {

    data class LegLine(val n: Int, val game: String, val pick: String, val meta: String, val mark: Boolean?)
    data class Block(val title: String, val subtitle: String, val legs: List<LegLine>)

    const val FOOTER = "Picks come from statistical models and can lose. 18+ only; bet responsibly."

    private fun pct(v: Double): String = if (v < 1.0) "under 1%" else "${Math.round(v)}%"

    /** [result] says whether a pick has been settled right (true), wrong (false) or not yet (null). */
    fun blocks(slips: List<Slips.Slip>, result: (TopPick) -> Boolean?): List<Block> = slips.map { s ->
        val marks = s.legs.map { result(it.pick) }
        val right = marks.count { it == true }
        val wrong = marks.count { it == false }
        val subtitle = when {
            wrong >= Slips.BAD_LOSSES -> "$right right, $wrong lost · slip lost"
            right + wrong == s.legs.size -> if (wrong == 0) "All $right right · slip landed" else "$right right, $wrong lost · slip lost"
            right + wrong > 0 -> "$right right, $wrong lost so far"
            s.chance != null -> "All ${s.legs.size} land: about ${pct(s.chance!!)}"
            else -> ""
        }
        Block(
            "Slip ${s.number} · ${s.legs.size} ${if (s.legs.size == 1) "pick" else "picks"}" + if (s.isShort) " (short slip)" else "",
            subtitle,
            s.legs.mapIndexed { i, leg ->
                val tp = leg.pick
                LegLine(
                    i + 1, "${tp.homeDisplay} v ${tp.awayDisplay}", com.predictengines.app.data.LiteLabels.clean(tp.pick.label.substringBefore(" · ")),
                    tp.leagueName + " · " + DateUtils.kickoffLabelWithYear(tp.date, tp.time), marks[i]
                )
            }
        )
    }

    fun text(listTitle: String, weekTitle: String, blocks: List<Block>): String = buildString {
        append("Priwin · ").append(listTitle)
        if (weekTitle.isNotBlank()) append("\n").append(weekTitle)
        blocks.forEach { b ->
            append("\n\n").append(b.title)
            if (b.subtitle.isNotBlank()) append(" · ").append(b.subtitle)
            b.legs.forEach { l ->
                append("\n").append(l.n).append(") ").append(l.game).append(" - ").append(l.pick)
                append(when (l.mark) { true -> " ✓"; false -> " ✗"; null -> "" })
                append("\n    ").append(l.meta)
            }
        }
        append("\n\n").append(FOOTER)
    }
}

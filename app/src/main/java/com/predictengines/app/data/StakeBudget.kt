package com.predictengines.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Tells screens that show the stake plan when it has been saved, so they read it again. */
object StakePlanStore {
    var version by mutableIntStateOf(0)
        private set

    fun changed() { version++ }
}

/**
 * The stake plan's sums, in one place, so the stake plan screen and the Home budget card always agree.
 * A week runs Monday to Sunday. Nothing here is a balance: it is what the plan allows and what the bets used.
 */
object StakeBudget {
    /** What the user set up: slips a week, the usual stake, the length in weeks and the day the plan began (null = this week's Monday). */
    data class Plan(val perWeek: Int, val usual: Double, val weeks: Int, val start: String?) {
        val weekly: Double get() = perWeek * usual
        val period: Double get() = weekly * weeks
    }

    /**
     * [spentWeek] and [spentPeriod] are the stakes of every bet added since that Monday or since the plan began, running or
     * settled, counted once (a bet without a stake counts as 0). [leftWeek] and [leftPeriod] are the plan minus that, and go
     * negative when the plan is exceeded. [runningStake] is information only: the stakes of bets still waiting for results,
     * whenever they were added. It is already inside [spentWeek] for bets added this week and is never taken off again.
     * [plWeek] and [plPeriod] add up only settled bets that have a stake (and odds, for a win); the counts say how many that was.
     */
    class Result(
        val weekStart: LocalDate, val periodStart: LocalDate,
        val spentWeek: Double, val spentPeriod: Double,
        val leftWeek: Double, val leftPeriod: Double,
        val runningStake: Double,
        val plWeek: Double, val plPeriod: Double, val plWeekCount: Int, val plPeriodCount: Int,
        val overStake: Int
    )

    /** The saved plan, or null while none has been set up. */
    fun loadPlan(ctx: Context): Plan? {
        val p = ctx.applicationContext.getSharedPreferences("stake_plan", Context.MODE_PRIVATE)
        val perWeek = p.getInt("per_week", 0)
        val usual = (p.getString("usual", "") ?: "").replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
        if (perWeek <= 0 || usual == null) return null
        return Plan(perWeek, usual, p.getInt("weeks", 4), p.getString("start", null))
    }

    fun weekStart(today: LocalDate = LocalDate.now()): LocalDate = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun compute(bets: List<Bet>, marks: Map<String, PredictionRecord>, plan: Plan, today: LocalDate = LocalDate.now()): Result {
        val monday = weekStart(today)
        val periodStart = runCatching { LocalDate.parse(plan.start) }.getOrDefault(monday)
        fun dayOf(b: Bet) = Instant.ofEpochMilli(b.addedAt).atZone(ZoneId.systemDefault()).toLocalDate()
        val thisWeek = bets.filter { !dayOf(it).isBefore(monday) }
        val inPeriod = bets.filter { !dayOf(it).isBefore(periodStart) }
        val spentWeek = thisWeek.sumOf { it.stake ?: 0.0 }
        val spentPeriod = inPeriod.sumOf { it.stake ?: 0.0 }
        val weekProfits = thisWeek.mapNotNull { it.profit(marks) }
        val periodProfits = inPeriod.mapNotNull { it.profit(marks) }
        return Result(
            weekStart = monday, periodStart = periodStart,
            spentWeek = spentWeek, spentPeriod = spentPeriod,
            leftWeek = plan.weekly - spentWeek, leftPeriod = plan.period - spentPeriod,
            runningStake = bets.filter { it.status(marks) == Bet.Status.RUNNING }.sumOf { it.stake ?: 0.0 },
            plWeek = weekProfits.sum(), plPeriod = periodProfits.sum(), plWeekCount = weekProfits.size, plPeriodCount = periodProfits.size,
            overStake = bets.count { (it.stake ?: 0.0) > plan.usual * 1.0001 }
        )
    }
}

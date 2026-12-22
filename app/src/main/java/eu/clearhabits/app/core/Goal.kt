package eu.clearhabits.app.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** How often a habit should be done. */
sealed interface Goal {
    data object Daily : Goal

    /** On one to six days of the week; all seven are [Daily]. */
    data class Weekdays(val days: Set<DayOfWeek>) : Goal {
        init {
            require(days.size in 1..6) { "1 to 6 weekdays, not ${days.size}" }
        }
    }

    /** On a number of days per week, whichever they are; seven are [Daily]. */
    data class Weekly(val times: Int) : Goal {
        init {
            require(times in 1..6) { "1 to 6 times a week, not $times" }
        }
    }
}

fun weekdaysGoal(days: Set<DayOfWeek>): Goal =
    if (days.size == DayOfWeek.entries.size) Goal.Daily else Goal.Weekdays(days)

/** A weekly goal has no fixed due days. */
fun Goal.isDueDay(day: LocalDate): Boolean = when (this) {
    Goal.Daily -> true
    is Goal.Weekdays -> day.dayOfWeek in days
    is Goal.Weekly -> false
}

/** Whether the periods of a streak are weeks instead of days. */
val Goal.countsWeeks: Boolean get() = this is Goal.Weekly

data class DatedGoal(val validFrom: LocalDate, val goal: Goal)

/** The goal on [day], of a list sorted by day. Before the first one, that one. */
fun List<DatedGoal>.goalOn(day: LocalDate): Goal =
    (lastOrNull { it.validFrom <= day } ?: first()).goal

fun startOfWeek(day: LocalDate, weekStart: DayOfWeek): LocalDate =
    day.with(TemporalAdjusters.previousOrSame(weekStart))

/** The time from [from] on in which all goals count weeks, or all count days. */
internal data class GoalSpan(val from: LocalDate, val countsWeeks: Boolean)

internal fun List<DatedGoal>.spans(): List<GoalSpan> = buildList {
    for ((from, goal) in this@spans) {
        if (lastOrNull()?.countsWeeks != goal.countsWeeks) add(GoalSpan(from, goal.countsWeeks))
    }
}

/** Before the first span, as after the clock was set back, that one. */
internal fun List<GoalSpan>.indexOn(day: LocalDate): Int =
    indexOfLast { it.from <= day }.coerceAtLeast(0)

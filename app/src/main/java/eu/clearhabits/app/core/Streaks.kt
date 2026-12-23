package eu.clearhabits.app.core

import java.time.DayOfWeek
import java.time.LocalDate

enum class StreakUnit { DAYS, WEEKS }

/** [current] is in [unit]; the longest streaks are kept apart, as days and weeks do not compare. */
data class Streaks(val current: Int, val unit: StreakUnit, val longestDays: Int, val longestWeeks: Int)

private enum class Period { FULFILLED, NEUTRAL, MISSED }

/** Up to [day], or to the day the habit was archived if that is earlier. */
fun HabitHistory.streaks(day: LocalDate, weekStart: DayOfWeek): Streaks {
    val today = habit.lastDay(day)
    val spans = goals.spans()
    val last = spans.indexOn(today)
    var current = 0
    var longestDays = 0
    var longestWeeks = 0
    for (index in 0..last) {
        val span = spans[index]
        val end = if (index == last) today else spans[index + 1].from.minusDays(1)
        val periods = if (span.countsWeeks) weeks(span.from, end, today, weekStart) else days(span.from, end, today)
        current = 0
        for (period in periods) {
            when (period) {
                Period.FULFILLED -> current++
                Period.NEUTRAL -> {}
                Period.MISSED -> current = 0
            }
            if (span.countsWeeks) longestWeeks = maxOf(longestWeeks, current)
            else longestDays = maxOf(longestDays, current)
        }
    }
    val unit = if (spans[last].countsWeeks) StreakUnit.WEEKS else StreakUnit.DAYS
    return Streaks(current, unit, longestDays, longestWeeks)
}

private fun HabitHistory.days(from: LocalDate, end: LocalDate, today: LocalDate): Sequence<Period> =
    generateSequence(from) { it.plusDays(1) }
        .takeWhile { it <= end }
        .filter { goals.goalOn(it).isDueDay(it) }
        .map { day ->
            when {
                isChecked(day) -> Period.FULFILLED
                day == today -> Period.NEUTRAL
                else -> Period.MISSED
            }
        }

/** The first and the last week may lie only partly between [from] and [end]. */
private fun HabitHistory.weeks(
    from: LocalDate,
    end: LocalDate,
    today: LocalDate,
    weekStart: DayOfWeek,
): Sequence<Period> =
    generateSequence(startOfWeek(from, weekStart)) { it.plusWeeks(1) }
        .takeWhile { it <= end }
        .map { first ->
            val last = first.plusDays(6)
            val lastDay = minOf(last, end)
            val goal = goals.goalOn(lastDay) as Goal.Weekly
            when {
                checkedDays(maxOf(first, from), lastDay) >= goal.times -> Period.FULFILLED
                today in first..last -> Period.NEUTRAL
                goals.any { it.validFrom in first..last } -> Period.NEUTRAL
                else -> Period.MISSED
            }
        }

package eu.clearhabits.app.core

import java.time.LocalDate
import java.time.YearMonth

/** How a day of a habit's history is drawn. */
enum class DayMark {
    /** Checked off on a due day, or on any day of a weekly goal. */
    DONE,

    /** Checked off on a day that is not due, or outside of the habit's time. */
    EXTRA,

    /** Not checked off, though due or part of a weekly goal. */
    OPEN,

    /** Not checked off and not due. */
    FREE,

    /** Not checked off, before the first goal or after the last day that counts. */
    OUTSIDE,
}

data class DayCell(val day: LocalDate, val mark: DayMark, val canChange: Boolean)

/** The six days before [today], oldest first. */
fun HabitHistory.recentDays(today: LocalDate): List<DayCell> =
    (6L downTo 1L).map { cell(today.minusDays(it), today) }

/** Every day of [month]. */
fun HabitHistory.monthDays(month: YearMonth, today: LocalDate): List<DayCell> =
    (1..month.lengthOfMonth()).map { cell(month.atDay(it), today) }

internal fun HabitHistory.cell(day: LocalDate, today: LocalDate): DayCell {
    val first = goals.first().validFrom
    val inside = day in first..habit.lastDay(today)
    val goal = goals.goalOn(day)
    val wanted = inside && (goal is Goal.Weekly || goal.isDueDay(day))
    val mark = when {
        isChecked(day) -> if (wanted) DayMark.DONE else DayMark.EXTRA
        !inside -> DayMark.OUTSIDE
        wanted -> DayMark.OPEN
        else -> DayMark.FREE
    }
    return DayCell(day, mark, canChange = inside && habit.archivedOn == null)
}

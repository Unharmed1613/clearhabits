package eu.clearhabits.app.core

import java.time.DayOfWeek
import java.time.LocalDate

/** Where a habit belongs on a day. What is [OPEN] is also what the reminder and the evening notice ask for. */
enum class Section { OPEN, DONE, NOT_DUE }

/** On how many days of the week a habit was done, of those its weekly goal asks for. */
data class WeekProgress(val done: Int, val times: Int)

/** [week] is there for weekly goals only. */
data class DayStatus(val section: Section, val checked: Boolean, val week: WeekProgress?)

fun HabitHistory.statusOn(day: LocalDate, weekStart: DayOfWeek): DayStatus {
    val checked = isChecked(day)
    val goal = goals.goalOn(day)
    if (goal is Goal.Weekly) {
        val spans = goals.spans()
        val countingFrom = minOf(spans[spans.indexOn(day)].from, day)
        val start = startOfWeek(day, weekStart)
        // Not to the end of the week: entries from the future, made with a wrong clock, do not count.
        val week = WeekProgress(checkedDays(maxOf(start, countingFrom), day), goal.times)
        // A day counts once, so after today's check there is nothing more to do until tomorrow.
        return DayStatus(if (checked || week.done >= week.times) Section.DONE else Section.OPEN, checked, week)
    }
    val section = when {
        !goal.isDueDay(day) -> Section.NOT_DUE
        checked -> Section.DONE
        else -> Section.OPEN
    }
    return DayStatus(section, checked, week = null)
}

package eu.clearhabits.app.core

import eu.clearhabits.app.core.Section.DONE
import eu.clearhabits.app.core.Section.NOT_DUE
import eu.clearhabits.app.core.Section.OPEN
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import org.junit.Assert.assertEquals
import org.junit.Test

/** The day is Tuesday, 22 December 2026, and weeks begin on Monday. */
class DayStatusTest {
    private fun check(
        history: HabitHistory,
        section: Section,
        checked: Boolean,
        week: WeekProgress?,
        day: Int = 22,
    ) {
        assertEquals(DayStatus(section, checked, week), history.statusOn(december(day), MONDAY))
    }

    @Test
    fun daily() {
        check(history(1 to Goal.Daily), OPEN, false, null)
        check(history(1 to Goal.Daily, checked = listOf(22)), DONE, true, null)
    }

    @Test
    fun onOtherWeekdays() {
        val goal = Goal.Weekdays(setOf(MONDAY, WEDNESDAY))
        check(history(1 to goal), NOT_DUE, false, null)
        check(history(1 to goal, checked = listOf(22)), NOT_DUE, true, null)
    }

    @Test
    fun weeklyIsOpenOnDaysWithoutACheckUntilTheWeekIsFulfilled() {
        fun weekly(times: Int, vararg checked: Int) = history(1 to Goal.Weekly(times), checked = checked.toList())
        check(weekly(3, 21), OPEN, false, WeekProgress(1, 3))
        check(weekly(3, 21, 22), DONE, true, WeekProgress(2, 3))
        check(weekly(1, 21), DONE, false, WeekProgress(1, 1))
        check(weekly(1, 20), OPEN, false, WeekProgress(0, 1))
    }

    @Test
    fun entriesFromTheFutureDoNotCountForTheWeek() {
        val ahead = history(1 to Goal.Weekly(2), checked = listOf(23, 24))
        check(ahead, OPEN, false, WeekProgress(0, 2))
    }

    @Test
    fun entriesFromBeforeTheChangeToWeeksDoNotCount() {
        val changed = history(1 to Goal.Daily, 22 to Goal.Weekly(3), checked = listOf(21, 22))
        check(changed, DONE, true, WeekProgress(1, 3))
    }

    @Test
    fun anotherNumberOfTimesKeepsTheWeeksEntries() {
        val changed = history(1 to Goal.Weekly(3), 22 to Goal.Weekly(5), checked = listOf(21, 22))
        check(changed, DONE, true, WeekProgress(2, 5))
    }

    @Test
    fun withTheClockSetBackBeforeTheFirstGoalTodayStillCounts() {
        check(history(10 to Goal.Weekly(1), checked = listOf(5)), DONE, true, WeekProgress(1, 1), day = 5)
    }
}

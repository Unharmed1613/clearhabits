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
        needsAction: Boolean,
        day: Int = 22,
    ) {
        val status = history.statusOn(december(day), MONDAY)
        assertEquals(DayStatus(section, checked, week), status)
        assertEquals(needsAction, status.needsAction)
    }

    @Test
    fun daily() {
        check(history(1 to Goal.Daily), OPEN, false, null, needsAction = true)
        check(history(1 to Goal.Daily, checked = listOf(22)), DONE, true, null, needsAction = false)
    }

    @Test
    fun onOtherWeekdays() {
        val goal = Goal.Weekdays(setOf(MONDAY, WEDNESDAY))
        check(history(1 to goal), NOT_DUE, false, null, needsAction = false)
        check(history(1 to goal, checked = listOf(22)), NOT_DUE, true, null, needsAction = false)
    }

    @Test
    fun weeklyIsOpenUntilTheWeekIsFulfilled() {
        fun weekly(times: Int, vararg checked: Int) = history(1 to Goal.Weekly(times), checked = checked.toList())
        check(weekly(3, 21), OPEN, false, WeekProgress(1, 3), needsAction = true)
        check(weekly(3, 21, 22), OPEN, true, WeekProgress(2, 3), needsAction = false)
        check(weekly(1, 21), DONE, false, WeekProgress(1, 1), needsAction = false)
        check(weekly(1, 20), OPEN, false, WeekProgress(0, 1), needsAction = true)
    }

    @Test
    fun entriesFromTheFutureDoNotCountForTheWeek() {
        val ahead = history(1 to Goal.Weekly(2), checked = listOf(23, 24))
        check(ahead, OPEN, false, WeekProgress(0, 2), needsAction = true)
    }

    @Test
    fun entriesFromBeforeTheChangeToWeeksDoNotCount() {
        val changed = history(1 to Goal.Daily, 22 to Goal.Weekly(3), checked = listOf(21, 22))
        check(changed, OPEN, true, WeekProgress(1, 3), needsAction = false)
    }

    @Test
    fun anotherNumberOfTimesKeepsTheWeeksEntries() {
        val changed = history(1 to Goal.Weekly(3), 22 to Goal.Weekly(5), checked = listOf(21, 22))
        check(changed, OPEN, true, WeekProgress(2, 5), needsAction = false)
    }

    @Test
    fun withTheClockSetBackBeforeTheFirstGoalTodayStillCounts() {
        check(history(10 to Goal.Weekly(1), checked = listOf(5)), DONE, true, WeekProgress(1, 1), false, day = 5)
    }
}

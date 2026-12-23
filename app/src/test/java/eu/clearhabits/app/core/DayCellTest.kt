package eu.clearhabits.app.core

import eu.clearhabits.app.core.DayMark.DONE
import eu.clearhabits.app.core.DayMark.EXTRA
import eu.clearhabits.app.core.DayMark.FREE
import eu.clearhabits.app.core.DayMark.OPEN
import eu.clearhabits.app.core.DayMark.OUTSIDE
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test

/** Today is Tuesday, 22 December 2026. */
class DayCellTest {
    private val monWedFri = Goal.Weekdays(setOf(MONDAY, WEDNESDAY, FRIDAY))
    private val december = YearMonth.of(2026, 12)

    private fun recent(vararg goals: Pair<Int, Goal>, checked: List<Int> = emptyList()) =
        history(*goals, checked = checked).recentDays(december(22))

    private fun assertMarks(cells: List<DayCell>, vararg marks: DayMark) {
        assertEquals((16..21).map(::december), cells.map { it.day })
        assertEquals(marks.toList(), cells.map { it.mark })
    }

    @Test
    fun daysBeforeTheHabitAreOutside() {
        assertMarks(recent(19 to Goal.Daily, checked = listOf(20)), OUTSIDE, OUTSIDE, OUTSIDE, OPEN, DONE, OPEN)
    }

    @Test
    fun weekdaysHaveFreeDaysAndExtras() {
        assertMarks(recent(14 to monWedFri, checked = listOf(16, 19)), DONE, FREE, OPEN, EXTRA, FREE, OPEN)
    }

    @Test
    fun everyDayOfAWeeklyGoalCanBeDone() {
        assertMarks(recent(14 to Goal.Weekly(3), checked = listOf(20)), OPEN, OPEN, OPEN, OPEN, DONE, OPEN)
    }

    @Test
    fun everyDayIsJudgedByItsOwnGoal() {
        assertMarks(recent(14 to Goal.Daily, 17 to monWedFri), OPEN, FREE, OPEN, FREE, FREE, OPEN)
    }

    @Test
    fun anEntryFromBeforeTheHabitShowsButStays() {
        val cells = recent(19 to Goal.Daily, checked = listOf(17))

        assertMarks(cells, OUTSIDE, EXTRA, OUTSIDE, OPEN, OPEN, OPEN)
        assertEquals(listOf(false, false, false, true, true, true), cells.map { it.canChange })
    }

    @Test
    fun aMonthHasAllItsDaysAndTheFutureIsOutside() {
        val cells = history(10 to Goal.Daily, checked = listOf(25)).monthDays(december, december(22))

        assertEquals((1..31).map(::december), cells.map { it.day })
        assertEquals(EXTRA, cells[24].mark)
        assertEquals(setOf(OUTSIDE), (cells.drop(22) - cells[24]).map { it.mark }.toSet())
        assertEquals((10..22).map(::december), cells.filter { it.canChange }.map { it.day })
        assertEquals(OPEN, cells[21].mark)
    }

    @Test
    fun anArchivedHabitEndsWithItsLastDayAndCannotBeChanged() {
        val archived = history(10 to Goal.Daily).let { it.copy(habit = it.habit.copy(archivedOn = december(20))) }

        assertMarks(archived.recentDays(december(22)), OPEN, OPEN, OPEN, OPEN, OPEN, OUTSIDE)
        assertEquals(emptyList<DayCell>(), archived.monthDays(december, december(22)).filter { it.canChange })
    }
}

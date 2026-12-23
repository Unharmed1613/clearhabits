package eu.clearhabits.app.core

import eu.clearhabits.app.core.StreakUnit.DAYS
import eu.clearhabits.app.core.StreakUnit.WEEKS
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import kotlin.system.measureTimeMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Unless said otherwise, today is Tuesday, 22 December 2026, and weeks begin on Monday. */
class StreaksTest {
    private val monWedFri = Goal.Weekdays(setOf(MONDAY, WEDNESDAY, FRIDAY))

    private fun streaks(
        vararg goals: Pair<Int, Goal>,
        checked: List<Int>,
        today: Int = 22,
        weekStart: DayOfWeek = MONDAY,
    ) = history(*goals, checked = checked).streaks(december(today), weekStart)

    private fun days(current: Int, longest: Int, longestWeeks: Int = 0) =
        Streaks(current, DAYS, longest, longestWeeks)

    private fun weeks(current: Int, longest: Int, longestDays: Int = 0) =
        Streaks(current, WEEKS, longestDays, longest)

    @Test
    fun todayStillOpenDoesNotEndTheStreak() {
        assertEquals(days(4, 4), streaks(10 to Goal.Daily, checked = (18..21).toList()))
    }

    @Test
    fun todayDoneCounts() {
        assertEquals(days(5, 5), streaks(10 to Goal.Daily, checked = (18..22).toList()))
    }

    @Test
    fun aMissedDayEndsTheStreakAndTheLongestStays() {
        assertEquals(days(2, 4), streaks(10 to Goal.Daily, checked = listOf(15, 16, 17, 18, 20, 21)))
    }

    @Test
    fun onlyDueWeekdaysCount() {
        assertEquals(days(3, 3), streaks(14 to monWedFri, checked = listOf(14, 16, 18), today = 20))
    }

    @Test
    fun aMissedWeekdayEndsTheStreak() {
        assertEquals(days(0, 3), streaks(14 to monWedFri, checked = listOf(14, 16, 18)))
    }

    @Test
    fun anExtraDoesNotCount() {
        assertEquals(days(3, 3), streaks(14 to monWedFri, checked = listOf(14, 16, 18, 19), today = 20))
    }

    @Test
    fun anExtraReplacesNoMissedDay() {
        assertEquals(days(0, 2), streaks(14 to monWedFri, checked = listOf(14, 16, 19), today = 20))
    }

    @Test
    fun theRunningWeekStillOpenDoesNotEndTheStreak() {
        val checked = listOf(1, 2, 8, 9, 15, 16, 21)
        assertEquals(weeks(3, 3), streaks(0 to Goal.Weekly(2), checked = checked))
    }

    @Test
    fun theRunningWeekCountsOnceFulfilled() {
        val checked = listOf(1, 2, 8, 9, 15, 16, 21, 22)
        assertEquals(weeks(4, 4), streaks(0 to Goal.Weekly(2), checked = checked))
    }

    @Test
    fun aMissedWeekEndsTheStreak() {
        assertEquals(weeks(1, 1), streaks(0 to Goal.Weekly(2), checked = listOf(1, 2, 8, 15, 16)))
    }

    @Test
    fun theWeekOfAGoalChangeIsNeutralWhenNotFulfilled() {
        val checked = listOf(1, 2, 8, 9, 14, 16, 17)
        assertEquals(weeks(2, 2), streaks(0 to Goal.Weekly(2), 16 to Goal.Weekly(4), checked = checked))
    }

    @Test
    fun theWeekOfAGoalChangeCountsWhenFulfilled() {
        val checked = listOf(1, 2, 8, 9, 14, 16, 17, 18)
        assertEquals(weeks(3, 3), streaks(0 to Goal.Weekly(2), 16 to Goal.Weekly(4), checked = checked))
    }

    @Test
    fun changingFromDaysToWeeksStartsANewStreak() {
        val checked = (10..16).toList() + 18
        assertEquals(weeks(1, 1, longestDays = 6), streaks(10 to Goal.Daily, 16 to Goal.Weekly(2), checked = checked))
    }

    @Test
    fun daysBeforeTheChangeDoNotCountForTheWeek() {
        val checked = (10..16).toList()
        assertEquals(weeks(0, 0, longestDays = 6), streaks(10 to Goal.Daily, 16 to Goal.Weekly(2), checked = checked))
    }

    @Test
    fun changingFromDailyToWeekdaysKeepsTheStreak() {
        val checked = listOf(14, 15, 16, 18, 21)
        assertEquals(days(5, 5), streaks(14 to Goal.Daily, 16 to monWedFri, checked = checked))
    }

    @Test
    fun theStartOfTheWeekDecidesWhichWeekADayBelongsTo() {
        val checked = listOf(20, 21)
        assertEquals(1, streaks(0 to Goal.Weekly(2), checked = checked, weekStart = SUNDAY).current)
        assertEquals(0, streaks(0 to Goal.Weekly(2), checked = checked).current)
    }

    @Test
    fun withTheClockSetBackThereIsNoStreak() {
        assertEquals(days(0, 0), streaks(10 to Goal.Daily, checked = listOf(10), today = 5))
    }

    @Test
    fun withoutEntriesThereIsNoStreak() {
        assertEquals(days(0, 0), streaks(10 to Goal.Daily, checked = emptyList()))
    }

    private fun archived(on: Int, vararg goals: Pair<Int, Goal>, checked: List<Int>) =
        history(*goals, checked = checked)
            .let { it.copy(habit = it.habit.copy(archivedOn = december(on))) }
            .streaks(december(22), MONDAY)

    @Test
    fun theStreakOfAnArchivedHabitStandsStill() {
        assertEquals(days(4, 4), archived(16, 10 to Goal.Daily, checked = (12..15).toList()))
    }

    @Test
    fun onceRestoredTheDaysInTheArchiveAreMissed() {
        assertEquals(days(0, 4), streaks(10 to Goal.Daily, checked = (12..15).toList()))
    }

    @Test
    fun theStreakOfAnArchivedWeeklyGoalStandsStill() {
        assertEquals(weeks(2, 2), archived(15, 0 to Goal.Weekly(2), checked = listOf(1, 2, 8, 9)))
    }

    @Test
    fun anArchiveDayStillToComeChangesNothing() {
        assertEquals(days(2, 2), archived(30, 10 to Goal.Daily, checked = listOf(20, 21)))
    }

    @Test
    fun aDayCaughtUpOnJoinsTheStreaksAroundIt() {
        assertEquals(days(1, 2), streaks(10 to Goal.Daily, checked = listOf(18, 19, 21)))
        assertEquals(days(4, 4), streaks(10 to Goal.Daily, checked = listOf(18, 19, 20, 21)))
    }

    @Test
    fun tenYearsAreFast() {
        val first = LocalDate.of(2016, 12, 22)
        val all = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= december(22) }.toList()
        val long = HabitHistory(habit(), listOf(DatedGoal(first, Goal.Daily)), all.associateWith { 1.0 })
        var result: Streaks? = null

        val millis = measureTimeMillis { result = long.streaks(december(22), MONDAY) }

        assertEquals(days(all.size, all.size), result)
        assertTrue("$millis ms", millis < 200)
    }
}

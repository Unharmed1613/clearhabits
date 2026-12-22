package eu.clearhabits.app.core

import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class GoalTest {
    private fun december(day: Int) = LocalDate.of(2026, 12, day)

    @Test
    fun allSevenWeekdaysAreDaily() {
        assertEquals(Goal.Daily, weekdaysGoal(DayOfWeek.entries.toSet()))
        assertEquals(Goal.Weekdays(setOf(MONDAY, FRIDAY)), weekdaysGoal(setOf(MONDAY, FRIDAY)))
    }

    @Test
    fun goalsOutOfRangeAreRefused() {
        assertThrows(IllegalArgumentException::class.java) { weekdaysGoal(emptySet()) }
        assertThrows(IllegalArgumentException::class.java) { Goal.Weekly(0) }
        assertThrows(IllegalArgumentException::class.java) { Goal.Weekly(7) }
    }

    @Test
    fun theGoalOfADayIsTheLatestThatHasBegun() {
        val goals = listOf(DatedGoal(december(1), Goal.Daily), DatedGoal(december(16), Goal.Weekly(3)))

        assertEquals(Goal.Daily, goals.goalOn(december(15)))
        assertEquals(Goal.Weekly(3), goals.goalOn(december(16)))
        assertEquals(Goal.Daily, goals.goalOn(LocalDate.of(2026, 11, 30)))
    }

    @Test
    fun aWeeklyGoalHasNoDueDays() {
        val tuesday = december(22)
        assertTrue(Goal.Daily.isDueDay(tuesday))
        assertFalse(Goal.Weekdays(setOf(MONDAY, WEDNESDAY)).isDueDay(tuesday))
        assertTrue(Goal.Weekdays(setOf(MONDAY, WEDNESDAY)).isDueDay(december(23)))
        assertFalse(Goal.Weekly(3).isDueDay(tuesday))
    }

    @Test
    fun aWeekBeginsOnTheGivenDay() {
        assertEquals(december(14), startOfWeek(december(20), MONDAY))
        assertEquals(december(20), startOfWeek(december(20), SUNDAY))
        assertEquals(december(14), startOfWeek(december(14), MONDAY))
    }
}

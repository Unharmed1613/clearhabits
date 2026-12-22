package eu.clearhabits.app.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderPlannerTest {
    private val today = LocalDate.of(2026, 12, 22)
    private val yesterday = today.minusDays(1)
    private val noon = today.atTime(12, 0)

    private fun slot(time: String, handledOn: LocalDate? = null, open: Boolean = true, id: Long = 1) =
        ReminderSlot(id, LocalTime.parse(time), handledOn, open)

    private fun plan(vararg slots: ReminderSlot, now: LocalDateTime = noon) = planReminders(slots.toList(), now)

    private fun tomorrowAt(hour: Int) = today.plusDays(1).atTime(hour, 0)

    @Test
    fun aPassedTimeIsShownOnceAndComesAgainTomorrow() {
        assertEquals(ReminderPlan(setOf(1), setOf(1), tomorrowAt(8)), plan(slot("08:00", yesterday)))
        assertEquals(ReminderPlan(setOf(1), setOf(1), tomorrowAt(8)), plan(slot("08:00")))
        assertEquals(ReminderPlan(emptySet(), emptySet(), tomorrowAt(8)), plan(slot("08:00", today)))
    }

    @Test
    fun withNothingOpenThePassedTimeIsStillDealtWith() {
        assertEquals(
            ReminderPlan(emptySet(), setOf(1), tomorrowAt(8)),
            plan(slot("08:00", yesterday, open = false)),
        )
    }

    @Test
    fun theEarliestComingTimeIsNext() {
        val plan = plan(slot("18:00", yesterday), slot("08:00", today, id = 2))
        assertEquals(ReminderPlan(emptySet(), emptySet(), today.atTime(18, 0)), plan)
    }

    @Test
    fun withoutSlotsNothingIsNext() {
        assertEquals(ReminderPlan(emptySet(), emptySet(), null), plan())
    }

    @Test
    fun theVeryMinuteCounts() {
        assertEquals(setOf(1L), plan(slot("12:00", yesterday)).show)
    }

    @Test
    fun withTheClockSetBackAReminderDoesNotComeTwiceADay() {
        assertEquals(
            ReminderPlan(emptySet(), emptySet(), tomorrowAt(8)),
            plan(slot("08:00", today), now = today.atTime(7, 0)),
        )
    }

    @Test
    fun aDayFromAWrongClockDoesNotSilenceTheReminder() {
        assertEquals(setOf(1L), plan(slot("08:00", today.plusYears(4))).show)
    }
}

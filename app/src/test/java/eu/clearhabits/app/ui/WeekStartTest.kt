package eu.clearhabits.app.ui

import java.time.DayOfWeek
import org.junit.Assert.assertEquals
import org.junit.Test

class WeekStartTest {
    @Test
    fun theSystemsWordsGiveTheDay() {
        val words = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")
        assertEquals(DayOfWeek.entries.toList(), words.map(::weekStartOf))
    }

    @Test
    fun anythingElseGivesMonday() {
        assertEquals(DayOfWeek.MONDAY, weekStartOf(""))
    }
}

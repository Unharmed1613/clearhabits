package eu.clearhabits.app.data

import eu.clearhabits.app.core.Goal
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GoalTextTest {
    private val texts = mapOf(
        Goal.Daily to "daily",
        Goal.Weekdays(setOf(FRIDAY, MONDAY, WEDNESDAY)) to "weekdays:1,3,5",
        Goal.Weekly(3) to "weekly:3",
    )

    @Test
    fun goalsAreStoredInTheseWords() {
        texts.forEach { (goal, text) -> assertEquals(text, goal.toText()) }
    }

    @Test
    fun theWordsGiveTheGoalsBack() {
        texts.forEach { (goal, text) -> assertEquals(goal, goalFromText(text)) }
    }

    @Test
    fun anythingElseIsRefused() {
        assertThrows(IllegalArgumentException::class.java) { goalFromText("monthly:2") }
    }
}

package eu.clearhabits.app.ui.edit

import eu.clearhabits.app.core.DatedGoal
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.december
import eu.clearhabits.app.core.habit
import eu.clearhabits.app.core.history
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditDraftTest {
    private val named = EditDraft(name = "Lesen")

    @Test
    fun withoutANameItCannotBeSaved() {
        assertFalse(EditDraft().canSave)
        assertFalse(EditDraft(name = " \n ").canSave)
        assertTrue(named.canSave)
    }

    @Test
    fun weekdaysNeedAtLeastOne() {
        assertFalse(named.copy(choice = GoalChoice.WEEKDAYS, weekdays = emptySet()).canSave)
        assertTrue(named.copy(choice = GoalChoice.DAILY, weekdays = emptySet()).canSave)
        assertTrue(named.copy(choice = GoalChoice.WEEKDAYS, weekdays = setOf(MONDAY)).canSave)
    }

    @Test
    fun theChoiceGivesTheGoal() {
        val draft = named.copy(times = 4)
        assertEquals(Goal.Daily, draft.goal())
        assertEquals(Goal.Weekdays(setOf(MONDAY, WEDNESDAY, FRIDAY)), draft.copy(choice = GoalChoice.WEEKDAYS).goal())
        assertEquals(Goal.Weekly(4), draft.copy(choice = GoalChoice.WEEKLY).goal())
        val all = draft.copy(choice = GoalChoice.WEEKDAYS, weekdays = DayOfWeek.entries.toSet())
        assertEquals(Goal.Daily, all.goal())
    }

    @Test
    fun theNameIsOneTidyLine() {
        assertEquals("Mehr Wasser", EditDraft(name = "  Mehr\nWasser ").cleanedName())
        assertEquals("Mehr Wasser", EditDraft(name = "Mehr\r\nWasser").cleanedName())
    }

    @Test
    fun aLongNameIsCutWithoutSplittingAnEmoji() {
        assertEquals("a".repeat(60), EditDraft(name = "a".repeat(80)).cleanedName())
        assertEquals("a".repeat(59), EditDraft(name = "a".repeat(59) + "\uD83D\uDE00").cleanedName())
        assertEquals("a".repeat(58) + "\uD83D\uDE00", EditDraft(name = "a".repeat(58) + "\uD83D\uDE00b").cleanedName())
    }

    @Test
    fun aHabitGivesItsGoalOfTodayAndTheOtherChoicesTheirDefaults() {
        val changed = history(1 to Goal.Daily, 20 to Goal.Weekly(5), 25 to Goal.Daily)

        val draft = draftOf(changed, december(22))

        assertEquals(GoalChoice.WEEKLY, draft.choice)
        assertEquals(5, draft.times)
        assertEquals(EditDraft().weekdays, draft.weekdays)
        assertEquals(1L, draft.habitId)
        assertFalse(draft.reminderOn)
        assertEquals(LocalTime.of(8, 0), draft.reminderTime)
    }

    @Test
    fun aHabitGivesItsLookAndReminder() {
        val habit = habit().copy(name = "Lesen", colorKey = "red", symbolKey = "read", reminderTime = LocalTime.of(21, 30))
        val history = HabitHistory(habit, listOf(DatedGoal(december(1), Goal.Weekdays(setOf(FRIDAY)))), emptyMap())

        assertEquals(
            EditDraft(
                habitId = 1, name = "Lesen", colorKey = "red", symbolKey = "read",
                choice = GoalChoice.WEEKDAYS, weekdays = setOf(FRIDAY),
                reminderOn = true, reminderTime = LocalTime.of(21, 30),
            ),
            draftOf(history, december(22)),
        )
    }
}

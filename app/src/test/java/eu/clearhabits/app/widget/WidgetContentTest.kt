package eu.clearhabits.app.widget

import eu.clearhabits.app.core.DatedGoal
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.WeekProgress
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The day is Tuesday, 22 December 2026, and weeks begin on Monday. */
class WidgetContentTest {
    private fun december(day: Int) = LocalDate.of(2026, 12, day)

    private var lastId = 0L

    private fun habit(name: String, goal: Goal = Goal.Daily, vararg checked: Int, archived: Boolean = false) = HabitHistory(
        Habit(
            id = ++lastId, name = name, colorKey = "teal", symbolKey = "run", createdAt = Instant.EPOCH,
            archivedOn = december(21).takeIf { archived },
        ),
        listOf(DatedGoal(december(1), goal)),
        checked.associate { december(it) to 1.0 },
    )

    private fun content(vararg habits: HabitHistory) = widgetContent(habits.toList(), december(22), DayOfWeek.MONDAY)

    private fun rowOf(history: HabitHistory): WidgetRow? = content(history).rows.singleOrNull()

    private fun WidgetRow?.state() = this?.let { Triple(it.open, it.checked, it.week) }

    @Test
    fun aDailyHabitIsOpenUntilItIsChecked() {
        assertEquals(Triple(true, false, null), rowOf(habit("A")).state())
        assertEquals(Triple(false, true, null), rowOf(habit("A", Goal.Daily, 22)).state())
    }

    @Test
    fun aWeeklyGoalIsOpenOnDaysWithoutACheckUntilItIsReached() {
        assertEquals(Triple(true, false, WeekProgress(1, 3)), rowOf(habit("A", Goal.Weekly(3), 21)).state())
        assertEquals(Triple(false, true, WeekProgress(1, 3)), rowOf(habit("A", Goal.Weekly(3), 22)).state())
        assertEquals(Triple(false, false, WeekProgress(1, 1)), rowOf(habit("A", Goal.Weekly(1), 21)).state())
    }

    @Test
    fun whatIsNotDueOrArchivedIsMissing() {
        assertNull(rowOf(habit("A", Goal.Weekdays(setOf(DayOfWeek.MONDAY)))))
        assertNull(rowOf(habit("A", archived = true)))
    }

    @Test
    fun openHabitsComeFirstAndEachGroupKeepsTheOrder() {
        val content = content(habit("A", Goal.Daily, 22), habit("B"), habit("C", Goal.Weekly(3), 22), habit("D"))

        assertEquals(listOf("B", "D", "A", "C"), content.rows.map { it.name })
        assertEquals(2, content.openCount)
        assertEquals(december(22), content.day)
        assertNull(content.message)
    }

    @Test
    fun withoutRowsItSaysWhy() {
        assertEquals(WidgetMessage.NO_HABITS, content().message)
        assertEquals(WidgetMessage.NO_HABITS, content(habit("A", archived = true)).message)
        assertEquals(WidgetMessage.NOTHING_DUE, content(habit("A", Goal.Weekdays(setOf(DayOfWeek.MONDAY)))).message)
    }
}

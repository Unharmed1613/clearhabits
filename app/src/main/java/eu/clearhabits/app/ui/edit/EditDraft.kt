package eu.clearhabits.app.ui.edit

import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.goalOn
import eu.clearhabits.app.core.weekdaysGoal
import java.text.BreakIterator
import java.time.DayOfWeek
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.time.LocalTime

const val MAX_NAME_LENGTH = 60

enum class GoalChoice { DAILY, WEEKDAYS, WEEKLY }

/** What the form holds. The kinds of goal not chosen keep their settings while it is open. */
data class EditDraft(
    val habitId: Long = 0,
    val name: String = "",
    val colorKey: String = "blue",
    val symbolKey: String = "check",
    val choice: GoalChoice = GoalChoice.DAILY,
    val weekdays: Set<DayOfWeek> = setOf(MONDAY, WEDNESDAY, FRIDAY),
    val times: Int = 3,
    val reminderOn: Boolean = false,
    val reminderTime: LocalTime = LocalTime.of(8, 0),
) {
    val hasGoal: Boolean get() = choice != GoalChoice.WEEKDAYS || weekdays.isNotEmpty()

    val canSave: Boolean get() = hasGoal && cleanedName().isNotEmpty()

    /** Only when [hasGoal]. */
    fun goal(): Goal = when (choice) {
        GoalChoice.DAILY -> Goal.Daily
        GoalChoice.WEEKDAYS -> weekdaysGoal(weekdays)
        GoalChoice.WEEKLY -> Goal.Weekly(times)
    }

    fun cleanedName(): String =
        shortened(name.replace(Regex("[\\r\\n]+"), " ").trim()).trimEnd()
}

/** At most [MAX_NAME_LENGTH] characters, cut between what people see as characters. */
fun shortened(name: String): String {
    if (name.length <= MAX_NAME_LENGTH) return name
    val characters = BreakIterator.getCharacterInstance().apply { setText(name) }
    val end = if (characters.isBoundary(MAX_NAME_LENGTH)) MAX_NAME_LENGTH else characters.preceding(MAX_NAME_LENGTH)
    return name.substring(0, end)
}

fun draftOf(history: HabitHistory, today: LocalDate): EditDraft {
    val habit = history.habit
    val draft = EditDraft(
        habitId = habit.id,
        name = habit.name,
        colorKey = habit.colorKey,
        symbolKey = habit.symbolKey,
        reminderOn = habit.reminderTime != null,
        reminderTime = habit.reminderTime ?: EditDraft().reminderTime,
    )
    return when (val goal = history.goals.goalOn(today)) {
        Goal.Daily -> draft.copy(choice = GoalChoice.DAILY)
        is Goal.Weekdays -> draft.copy(choice = GoalChoice.WEEKDAYS, weekdays = goal.days)
        is Goal.Weekly -> draft.copy(choice = GoalChoice.WEEKLY, times = goal.times)
    }
}

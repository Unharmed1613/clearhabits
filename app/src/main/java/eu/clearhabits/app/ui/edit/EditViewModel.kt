package eu.clearhabits.app.ui.edit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.countsWeeks
import eu.clearhabits.app.core.goalOn
import eu.clearhabits.app.data.HabitRepository
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.launch

/** The form for a new habit ([habitId] 0) or a stored one. */
class EditViewModel(
    private val repository: HabitRepository,
    private val clock: () -> ZonedDateTime,
    private val saved: SavedStateHandle,
    val habitId: Long,
    private val notificationsAllowed: () -> Boolean,
) : ViewModel() {
    var draft by mutableStateOf(EditDraft(habitId))
        private set
    var loading by mutableStateOf(true)
        private set

    /** Saved, or the habit is gone: nothing is left to do here. */
    var finished by mutableStateOf(false)
        private set
    var notificationsOff by mutableStateOf(!notificationsAllowed())
        private set

    private var stored: HabitHistory? = null
    private var original = draft
    private var saving = false

    init {
        val kept = saved.draft()
        if (habitId == 0L) {
            draft = kept ?: draft
            loading = false
        } else {
            viewModelScope.launch {
                val history = repository.history(habitId)
                if (history == null) {
                    finished = true
                } else {
                    stored = history
                    original = draftOf(history, clock().toLocalDate())
                    draft = kept ?: original
                    loading = false
                }
            }
        }
    }

    val isNew: Boolean get() = habitId == 0L

    val hasChanges: Boolean get() = !loading && !finished && draft != original

    /** The goal is another one than the stored habit has today. */
    val goalChanged: Boolean
        get() = !loading && !isNew && draft.hasGoal && draft.goal() != original.goal()

    /** The streak would begin anew, as it turns from days to weeks or back. */
    val startsNewStreak: Boolean
        get() {
            val today = clock().toLocalDate()
            // A goal from today is replaced, so what counts is the one before it.
            val before = stored?.goals?.takeIf { it.first().validFrom < today }?.goalOn(today.minusDays(1))
            return goalChanged && before != null && before.countsWeeks != draft.goal().countsWeeks
        }

    fun edit(change: EditDraft.() -> EditDraft) {
        draft = draft.change()
        saved.keep(draft)
    }

    /** Renews what may have changed outside of the app. */
    fun onResume() {
        notificationsOff = !notificationsAllowed()
    }

    /** Once only, however often it is tapped. */
    fun save() {
        if (saving || loading || !draft.canSave) return
        saving = true
        val now = draft
        val habit = Habit(
            id = habitId,
            name = now.cleanedName(),
            colorKey = now.colorKey,
            symbolKey = now.symbolKey,
            reminderTime = now.reminderTime.takeIf { now.reminderOn },
            createdAt = clock().toInstant(),
        )
        viewModelScope.launch {
            if (isNew) repository.add(habit, now.goal()) else repository.update(habit, now.goal())
            finished = true
        }
    }
}

// Texts and numbers only: a later version of the app may have to read them.

private const val NAME = "name"
private const val COLOR = "color"
private const val SYMBOL = "symbol"
private const val CHOICE = "choice"
private const val WEEKDAYS = "weekdays"
private const val TIMES = "times"
private const val REMINDER_ON = "reminderOn"
private const val REMINDER_TIME = "reminderTime"
private const val HABIT_ID = "habitId"

private val CHOICES = mapOf(
    "daily" to GoalChoice.DAILY, "weekdays" to GoalChoice.WEEKDAYS, "weekly" to GoalChoice.WEEKLY,
)

private fun SavedStateHandle.keep(draft: EditDraft) {
    this[HABIT_ID] = draft.habitId
    this[NAME] = draft.name
    this[COLOR] = draft.colorKey
    this[SYMBOL] = draft.symbolKey
    this[CHOICE] = CHOICES.entries.first { it.value == draft.choice }.key
    this[WEEKDAYS] = draft.weekdays.map { it.value }.toIntArray()
    this[TIMES] = draft.times
    this[REMINDER_ON] = draft.reminderOn
    this[REMINDER_TIME] = draft.reminderTime.toString()
}

/** What [keep] has stored, or null when nothing has been changed yet. */
private fun SavedStateHandle.draft(): EditDraft? {
    val name = get<String>(NAME) ?: return null
    val start = EditDraft()
    return EditDraft(
        habitId = get<Long>(HABIT_ID) ?: 0,
        name = name,
        colorKey = get<String>(COLOR) ?: start.colorKey,
        symbolKey = get<String>(SYMBOL) ?: start.symbolKey,
        choice = CHOICES[get<String>(CHOICE)] ?: start.choice,
        weekdays = get<IntArray>(WEEKDAYS)?.map(DayOfWeek::of)?.toSet() ?: start.weekdays,
        times = get<Int>(TIMES) ?: start.times,
        reminderOn = get<Boolean>(REMINDER_ON) ?: start.reminderOn,
        reminderTime = get<String>(REMINDER_TIME)?.let(LocalTime::parse) ?: start.reminderTime,
    )
}

package eu.clearhabits.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearhabits.app.core.DayCell
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.Streaks
import eu.clearhabits.app.core.goalOn
import eu.clearhabits.app.core.lastDay
import eu.clearhabits.app.core.monthDays
import eu.clearhabits.app.core.streaks
import eu.clearhabits.app.data.HabitRepository
import eu.clearhabits.app.ui.NoUndo
import eu.clearhabits.app.ui.UndoMessage
import eu.clearhabits.app.ui.UndoOffers
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One month of the history, and whether there are others before and after it. */
data class MonthPage(val month: YearMonth, val days: List<DayCell>, val hasPrevious: Boolean, val hasNext: Boolean)

sealed interface DetailState {
    data object Loading : DetailState

    /** Deleted, here or elsewhere. */
    data object Gone : DetailState

    data class Shown(
        val habit: Habit,
        val goal: Goal,
        val streaks: Streaks,
        val weekStart: DayOfWeek,
        val today: LocalDate,
        val page: MonthPage,
    ) : DetailState
}

class DetailViewModel(
    private val repository: HabitRepository,
    private val clock: () -> ZonedDateTime,
    private val weekStart: () -> DayOfWeek,
    private val habitId: Long,
    private val undo: UndoOffers = NoUndo,
) : ViewModel() {
    private val surroundings = MutableStateFlow(look())

    /** Null for the last month there is. */
    private val chosenMonth = MutableStateFlow<YearMonth?>(null)

    val state: StateFlow<DetailState> =
        combine(repository.histories, surroundings, chosenMonth) { histories, (day, firstDay), month ->
            val history = histories.firstOrNull { it.habit.id == habitId }
            if (history == null) {
                DetailState.Gone
            } else {
                DetailState.Shown(
                    habit = history.habit,
                    goal = history.goals.goalOn(day),
                    streaks = history.streaks(day, firstDay),
                    weekStart = firstDay,
                    today = day,
                    page = history.page(month, day),
                )
            }
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState.Loading)

    /** Renews what may have changed outside of the app. */
    fun onResume() {
        surroundings.value = look()
    }

    /** Kept within the months from the first goal to the last day that counts. */
    fun showMonth(month: YearMonth) {
        chosenMonth.value = month
    }

    fun setChecked(day: LocalDate, checked: Boolean) {
        viewModelScope.launch { repository.setChecked(habitId, day, checked) }
    }

    fun archive() {
        viewModelScope.launch {
            repository.archive(habitId)
            undo.offer(UndoMessage.ARCHIVED, habitId) { repository.restore(habitId) }
        }
    }

    fun restore() {
        undo.withdraw(UndoMessage.ARCHIVED, habitId)
        viewModelScope.launch { repository.restore(habitId) }
    }

    fun delete() {
        viewModelScope.launch {
            // The screen closes as soon as the habit is gone, and the offer must still be made.
            withContext(NonCancellable) {
                repository.delete(habitId)?.let { undo.offer(UndoMessage.DELETED, habitId) { repository.putBack(it) } }
            }
        }
    }

    private fun HabitHistory.page(chosen: YearMonth?, today: LocalDate): MonthPage {
        val first = YearMonth.from(goals.first().validFrom)
        // Not before the first, as after the clock was set back.
        val last = maxOf(first, YearMonth.from(habit.lastDay(today)))
        val month = (chosen ?: last).coerceIn(first, last)
        return MonthPage(month, monthDays(month, today), hasPrevious = month > first, hasNext = month < last)
    }

    private fun look(): Pair<LocalDate, DayOfWeek> = clock().toLocalDate() to weekStart()
}

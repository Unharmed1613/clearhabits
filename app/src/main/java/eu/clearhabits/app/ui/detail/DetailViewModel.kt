package eu.clearhabits.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.Streaks
import eu.clearhabits.app.core.goalOn
import eu.clearhabits.app.core.streaks
import eu.clearhabits.app.data.HabitRepository
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetailState {
    data object Loading : DetailState

    /** Deleted, here or elsewhere. */
    data object Gone : DetailState

    data class Shown(
        val habit: Habit,
        val goal: Goal,
        val streaks: Streaks,
        val weekStart: DayOfWeek,
    ) : DetailState
}

class DetailViewModel(
    private val repository: HabitRepository,
    private val clock: () -> ZonedDateTime,
    private val weekStart: () -> DayOfWeek,
    private val habitId: Long,
) : ViewModel() {
    private val surroundings = MutableStateFlow(look())

    val state: StateFlow<DetailState> =
        combine(repository.histories, surroundings) { histories, (day, firstDay) ->
            val history = histories.firstOrNull { it.habit.id == habitId }
            if (history == null) DetailState.Gone
            else DetailState.Shown(history.habit, history.goals.goalOn(day), history.streaks(day, firstDay), firstDay)
        }
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState.Loading)

    /** Renews what may have changed outside of the app. */
    fun onResume() {
        surroundings.value = look()
    }

    fun delete() {
        viewModelScope.launch { repository.delete(habitId) }
    }

    private fun look(): Pair<LocalDate, DayOfWeek> = clock().toLocalDate() to weekStart()
}

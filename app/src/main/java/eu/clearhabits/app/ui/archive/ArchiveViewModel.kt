package eu.clearhabits.app.ui.archive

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
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** An archived habit with the goal it ended with; [from] is its first day. */
data class ArchivedItem(val habit: Habit, val goal: Goal, val from: LocalDate, val streaks: Streaks)

class ArchiveViewModel(
    repository: HabitRepository,
    private val clock: () -> ZonedDateTime,
    private val weekStart: () -> DayOfWeek,
) : ViewModel() {
    /** Null until they have been read. The latest archived comes first. */
    val items: StateFlow<List<ArchivedItem>?> = repository.histories
        .map { histories ->
            val today = clock().toLocalDate()
            histories
                .filter { it.habit.archivedOn != null }
                .sortedByDescending { it.habit.archivedOn }
                .map {
                    ArchivedItem(
                        habit = it.habit,
                        goal = it.goals.goalOn(it.habit.archivedOn ?: today),
                        from = it.goals.first().validFrom,
                        streaks = it.streaks(today, weekStart()),
                    )
                }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

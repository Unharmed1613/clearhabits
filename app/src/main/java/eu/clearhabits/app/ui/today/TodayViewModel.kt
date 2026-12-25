package eu.clearhabits.app.ui.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import eu.clearhabits.app.core.DayCell
import eu.clearhabits.app.core.DayStatus
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.Section
import eu.clearhabits.app.core.Streaks
import eu.clearhabits.app.core.goalOn
import eu.clearhabits.app.core.recentDays
import eu.clearhabits.app.core.statusOn
import eu.clearhabits.app.core.streaks
import eu.clearhabits.app.data.HabitRepository
import eu.clearhabits.app.data.Settings
import eu.clearhabits.app.reminders.BatteryLimit
import eu.clearhabits.app.reminders.ReminderProblem
import eu.clearhabits.app.ui.NoUndo
import eu.clearhabits.app.ui.UndoMessage
import eu.clearhabits.app.ui.UndoOffers
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Which habits show: those due on the day, or all. */
enum class TodayFilter { DUE, ALL }

/** [recent] are the six days before the one shown. */
data class HabitItem(
    val habit: Habit,
    val goal: Goal,
    val status: DayStatus,
    val streaks: Streaks,
    val recent: List<DayCell>,
)

/** [open], [done] and [all] are in the order people gave them, without archived habits. */
data class TodayState(
    val loading: Boolean,
    val day: LocalDate,
    val weekStart: DayOfWeek,
    val filter: TodayFilter,
    val open: List<HabitItem> = emptyList(),
    val done: List<HabitItem> = emptyList(),
    val all: List<HabitItem> = emptyList(),
    val archivedCount: Int = 0,
    /** Why reminders do not arrive; null when they do or when nothing reminds. */
    val problem: ReminderProblem? = null,
)

class TodayViewModel(
    private val repository: HabitRepository,
    settings: Settings,
    private val clock: () -> ZonedDateTime,
    private val weekStart: () -> DayOfWeek,
    private val notificationsAllowed: () -> Boolean,
    private val batteryLimit: () -> BatteryLimit = { BatteryLimit.NONE },
    private val undo: UndoOffers = NoUndo,
) : ViewModel() {
    /** What the state depends on besides the stored data. */
    private data class Surroundings(
        val day: LocalDate,
        val weekStart: DayOfWeek,
        val problem: ReminderProblem?,
        val filter: TodayFilter,
    )

    private val surroundings = MutableStateFlow(look(TodayFilter.DUE))

    val state: StateFlow<TodayState> =
        combine(repository.histories, settings.eveningNotice, surroundings, ::stateOf)
            .flowOn(Dispatchers.Default)
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(5_000),
                surroundings.value.run { TodayState(loading = true, day, weekStart, filter) },
            )

    fun setFilter(filter: TodayFilter) = surroundings.update { it.copy(filter = filter) }

    /** The large circle: the row may move away, so a check can be taken back below it. */
    fun checkToday(id: Long, day: LocalDate, checked: Boolean) {
        viewModelScope.launch {
            repository.setChecked(id, day, checked)
            if (checked) undo.offer(UndoMessage.CHECKED, id) { repository.setChecked(id, day, false) }
            else undo.withdraw(UndoMessage.CHECKED, id)
        }
    }

    /** [day] is the one the screen showed when it was tapped. */
    fun setChecked(id: Long, day: LocalDate, checked: Boolean) {
        viewModelScope.launch { repository.setChecked(id, day, checked) }
    }

    /** [ids] are those of [TodayState.all], in their new order. */
    fun reorder(ids: List<Long>) {
        viewModelScope.launch { repository.reorder(ids) }
    }

    /** Renews what may have changed outside of the app. */
    fun onResume() = surroundings.update { look(it.filter) }

    /** For as long as the screen shows: the new day begins at midnight, or when the clock is set. */
    suspend fun keepCurrent() {
        while (true) {
            onResume()
            val now = clock()
            val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            delay(Duration.between(now, midnight).toMillis().coerceIn(1, 60_000))
        }
    }

    private fun look(filter: TodayFilter) =
        Surroundings(clock().toLocalDate(), weekStart(), problem(), filter)

    /** One at a time: without notifications, the background does not matter. */
    private fun problem(): ReminderProblem? = when {
        !notificationsAllowed() -> ReminderProblem.NOTIFICATIONS_OFF
        batteryLimit() == BatteryLimit.BLOCKED -> ReminderProblem.BACKGROUND_BLOCKED
        else -> null
    }

    private fun stateOf(histories: List<HabitHistory>, eveningNotice: Boolean, now: Surroundings): TodayState {
        val (current, archived) = histories.partition { it.habit.archivedOn == null }
        val items = current.map { history ->
            HabitItem(
                habit = history.habit,
                goal = history.goals.goalOn(now.day),
                status = history.statusOn(now.day, now.weekStart),
                streaks = history.streaks(now.day, now.weekStart),
                recent = history.recentDays(now.day),
            )
        }
        val anythingReminds = eveningNotice || items.any { it.habit.reminderTime != null }
        return TodayState(
            loading = false,
            day = now.day,
            weekStart = now.weekStart,
            filter = now.filter,
            open = items.filter { it.status.section == Section.OPEN },
            done = items.filter { it.status.section == Section.DONE },
            all = items,
            archivedCount = archived.size,
            problem = now.problem.takeIf { anythingReminds },
        )
    }
}

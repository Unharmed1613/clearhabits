package eu.clearhabits.app.reminders

import eu.clearhabits.app.core.EVENING_SLOT
import eu.clearhabits.app.core.ReminderSlot
import eu.clearhabits.app.core.Section
import eu.clearhabits.app.core.planReminders
import eu.clearhabits.app.core.statusOn
import eu.clearhabits.app.data.HabitRepository
import eu.clearhabits.app.data.Settings
import java.time.DayOfWeek
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Brings notifications and the alarm in line with the stored habits and settings. */
class Reminders(
    private val repository: HabitRepository,
    private val settings: Settings,
    private val notifier: Notifier,
    private val alarm: AlarmSetter,
    private val clock: () -> ZonedDateTime,
    private val weekStart: () -> DayOfWeek,
) {
    // An alarm and a start of the app can come at once; each would show the same reminder.
    private val mutex = Mutex()

    /** Changes nothing that would call the repository's onChanged, which leads here. */
    suspend fun refresh(): Unit = withContext(Dispatchers.Default) { mutex.withLock { plan() } }

    private suspend fun plan() {
        val now = clock()
        val today = now.toLocalDate()
        val firstDay = weekStart()
        val habits = repository.histories.first()
            .filter { it.habit.archivedOn == null }
            .map { it to it.statusOn(today, firstDay) }
        val openCount = habits.count { (_, status) -> status.section == Section.OPEN }
        val remindedOn = repository.remindedOn()

        val slots = habits.mapNotNull { (history, status) ->
            val habit = history.habit
            habit.reminderTime?.let { ReminderSlot(habit.id, it, remindedOn[habit.id], status.section == Section.OPEN) }
        }
        val eveningOn = settings.eveningNotice.first()
        val evening =
            if (eveningOn) {
                val time = settings.eveningTime.first()
                listOf(ReminderSlot(EVENING_SLOT, time, settings.eveningShownOn.first(), openCount > 0))
            } else {
                emptyList()
            }
        val plan = planReminders(slots + evening, now.toLocalDateTime())

        // First, so that a failure further down does not leave the app without an alarm.
        alarm.set(plan.nextAt?.atZone(now.zone)?.toInstant())
        for ((history, status) in habits) {
            if (history.habit.id in plan.show) notifier.showReminder(history, status, now)
        }
        if (EVENING_SLOT in plan.show) notifier.showEvening(openCount, now)
        val handledHabits = plan.handled - EVENING_SLOT
        if (handledHabits.isNotEmpty()) repository.markReminded(handledHabits, today)
        if (EVENING_SLOT in plan.handled) settings.markEveningShown(today)

        notifier.keepOnly(
            openHabitIds = slots.filter { it.open }.map { it.id }.toSet(),
            openCount = if (eveningOn) openCount else 0,
            now = now,
        )
    }
}

package eu.clearhabits.app.widget

import eu.clearhabits.app.data.HabitRepository
import eu.clearhabits.app.reminders.AlarmSetter
import java.time.DayOfWeek
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** The widgets on the home screen; tests bring their own. */
interface WidgetHost {
    fun widgetIds(): Set<Int>
    fun show(widgetId: Int, content: WidgetContent)
}

/** Brings the widgets in line with the stored habits and the day. */
class Widgets(
    private val repository: HabitRepository,
    private val host: WidgetHost,
    private val newDay: AlarmSetter,
    private val clock: () -> ZonedDateTime,
    private val weekStart: () -> DayOfWeek,
) {
    // Without it, an older state could overtake a newer one.
    private val mutex = Mutex()

    suspend fun refresh(): Unit = withContext(Dispatchers.Default) {
        mutex.withLock {
            val now = clock()
            val today = now.toLocalDate()
            val ids = host.widgetIds()

            // First, so that a failure further down does not leave the widgets without the next day.
            newDay.set(if (ids.isEmpty()) null else today.plusDays(1).atStartOfDay(now.zone).toInstant())
            if (ids.isEmpty()) return@withLock

            val content = widgetContent(repository.histories.first(), today, weekStart())
            for (id in ids) host.show(id, content)
        }
    }
}

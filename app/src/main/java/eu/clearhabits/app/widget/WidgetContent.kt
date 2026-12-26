package eu.clearhabits.app.widget

import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.Section
import eu.clearhabits.app.core.WeekProgress
import eu.clearhabits.app.core.statusOn
import java.time.DayOfWeek
import java.time.LocalDate

/** [open] is what the evening notice counts: there is still something to do that day. */
data class WidgetRow(
    val habitId: Long,
    val name: String,
    val colorKey: String,
    val symbolKey: String,
    val week: WeekProgress?,
    val checked: Boolean,
    val open: Boolean,
)

enum class WidgetMessage { NO_HABITS, NOTHING_DUE }

/** What the widget says about [day]. [message] stands in for the rows when there are none. */
data class WidgetContent(val day: LocalDate, val rows: List<WidgetRow>, val message: WidgetMessage?) {
    val openCount: Int get() = rows.count { it.open }
}

/** The habits due on [day], what is open first. */
fun widgetContent(histories: List<HabitHistory>, day: LocalDate, weekStart: DayOfWeek): WidgetContent {
    val current = histories.filter { it.habit.archivedOn == null }
    val rows = current.mapNotNull { history ->
        val status = history.statusOn(day, weekStart)
        if (status.section == Section.NOT_DUE) return@mapNotNull null
        history.habit.run { WidgetRow(id, name, colorKey, symbolKey, status.week, status.checked, status.section == Section.OPEN) }
    }
    return WidgetContent(
        day = day,
        rows = rows.filter { it.open } + rows.filter { !it.open },
        message = when {
            current.isEmpty() -> WidgetMessage.NO_HABITS
            rows.isEmpty() -> WidgetMessage.NOTHING_DUE
            else -> null
        },
    )
}

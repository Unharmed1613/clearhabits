package eu.clearhabits.app.ui

import android.content.res.Resources
import eu.clearhabits.app.R
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.StreakUnit
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

val Resources.locale: Locale get() = configuration.locales[0]

/** All seven days, beginning with [weekStart]. */
fun weekFrom(weekStart: DayOfWeek): List<DayOfWeek> = List(7) { weekStart.plus(it.toLong()) }

fun goalText(res: Resources, goal: Goal, weekStart: DayOfWeek): String = when (goal) {
    Goal.Daily -> res.getString(R.string.daily)
    is Goal.Weekdays -> weekFrom(weekStart).filter { it in goal.days }
        .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, res.locale) }
    is Goal.Weekly -> res.getQuantityString(R.plurals.times_a_week, goal.times, goal.times)
}

fun streakText(res: Resources, count: Int, unit: StreakUnit): String = res.getQuantityString(
    when (unit) {
        StreakUnit.DAYS -> R.plurals.days_in_a_row
        StreakUnit.WEEKS -> R.plurals.weeks_in_a_row
    },
    count,
    count,
)

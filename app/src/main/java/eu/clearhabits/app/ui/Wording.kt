package eu.clearhabits.app.ui

import android.content.res.Resources
import android.text.format.DateFormat
import eu.clearhabits.app.R
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.StreakUnit
import eu.clearhabits.app.core.Streaks
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.TextStyle
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

val Resources.locale: Locale get() = configuration.locales[0]

/** Weekday, day and month, the way the language writes them. */
fun dayText(res: Resources, day: LocalDate): String = dateFormat(res.locale, "EEEEMMMMd").format(day)

fun dateText(res: Resources, day: LocalDate): String = dateFormat(res.locale, "yMMMMd").format(day)

fun monthText(res: Resources, month: YearMonth): String = dateFormat(res.locale, "yMMMM").format(month)

/** From when to when; the first year only where it differs. */
fun periodText(res: Resources, from: LocalDate, to: LocalDate): String {
    val start = dateFormat(res.locale, if (from.year == to.year) "MMMd" else "yMMMd").format(from)
    return res.getString(R.string.period, start, dateFormat(res.locale, "yMMMd").format(to))
}

/** A date or time with the parts of [skeleton], in the order and with the signs and digits of the language. */
internal fun dateFormat(locale: Locale, skeleton: String): DateTimeFormatter = formats.getOrPut(locale to skeleton) {
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
        .withDecimalStyle(DecimalStyle.of(locale))
}

// Finding the pattern is slow, and a list has many days.
private val formats = ConcurrentHashMap<Pair<Locale, String>, DateTimeFormatter>()

/** All seven days, beginning with [weekStart]. */
fun weekFrom(weekStart: DayOfWeek): List<DayOfWeek> = List(7) { weekStart.plus(it.toLong()) }

fun goalText(res: Resources, goal: Goal, weekStart: DayOfWeek): String = when (goal) {
    Goal.Daily -> res.getString(R.string.daily)
    is Goal.Weekdays -> weekFrom(weekStart).filter { it in goal.days }
        .joinToString(listComma(res.locale)) { it.getDisplayName(TextStyle.SHORT, res.locale) }
    is Goal.Weekly -> res.getQuantityString(R.plurals.times_a_week, goal.times, goal.times)
}

/** What stands between the parts of a list. */
private fun listComma(locale: Locale): String = when (locale.language) {
    "ar" -> "، "
    "zh" -> "、"
    else -> ", "
}

fun streakText(res: Resources, count: Int, unit: StreakUnit): String = res.getQuantityString(
    when (unit) {
        StreakUnit.DAYS -> R.plurals.days_in_a_row
        StreakUnit.WEEKS -> R.plurals.weeks_in_a_row
    },
    count,
    count,
)

/** A number of days or weeks, without saying that they were in a row. */
fun streakLength(res: Resources, count: Int, unit: StreakUnit): String = res.getQuantityString(
    when (unit) {
        StreakUnit.DAYS -> R.plurals.days
        StreakUnit.WEEKS -> R.plurals.weeks
    },
    count,
    count,
)

/** The longest streak in the present unit, and the one from before the unit changed. */
fun longestText(res: Resources, streaks: Streaks): String {
    val days = streakLength(res, streaks.longestDays, StreakUnit.DAYS)
    val weeks = streakLength(res, streaks.longestWeeks, StreakUnit.WEEKS)
    return when (streaks.unit) {
        StreakUnit.DAYS -> if (streaks.longestWeeks == 0) days else res.getString(R.string.earlier, days, weeks)
        StreakUnit.WEEKS -> if (streaks.longestDays == 0) weeks else res.getString(R.string.earlier, weeks, days)
    }
}

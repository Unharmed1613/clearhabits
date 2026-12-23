package eu.clearhabits.app.data

import eu.clearhabits.app.core.DayMark
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.cell
import eu.clearhabits.app.core.goalOn
import eu.clearhabits.app.core.lastDay
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.util.Locale

/**
 * One line per day and one column per habit, to look at in a spreadsheet: 1 = checked off,
 * 0 = missed, empty = not due or still open. It cannot be read back.
 */
fun csvOf(histories: List<HabitHistory>, today: LocalDate, locale: Locale, dateHeader: String): String {
    // Spreadsheets expect a semicolon where the comma is the decimal sign.
    val separator = if (DecimalFormatSymbols.getInstance(locale).decimalSeparator == ',') ";" else ","
    val first = histories.flatMap { it.entries.keys + it.goals.first().validFrom }.minOrNull()
    val last = (histories.flatMap { it.entries.keys } + today).max()
    return buildString {
        // Without the mark, spreadsheets take the file for one in an old encoding.
        append('\uFEFF')
        appendLine(listOf(quoted(dateHeader)) + histories.map { quoted(it.habit.name) }, separator)
        generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.forEach { day ->
            appendLine(listOf(day.toString()) + histories.map { it.valueOn(day, today) }, separator)
        }
    }
}

private fun StringBuilder.appendLine(cells: List<String>, separator: String) {
    cells.joinTo(this, separator)
    append("\r\n")
}

private fun HabitHistory.valueOn(day: LocalDate, today: LocalDate): String = when (cell(day, today).mark) {
    DayMark.DONE, DayMark.EXTRA -> "1"
    // A weekly goal misses weeks, not days, and the last day may still be done.
    DayMark.OPEN -> if (goals.goalOn(day) is Goal.Weekly || day == habit.lastDay(today)) "" else "0"
    DayMark.FREE, DayMark.OUTSIDE -> ""
}

/** An apostrophe keeps a spreadsheet from calculating a name such as =1+1. */
private fun quoted(text: String): String {
    val safe = if (text.firstOrNull() in setOf('=', '+', '-', '@', '\t', '\r')) "'$text" else text
    return "\"" + safe.replace("\"", "\"\"") + "\""
}

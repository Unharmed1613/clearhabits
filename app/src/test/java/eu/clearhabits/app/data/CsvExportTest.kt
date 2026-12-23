package eu.clearhabits.app.data

import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.december
import eu.clearhabits.app.core.history
import java.time.DayOfWeek.MONDAY
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

/** Today is Tuesday, 22 December 2026. */
class CsvExportTest {
    private fun named(name: String, history: HabitHistory) = history.copy(habit = history.habit.copy(name = name))

    private fun csv(vararg histories: HabitHistory, locale: Locale = Locale.GERMANY) =
        csvOf(histories.toList(), december(22), locale, "Datum")

    private fun lines(vararg lines: String) = "\uFEFF" + lines.joinToString("") { it + "\r\n" }

    @Test
    fun aLineForEachDayAndAColumnForEachHabit() {
        val run = named("Run", history(19 to Goal.Daily, checked = listOf(19, 21)))
        val read = named("Read", history(19 to Goal.Weekdays(setOf(MONDAY)), checked = listOf(20)))

        val expected = lines(
            "\"Datum\";\"Run\";\"Read\"",
            "2026-12-19;1;",
            "2026-12-20;0;1",
            "2026-12-21;1;0",
            "2026-12-22;;",
        )
        assertEquals(expected, csv(run, read))
    }

    @Test
    fun whereADecimalPointIsWrittenACommaSeparates() {
        val run = named("Run", history(22 to Goal.Daily, checked = listOf(22)))
        assertEquals(lines("\"Datum\",\"Run\"", "2026-12-22,1"), csv(run, locale = Locale.US))
    }

    @Test
    fun namesAreTextWhateverTheyBeginWith() {
        val today = history(22 to Goal.Daily)
        val names = listOf("a \"b\"", "=1+1", "+1", "-1", "@x")
        assertEquals(
            lines("\"Datum\";\"a \"\"b\"\"\";\"'=1+1\";\"'+1\";\"'-1\";\"'@x\"", "2026-12-22;;;;;"),
            csv(*names.map { named(it, today) }.toTypedArray()),
        )
    }

    @Test
    fun noDayOfAWeeklyGoalIsMissed() {
        val weekly = named("W", history(20 to Goal.Weekly(2), checked = listOf(21)))
        assertEquals(lines("\"Datum\";\"W\"", "2026-12-20;", "2026-12-21;1", "2026-12-22;"), csv(weekly))
    }

    @Test
    fun nothingIsMissedOnceArchived() {
        val ended = named("E", history(18 to Goal.Daily, checked = listOf(18)))
            .let { it.copy(habit = it.habit.copy(archivedOn = december(20))) }
        assertEquals(
            lines("\"Datum\";\"E\"", "2026-12-18;1", "2026-12-19;0", "2026-12-20;", "2026-12-21;", "2026-12-22;"),
            csv(ended),
        )
    }

    @Test
    fun entriesOutsideOfTheTimeOfTheHabitAreThere() {
        val odd = named("O", history(22 to Goal.Daily, checked = listOf(21, 23)))
        assertEquals(lines("\"Datum\";\"O\"", "2026-12-21;1", "2026-12-22;", "2026-12-23;1"), csv(odd))
    }

    @Test
    fun withoutHabitsThereIsOnlyTheHeader() {
        assertEquals(lines("\"Datum\""), csv())
    }
}

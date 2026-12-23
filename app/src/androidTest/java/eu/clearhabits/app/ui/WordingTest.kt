package eu.clearhabits.app.ui

import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.StreakUnit
import eu.clearhabits.app.core.Streaks
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.SUNDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.LocalDate
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class WordingTest {
    private val german = resources("de-DE")
    private val english = resources("en-US")

    private fun resources(language: String): Resources {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val config = Configuration(context.resources.configuration)
        config.setLocales(LocaleList(Locale.forLanguageTag(language)))
        return context.createConfigurationContext(config).resources
    }

    @Test
    fun goalsInGerman() {
        assertEquals("Täglich", goalText(german, Goal.Daily, MONDAY))
        assertEquals("Mo., Mi., Fr.", goalText(german, Goal.Weekdays(setOf(FRIDAY, WEDNESDAY, MONDAY)), MONDAY))
        assertEquals("Mo., So.", goalText(german, Goal.Weekdays(setOf(SUNDAY, MONDAY)), MONDAY))
        assertEquals("So., Mo.", goalText(german, Goal.Weekdays(setOf(SUNDAY, MONDAY)), SUNDAY))
        assertEquals("1-mal pro Woche", goalText(german, Goal.Weekly(1), MONDAY))
        assertEquals("3-mal pro Woche", goalText(german, Goal.Weekly(3), MONDAY))
    }

    @Test
    fun goalsInEnglish() {
        assertEquals("Daily", goalText(english, Goal.Daily, MONDAY))
        assertEquals("Mon, Fri", goalText(english, Goal.Weekdays(setOf(FRIDAY, MONDAY)), MONDAY))
        assertEquals("Once a week", goalText(english, Goal.Weekly(1), MONDAY))
        assertEquals("3 times a week", goalText(english, Goal.Weekly(3), MONDAY))
    }

    @Test
    fun streaksInGerman() {
        assertEquals("1 Tag in Folge", streakText(german, 1, StreakUnit.DAYS))
        assertEquals("12 Tage in Folge", streakText(german, 12, StreakUnit.DAYS))
        assertEquals("1 Woche in Folge", streakText(german, 1, StreakUnit.WEEKS))
        assertEquals("4 Wochen in Folge", streakText(german, 4, StreakUnit.WEEKS))
    }

    @Test
    fun streaksInEnglish() {
        assertEquals("1 day in a row", streakText(english, 1, StreakUnit.DAYS))
        assertEquals("12 days in a row", streakText(english, 12, StreakUnit.DAYS))
        assertEquals("4 weeks in a row", streakText(english, 4, StreakUnit.WEEKS))
    }

    @Test
    fun aPeriodNamesTheFirstYearOnlyWhenItDiffers() {
        val end = LocalDate.of(2026, 12, 22)
        assertEquals("10. Dez. – 22. Dez. 2026", periodText(german, LocalDate.of(2026, 12, 10), end))
        assertEquals("10. Dez. 2025 – 22. Dez. 2026", periodText(german, LocalDate.of(2025, 12, 10), end))
        assertEquals("Dec 10 – Dec 22, 2026", periodText(english, LocalDate.of(2026, 12, 10), end))
        assertEquals("22. Dezember 2026", dateText(german, end))
    }

    @Test
    fun theLongestStreakKeepsDaysAndWeeksApart() {
        assertEquals("12 Tage", longestText(german, Streaks(3, StreakUnit.DAYS, 12, 0)))
        assertEquals("1 Tag, früher 6 Wochen", longestText(german, Streaks(1, StreakUnit.DAYS, 1, 6)))
        assertEquals("6 Wochen, früher 40 Tage", longestText(german, Streaks(2, StreakUnit.WEEKS, 40, 6)))
        assertEquals("0 Wochen, früher 40 Tage", longestText(german, Streaks(0, StreakUnit.WEEKS, 40, 0)))
        assertEquals("6 weeks, earlier 40 days", longestText(english, Streaks(2, StreakUnit.WEEKS, 40, 6)))
    }
}

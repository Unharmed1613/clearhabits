package eu.clearhabits.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.R
import eu.clearhabits.app.core.StreakUnit
import eu.clearhabits.app.ui.detail.DetailScreen
import eu.clearhabits.app.ui.detail.DetailState
import eu.clearhabits.app.ui.detail.DetailViewModel
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The detail screen on storage of its own. The day is Tuesday, 22 December 2026. */
@RunWith(AndroidJUnit4::class)
class MonthCalendarTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val fixture = Fixture()
    private lateinit var model: DetailViewModel

    @After
    fun tearDown() = fixture.close()

    private fun show(id: Long) {
        model = DetailViewModel(fixture.repository, { fixture.now }, { DayOfWeek.MONDAY }, id)
        compose.setContent {
            ClearHabitsTheme(darkTheme = false) { DetailScreen(model, onBack = {}, onEdit = {}) }
        }
        compose.waitFor(fixture.text(R.string.longest_streak))
    }

    private fun day(day: Int) = LocalDate.of(2026, 12, day)

    private fun shownMonth() = (model.state.value as DetailState.Shown).page.month

    private fun arrow(label: Int) = compose.onNodeWithContentDescription(fixture.text(label)).performScrollTo()

    @Test
    fun aCheckInTheCalendarJoinsTheStreaksAroundIt() {
        val id = runBlocking {
            fixture.add("Laufen").also { id ->
                for (day in listOf(13, 14, 16)) fixture.repository.setChecked(id, day(day), true)
            }
        }
        show(id)
        compose.waitFor(streakLength(fixture.context.resources, 2, StreakUnit.DAYS))

        compose.onNode(dayCell("Laufen", day(15)) and isOff()).performScrollTo().performClick()

        compose.waitFor(dayCell("Laufen", day(15)) and isOn())
        compose.waitFor(streakLength(fixture.context.resources, 4, StreakUnit.DAYS))
        assertEquals((13..16).map(::day).toSet(), runBlocking { fixture.repository.history(id)!!.entries.keys })
    }

    @Test
    fun onlyDaysOfTheHabitCanBeChecked() {
        show(runBlocking { fixture.add("Laufen") })

        assertEquals(11, compose.onAllNodes(isToggleable()).fetchSemanticsNodes().size)
        val today = "Laufen, ${dayText(fixture.context.resources, fixture.today)}, ${fixture.text(R.string.is_today)}"
        compose.onNode(isToggleable() and hasContentDescription(today)).assertExists()
        compose.onNode(dayCell("Laufen", day(11))).assertDoesNotExist()
        compose.onNode(dayCell("Laufen", day(23))).assertDoesNotExist()
    }

    @Test
    fun theMonthsReachFromTheFirstDayToToday() {
        show(runBlocking { fixture.add("Laufen", daysAgo = 40) })
        assertEquals(YearMonth.of(2026, 12), shownMonth())
        arrow(R.string.next_month).assertIsNotEnabled()

        arrow(R.string.previous_month).performClick()
        compose.waitUntil(20_000) { shownMonth() == YearMonth.of(2026, 11) }
        compose.waitFor(dayCell("Laufen", LocalDate.of(2026, 11, 12)))
        arrow(R.string.previous_month).assertIsNotEnabled()
        model.showMonth(YearMonth.of(2020, 1))
        compose.waitForIdle()
        assertEquals(YearMonth.of(2026, 11), shownMonth())

        arrow(R.string.next_month).assertIsEnabled().performClick()
        compose.waitUntil(20_000) { shownMonth() == YearMonth.of(2026, 12) }
    }

    @Test
    fun anArchivedHabitCanOnlyBeLookedAtUntilItIsRestored() {
        val id = runBlocking {
            fixture.add("Laufen").also { fixture.repository.setChecked(it, day(21), true) }
        }
        show(id)

        compose.onNodeWithContentDescription(fixture.text(R.string.more_options)).performClick()
        compose.onNodeWithText(fixture.text(R.string.archive_verb)).performClick()

        compose.waitFor(fixture.text(R.string.archived_on, dateText(fixture.context.resources, fixture.today)))
        compose.onNode(isToggleable()).assertDoesNotExist()
        compose.onNode(dayCell("Laufen", day(21))).assertExists()
        compose.onNodeWithContentDescription(fixture.text(R.string.edit)).assertDoesNotExist()
        compose.onNodeWithContentDescription(fixture.text(R.string.more_options)).performClick()
        compose.onNodeWithText(fixture.text(R.string.archive_verb)).assertDoesNotExist()
        compose.onNodeWithText(fixture.text(R.string.delete)).performClick()
        compose.onNodeWithText(fixture.text(R.string.cancel)).performClick()

        compose.onNodeWithText(fixture.text(R.string.restore)).performClick()
        compose.waitFor(isToggleable() and dayCell("Laufen", day(21)))
        compose.onNodeWithText(fixture.text(R.string.restore)).assertDoesNotExist()
    }
}

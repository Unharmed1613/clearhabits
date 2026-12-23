package eu.clearhabits.app.ui

import java.time.LocalTime
import java.time.DayOfWeek
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.App
import eu.clearhabits.app.MainActivity
import eu.clearhabits.app.R
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.ui.edit.EditViewModel
import eu.clearhabits.app.ui.edit.GoalChoice
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The form in the app as a whole, on the app's own storage; each test clears up what it added. */
@RunWith(AndroidJUnit4::class)
class EditScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = context.applicationContext as App
    private val name = "Test ${UUID.randomUUID().toString().take(8)}"

    @After
    fun tearDown() = runBlocking { mine().forEach { app.repository.delete(it.habit.id) } }

    private suspend fun mine(): List<HabitHistory> =
        app.repository.histories.first().filter { it.habit.name.startsWith(name) }

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    private fun back(scenario: ActivityScenario<MainActivity>) {
        compose.waitForIdle()
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    private fun openNew() {
        compose.waitFor(hasContentDescription(text(R.string.add_habit)))
        compose.onNodeWithContentDescription(text(R.string.add_habit)).performClick()
        compose.waitFor(hasSetTextAction())
    }

    @Test
    fun aNewHabitAppearsOnToday() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openNew()
            compose.onNodeWithText(text(R.string.save)).assertIsNotEnabled()

            compose.onNode(hasSetTextAction()).performTextInput(name)
            compose.onNodeWithText(text(R.string.save)).assertIsEnabled().performClick()

            compose.waitFor(circle(name))
        }
    }

    @Test
    fun theDraftSurvivesRecreation() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            openNew()
            compose.onNode(hasSetTextAction()).performTextInput(name)
            compose.onNodeWithText(text(R.string.choice_weekly)).performSemanticsAction(SemanticsActions.OnClick)
            compose.onNodeWithContentDescription(text(R.string.more_times)).performSemanticsAction(SemanticsActions.OnClick)
            compose.waitFor(context.resources.getQuantityString(R.plurals.times_a_week, 4, 4))

            scenario.recreate()

            compose.waitFor(name)
            compose.waitFor(context.resources.getQuantityString(R.plurals.times_a_week, 4, 4))
        }
    }

    @Test
    fun savingTwiceAddsOneHabit() {
        ActivityScenario.launch(MainActivity::class.java).use {
            openNew()
            compose.onNode(hasSetTextAction()).performTextInput(name)
            compose.mainClock.autoAdvance = false
            repeat(2) { compose.onNodeWithText(text(R.string.save)).performClick() }
            compose.mainClock.autoAdvance = true

            compose.waitFor(circle(name))
            assertEquals(1, runBlocking { mine() }.size)
        }
    }

    @Test
    fun aNewNameKeepsEntriesAndGoals() = runBlocking {
        val id = app.repository.add(Fixture.habit(name), Goal.Weekly(2))
        app.repository.setChecked(id, LocalDate.now(), true)
        val before = app.repository.history(id)!!
        val model = model(id)
        until { !model.loading }

        model.edit { copy(name = "$name neu") }
        model.save()
        until { model.finished }

        val after = app.repository.history(id)!!
        assertEquals(before.copy(habit = before.habit.copy(name = "$name neu")), after)
    }

    @Test
    fun leavingWithChangesAsks() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            openNew()
            back(scenario)
            compose.waitFor(hasContentDescription(text(R.string.add_habit)))

            openNew()
            compose.onNode(hasSetTextAction()).performTextInput(name)
            back(scenario)
            compose.waitFor(text(R.string.discard_question))
            compose.onNodeWithText(text(R.string.keep_editing)).performClick()
            compose.waitFor(hasText(name))

            back(scenario)
            compose.onNodeWithText(text(R.string.discard)).performClick()
            compose.waitFor(hasContentDescription(text(R.string.add_habit)))
            assertEquals(0, runBlocking { mine() }.size)
        }
    }

    @Test
    fun aGoalChangeSaysFromWhenItCounts() = runBlocking {
        Fixture().use { fixture ->
            val habit = fixture.add(name, Goal.Daily)
            val model = EditViewModel(
                fixture.repository, { fixture.now }, SavedStateHandle(), habit, { true },
            )
            until { !model.loading }
            assertFalse(model.goalChanged)

            model.edit { copy(choice = GoalChoice.WEEKDAYS) }
            assertTrue(model.goalChanged)
            assertFalse(model.startsNewStreak)
            model.edit { copy(choice = GoalChoice.WEEKLY) }
            assertTrue(model.goalChanged && model.startsNewStreak)
            model.edit { copy(choice = GoalChoice.WEEKDAYS, weekdays = emptySet()) }
            assertFalse(model.goalChanged)
        }
    }

    private fun model(id: Long) = EditViewModel(app.repository, app::now, SavedStateHandle(), id, { true })

    private fun until(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < deadline) Thread.sleep(20)
        assertTrue(condition())
    }

    /** The system ends the process: only what the handle holds is left. */
    @Test
    fun theDraftSurvivesTheEndOfTheProcess() = runBlocking {
        val id = app.repository.add(Fixture.habit(name), Goal.Daily)
        for (habitId in listOf(0L, id)) {
            val handle = SavedStateHandle()
            val before = EditViewModel(app.repository, app::now, handle, habitId, { true })
            until { !before.loading }
            before.edit {
                copy(
                    name = "$name neu", colorKey = "red", symbolKey = "read", choice = GoalChoice.WEEKDAYS,
                    weekdays = setOf(DayOfWeek.SUNDAY), times = 5, reminderOn = true, reminderTime = LocalTime.of(6, 30),
                )
            }

            val kept = SavedStateHandle(handle.keys().associateWith { handle.get<Any?>(it) })
            val after = EditViewModel(app.repository, app::now, kept, habitId, { true })
            until { !after.loading }

            assertEquals(before.draft, after.draft)
            assertTrue(after.hasChanges)
        }
    }
}

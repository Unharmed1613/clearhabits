package eu.clearhabits.app.ui

import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.App
import eu.clearhabits.app.MainActivity
import eu.clearhabits.app.R
import eu.clearhabits.app.core.Goal
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The detail screen in the app as a whole, on the app's own storage. */
@RunWith(AndroidJUnit4::class)
class DetailScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = context.applicationContext as App
    private val name = "Test ${UUID.randomUUID().toString().take(8)}"
    private var id = 0L

    @Before
    fun setUp() {
        id = runBlocking { app.repository.add(Fixture.habit(name), Goal.Daily) }
    }

    @After
    fun tearDown(): Unit = runBlocking {
        app.repository.delete(id)
    }

    private fun text(resource: Int, vararg args: Any) = context.getString(resource, *args)

    private fun stored() = runBlocking { app.repository.history(id) }

    private fun open() {
        compose.waitFor(hasScrollToIndexAction())
        compose.waitFor(circle(name))
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(name))
        compose.onNodeWithText(name).performClick()
        compose.waitFor(text(R.string.longest_streak))
    }

    private fun askToDelete() {
        compose.onNodeWithContentDescription(text(R.string.more_options)).performClick()
        compose.onNodeWithText(text(R.string.delete)).performClick()
        compose.waitFor(text(R.string.delete_question, name))
    }

    @Test
    fun cancellingDeletesNothing() {
        ActivityScenario.launch(MainActivity::class.java).use {
            open()
            askToDelete()
            compose.onNodeWithText(text(R.string.cancel)).performClick()

            compose.waitFor(text(R.string.longest_streak))
            assertNotNull(stored())
        }
    }

    @Test
    fun deletingLeadsBackAndTheHabitIsGoneEverywhere() {
        ActivityScenario.launch(MainActivity::class.java).use {
            open()
            askToDelete()
            compose.onNodeWithText(text(R.string.delete)).performClick()

            compose.waitFor(hasContentDescription(text(R.string.add_habit)))
            compose.waitFor(circle(name), there = false)
            compose.onNodeWithText(text(R.string.filter_all)).performClick()
            compose.waitForIdle()
            compose.onNode(circle(name)).assertDoesNotExist()
            assertNull(stored())
        }
    }

    @Test
    fun aDeletedHabitCanBeTakenBackOnTheScreenBefore() {
        val before = stored()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            open()
            askToDelete()
            compose.onNodeWithText(text(R.string.delete)).performClick()
            compose.waitFor(hasContentDescription(text(R.string.add_habit)))
            compose.waitFor(text(R.string.undo_deleted))
            scenario.recreate()

            compose.waitFor(text(R.string.undo))
            compose.onNodeWithText(text(R.string.undo)).performClick()

            compose.waitFor(circle(name))
            assertEquals(before, stored())
        }
    }

    @Test
    fun aHabitDeletedMeanwhileLeadsBack() {
        ActivityScenario.launch(MainActivity::class.java).use {
            open()
            runBlocking { app.repository.delete(id) }
            compose.waitFor(hasContentDescription(text(R.string.add_habit)))
        }
    }

    @Test
    fun streaksShowAndEditingLeadsBackHere() {
        runBlocking { app.repository.setChecked(id, LocalDate.now(), true) }
        ActivityScenario.launch(MainActivity::class.java).use {
            open()
            compose.waitFor(streakLength(context.resources, 1, eu.clearhabits.app.core.StreakUnit.DAYS))

            compose.onNodeWithContentDescription(text(R.string.edit)).performClick()
            compose.waitFor(hasSetTextAction())
            compose.onNode(hasSetTextAction()).performTextReplacement("$name neu")
            compose.onNodeWithText(text(R.string.save)).performClick()

            compose.waitFor(text(R.string.longest_streak))
            compose.waitFor("$name neu")
        }
    }

    @Test
    fun aTapRightAfterGoingBackCounts() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            open()
            compose.waitForIdle()
            compose.mainClock.autoAdvance = false
            scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            compose.mainClock.advanceTimeBy(150)
            compose.onNodeWithContentDescription(text(R.string.add_habit)).performClick()
            compose.mainClock.autoAdvance = true

            compose.waitFor(hasSetTextAction())
        }
    }
}

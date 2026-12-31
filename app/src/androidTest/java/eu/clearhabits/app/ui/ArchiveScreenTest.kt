package eu.clearhabits.app.ui

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.App
import eu.clearhabits.app.MainActivity
import eu.clearhabits.app.R
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.ui.archive.ArchiveScreen
import eu.clearhabits.app.ui.archive.ArchiveViewModel
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The way into the archive and back, in the app as a whole, on the app's own storage. */
@RunWith(AndroidJUnit4::class)
class ArchiveScreenTest {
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

    private fun scrollTo(text: String) {
        compose.waitFor(hasScrollToIndexAction())
        compose.waitUntil(20_000) {
            runCatching { compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText(text)) }.isSuccess
        }
    }

    private fun back(scenario: ActivityScenario<MainActivity>) =
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }

    private fun openArchive() {
        compose.waitFor(hasContentDescription(text(R.string.add_habit)))
        compose.onNodeWithText(text(R.string.filter_all)).performClick()
        scrollTo(text(R.string.archive))
        // In a long list the row may be under the undo bar now, but it can be moved out from there.
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
        compose.onNodeWithText(text(R.string.archive)).performClick()
        compose.waitFor(hasContentDescription(text(R.string.add_habit)), there = false)
        scrollTo(name)
    }

    @Test
    fun aHabitGoesToTheArchiveAndComesBack() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scrollTo(name)
            compose.onNodeWithText(name).performClick()
            compose.waitFor(text(R.string.longest_streak))
            compose.onNodeWithContentDescription(text(R.string.more_options)).performClick()
            compose.onNodeWithText(text(R.string.archive_verb)).performClick()
            compose.waitFor(text(R.string.archived_on, dateText(context.resources, LocalDate.now())))

            back(scenario)
            compose.waitFor(hasContentDescription(text(R.string.add_habit)))
            compose.waitFor(circle(name), there = false)

            openArchive()
            compose.onNodeWithText(name).performClick()
            compose.waitFor(text(R.string.restore))
            compose.onNodeWithText(text(R.string.restore)).performClick()
            compose.waitFor(hasText(text(R.string.restore)), there = false)
            back(scenario)
            compose.waitFor(hasText(text(R.string.longest_streak)), there = false)
            back(scenario)
            compose.waitFor(hasContentDescription(text(R.string.add_habit)))
            scrollTo(name)
            compose.onNode(circle(name)).assertExists()
        }
    }

    @Test
    fun deletingFromTheArchiveLeadsBackThere() {
        runBlocking { app.repository.archive(id) }
        ActivityScenario.launch(MainActivity::class.java).use {
            openArchive()
            compose.onNodeWithText(name).performClick()
            compose.waitFor(text(R.string.restore))
            compose.onNodeWithContentDescription(text(R.string.more_options)).performClick()
            compose.onNodeWithText(text(R.string.delete)).performClick()
            compose.waitFor(text(R.string.delete_question, name))
            compose.onNodeWithText(text(R.string.delete)).performClick()

            compose.waitFor(hasText(text(R.string.delete_question, name)), there = false)
            compose.waitFor(hasContentDescription(text(R.string.more_options)), there = false)
            compose.onNodeWithText(text(R.string.archive)).assertExists()
            compose.onNodeWithContentDescription(text(R.string.add_habit)).assertDoesNotExist()
            assertNull(runBlocking { app.repository.history(id) })
        }
    }

    @Test
    fun theLatestComesFirstAndAnEmptyArchiveSaysWhatItIsFor() {
        Fixture().use { fixture ->
            val ids = runBlocking {
                listOf("Alt", "Neu").map { name ->
                    fixture.add(name).also {
                        fixture.repository.archive(it)
                        fixture.now = fixture.now.plusDays(1)
                    }
                }
            }
            val model = ArchiveViewModel(fixture.repository, { fixture.now }, { DayOfWeek.MONDAY })
            ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
                scenario.onActivity {
                    it.setContent {
                        ClearHabitsTheme(darkTheme = false) {
                            ArchiveScreen(model, DayOfWeek.MONDAY, onBack = {}, onOpen = {})
                        }
                    }
                }
                compose.waitFor("Alt")
                assertEquals(listOf("Neu", "Alt"), model.items.value!!.map { it.habit.name })
                compose.waitFor(periodText(context.resources, LocalDate.of(2026, 12, 12), fixture.today))

                runBlocking { ids.forEach { fixture.repository.delete(it) } }
                compose.waitFor(fixture.text(R.string.archive_empty))
            }
        }
    }
}

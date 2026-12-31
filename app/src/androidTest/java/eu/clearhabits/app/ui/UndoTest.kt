package eu.clearhabits.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.R
import eu.clearhabits.app.ui.detail.DetailScreen
import eu.clearhabits.app.ui.detail.DetailViewModel
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import eu.clearhabits.app.ui.today.TodayFilter
import eu.clearhabits.app.ui.today.TodayScreen
import eu.clearhabits.app.ui.today.TodayViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The today screen and the details with the bar below them. The day is Tuesday, 22 December 2026. */
@RunWith(AndroidJUnit4::class)
class UndoTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val fixture = Fixture()
    private val undo = UndoHost()
    private val today = TodayViewModel(
        fixture.repository, fixture.settings, { fixture.now }, { DayOfWeek.MONDAY }, { true }, undo = undo,
    )
    private var opened by mutableStateOf<DetailViewModel?>(null)
    private var generation by mutableIntStateOf(0)

    @After
    fun tearDown() = fixture.close()

    private fun show() = compose.setContent {
        ClearHabitsTheme(darkTheme = false) {
            // Another generation builds everything anew, as turning the phone does.
            key(generation) {
                WithUndo(undo) {
                    when (val model = opened) {
                        null -> TodayScreen(today, onAdd = {}, onOpen = ::open, onArchive = {}, onSettings = {}, onInfo = {})
                        else -> DetailScreen(model, onBack = { opened = null }, onEdit = {})
                    }
                }
            }
        }
    }

    private fun open(id: Long) {
        opened = DetailViewModel(fixture.repository, { fixture.now }, { DayOfWeek.MONDAY }, id, undo)
    }

    private fun tap(text: Int) = compose.onNodeWithText(fixture.text(text)).performClick()

    private fun tapCircle(name: String) = compose.onNode(circle(name)).performClick()

    private fun entries(id: Long): Set<LocalDate> = runBlocking { fixture.repository.history(id)!!.entries.keys }

    private fun awaitBar(there: Boolean = true) = compose.waitFor(hasText(fixture.text(R.string.undo)), there)

    @Test
    fun aCheckIsTakenBack() {
        val id = runBlocking { fixture.add("Lesen") }
        show()
        compose.waitFor(circle("Lesen"))
        tapCircle("Lesen")
        compose.waitFor(fixture.text(R.string.undo_checked))
        assertEquals(setOf(fixture.today), entries(id))

        tap(R.string.undo)

        compose.waitUntil(20_000) { entries(id).isEmpty() }
        compose.waitUntil(20_000) { today.state.value.open.size == 1 }
        awaitBar(there = false)
    }

    @Test
    fun uncheckingOffersNothingAndEndsTheOffer() {
        val id = runBlocking { fixture.add("Lesen") }
        show()
        compose.waitFor(circle("Lesen"))
        tapCircle("Lesen")
        awaitBar()

        tapCircle("Lesen")

        awaitBar(there = false)
        assertEquals(emptySet<LocalDate>(), entries(id))
    }

    @Test
    fun onlyTheLatestCheckIsTakenBack() {
        val (a, b) = runBlocking { listOf("Lesen", "Laufen").map { fixture.add(it) } }
        show()
        compose.waitFor(circle("Laufen"))
        tapCircle("Lesen")
        awaitBar()
        val first = undo.current.value
        tapCircle("Laufen")
        compose.waitUntil(20_000) { undo.current.value.let { it != null && it !== first } }
        awaitBar()

        tap(R.string.undo)

        compose.waitUntil(20_000) { entries(b).isEmpty() }
        assertEquals(setOf(fixture.today), entries(a))
    }

    @Test
    fun aCheckFromBeforeMidnightIsTakenBackOnItsDay() {
        fixture.now = fixture.at("2026-12-22T23:59")
        val id = runBlocking { fixture.add("Lesen") }
        show()
        compose.waitFor(circle("Lesen"))
        tapCircle("Lesen")
        awaitBar()
        fixture.now = fixture.at("2026-12-23T00:01")
        today.onResume()

        tap(R.string.undo)

        compose.waitUntil(20_000) { entries(id).isEmpty() }
    }

    @Test
    fun theDaysBeforeOfferNothing() {
        val id = runBlocking { fixture.add("Lesen") }
        show()
        today.setFilter(TodayFilter.ALL)
        val yesterday = dayCell("Lesen", fixture.today.minusDays(1))
        compose.waitFor(yesterday)

        compose.onNode(yesterday).performClick()

        compose.waitUntil(20_000) { entries(id).isNotEmpty() }
        compose.waitForIdle()
        assertNull(undo.current.value)
    }

    @Test
    fun aDeletedHabitComesBackFromTheScreenBefore() {
        val id = runBlocking { fixture.add("Lesen") }
        val before = runBlocking { fixture.repository.history(id) }
        show()
        compose.runOnUiThread { open(id) }
        compose.waitFor(fixture.text(R.string.longest_streak))
        compose.onNodeWithContentDescription(fixture.text(R.string.more_options)).performClick()
        tap(R.string.delete)
        compose.waitFor(fixture.text(R.string.delete_question, "Lesen"))
        tap(R.string.delete)
        compose.waitFor(fixture.text(R.string.undo_deleted))
        assertNull(opened)
        compose.runOnUiThread { generation++ }
        awaitBar()

        tap(R.string.undo)

        compose.waitFor(circle("Lesen"))
        assertEquals(before, runBlocking { fixture.repository.history(id) })
    }

    @Test
    fun anArchivedHabitIsRestored() {
        val id = runBlocking { fixture.add("Lesen") }
        show()
        compose.runOnUiThread { open(id) }
        compose.waitFor(fixture.text(R.string.longest_streak))
        compose.onNodeWithContentDescription(fixture.text(R.string.more_options)).performClick()
        tap(R.string.archive_verb)
        compose.waitFor(fixture.text(R.string.undo_archived))

        tap(R.string.undo)

        compose.waitUntil(20_000) { runBlocking { fixture.repository.history(id)!!.habit.archivedOn } == null }
        awaitBar(there = false)
    }
}

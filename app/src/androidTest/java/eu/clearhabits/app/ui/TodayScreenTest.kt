package eu.clearhabits.app.ui

import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOff
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.R
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.reminders.BatteryLimit
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import eu.clearhabits.app.ui.today.TodayFilter
import eu.clearhabits.app.ui.today.TodayScreen
import eu.clearhabits.app.ui.today.TodayViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The day is Tuesday, 22 December 2026, and weeks begin on Monday. */
@RunWith(AndroidJUnit4::class)
class TodayScreenTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val fixture = Fixture()
    private var allowed = true
    private var battery = BatteryLimit.OPTIMIZED
    private var archiveOpened = false
    private var opened: Long? = null
    private val model = TodayViewModel(
        fixture.repository, fixture.settings, { fixture.now }, { DayOfWeek.MONDAY }, { allowed }, { battery },
    )

    @After
    fun tearDown() = fixture.close()

    private fun show() = compose.setContent {
        ClearHabitsTheme(darkTheme = false) { TodayScreen(model, onAdd = {}, onOpen = { opened = it }, onArchive = { archiveOpened = true }, onSettings = {}, onInfo = {}) }
    }

    private fun tap(name: String) = compose.onNode(circle(name)).performClick()

    private fun entries(id: Long): Set<LocalDate> = runBlocking { fixture.repository.history(id)!!.entries.keys }

    private fun sections() = model.state.value.run { open.map { it.habit.name } to done.map { it.habit.name } }

    @Test
    fun aTapMovesADailyHabitToDoneAndAnotherBack() {
        runBlocking { fixture.add("Lesen") }
        show()
        compose.waitFor(circle("Lesen"))

        tap("Lesen")
        compose.waitFor(circle("Lesen") and isOn())
        compose.onNodeWithText(fixture.text(R.string.done)).assertExists()
        compose.onNodeWithText(fixture.text(R.string.all_done)).assertExists()
        assertEquals(emptyList<String>() to listOf("Lesen"), sections())

        tap("Lesen")
        compose.waitFor(circle("Lesen") and isOff())
        compose.onNodeWithText(fixture.text(R.string.done)).assertDoesNotExist()
        assertEquals(listOf("Lesen") to emptyList<String>(), sections())
    }

    @Test
    fun aFulfilledWeekMovesToDone() {
        runBlocking {
            val id = fixture.add("Laufen", Goal.Weekly(2))
            fixture.repository.setChecked(id, fixture.today.minusDays(1), true)
        }
        show()
        compose.waitFor(fixture.text(R.string.progress, 1, 2))

        tap("Laufen")

        compose.waitFor(fixture.text(R.string.progress, 2, 2))
        assertEquals(emptyList<String>() to listOf("Laufen"), sections())
    }

    @Test
    fun aCheckTodayMovesAnUnfulfilledWeekToDone() {
        runBlocking { fixture.add("Laufen", Goal.Weekly(3)) }
        show()
        compose.waitFor(circle("Laufen"))

        tap("Laufen")

        compose.waitFor(fixture.text(R.string.progress, 1, 3))
        compose.onNode(circle("Laufen")).assertIsOn()
        assertEquals(emptyList<String>() to listOf("Laufen"), sections())
    }

    @Test
    fun aHabitNotDueIsOnlyUnderAllAndCanBeCheckedThere() {
        val id = runBlocking { fixture.add("Putzen", Goal.Weekdays(setOf(DayOfWeek.SATURDAY))) }
        show()
        compose.waitFor(fixture.text(R.string.nothing_due))
        compose.onNode(circle("Putzen")).assertDoesNotExist()

        compose.onNodeWithText(fixture.text(R.string.filter_all)).performClick()
        compose.waitFor(circle("Putzen"))
        assertEquals(TodayFilter.ALL, model.state.value.filter)
        tap("Putzen")

        compose.waitFor(circle("Putzen") and isOn())
        assertEquals(setOf(fixture.today), entries(id))
    }

    @Test
    fun aTapAfterMidnightCountsForTheDayShown() {
        fixture.now = fixture.at("2026-12-22T23:59")
        val id = runBlocking { fixture.add("Lesen") }
        show()
        compose.waitFor(circle("Lesen"))

        fixture.now = fixture.at("2026-12-23T00:01")
        tap("Lesen")
        compose.waitFor(circle("Lesen") and isOn())
        assertEquals(setOf(fixture.today), entries(id))

        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        compose.waitFor(circle("Lesen") and isOff())
        assertEquals(LocalDate.of(2026, 12, 23), model.state.value.day)
    }

    @Test
    fun theDayChangesAtMidnightWhileTheScreenIsOn() {
        fixture.now = fixture.at("2026-12-22T23:59")
        runBlocking { fixture.add("Lesen") }
        show()
        compose.waitFor(circle("Lesen"))

        fixture.now = fixture.at("2026-12-23T00:00")
        compose.mainClock.advanceTimeBy(61_000)

        compose.waitUntil(20_000) { model.state.value.day == LocalDate.of(2026, 12, 23) }
    }

    @Test
    fun blockedNotificationsAreToldOnlyWhenSomethingReminds() {
        allowed = false
        val id = runBlocking { fixture.add("Lesen") }
        show()
        compose.waitFor(circle("Lesen"))
        compose.onNodeWithText(fixture.text(R.string.notifications_off)).assertDoesNotExist()

        runBlocking {
            val history = fixture.repository.history(id)!!
            fixture.repository.update(history.habit.copy(reminderTime = LocalTime.of(8, 0)), Goal.Daily)
        }
        compose.waitFor(fixture.text(R.string.notifications_off))

        allowed = true
        model.onResume()
        compose.waitFor(hasText(fixture.text(R.string.notifications_off)), there = false)
    }

    @Test
    fun aBlockedBackgroundIsToldOnlyWhenSomethingReminds() {
        battery = BatteryLimit.BLOCKED
        runBlocking { fixture.add("Lesen") }
        show()
        compose.waitFor(circle("Lesen"))
        compose.onNodeWithText(fixture.text(R.string.background_blocked)).assertDoesNotExist()

        runBlocking { fixture.add("Dehnen", reminder = LocalTime.of(18, 0)) }
        compose.waitFor(fixture.text(R.string.background_blocked))

        battery = BatteryLimit.OPTIMIZED
        model.onResume()
        compose.waitFor(hasText(fixture.text(R.string.background_blocked)), there = false)
    }

    @Test
    fun oneProblemAtATimeIsTold() {
        battery = BatteryLimit.BLOCKED
        allowed = false
        runBlocking { fixture.add("Dehnen", reminder = LocalTime.of(18, 0)) }
        show()
        compose.waitFor(fixture.text(R.string.notifications_off))
        compose.onNodeWithText(fixture.text(R.string.background_blocked)).assertDoesNotExist()
    }

    @Test
    fun anArchivedHabitIsNowhereAndRemindsOfNothing() {
        allowed = false
        runBlocking {
            fixture.repository.archive(fixture.add("Lesen", reminder = LocalTime.of(8, 0)))
            fixture.add("Dehnen")
        }
        show()
        compose.waitFor(circle("Dehnen"))

        assertEquals(listOf("Dehnen") to emptyList<String>(), sections())
        assertEquals(listOf("Dehnen"), model.state.value.all.map { it.habit.name })
        assertEquals(null, model.state.value.problem)
    }

    @Test
    fun theEveningNoticeRemindsToo() {
        allowed = false
        runBlocking { fixture.settings.setEveningNotice(true) }
        show()
        compose.waitFor(fixture.text(R.string.notifications_off))
        compose.onNodeWithText(fixture.text(R.string.turn_on)).assertExists()
    }

    @Test
    fun withoutHabitsTheScreenSaysHowToBegin() {
        show()
        compose.waitFor(fixture.text(R.string.no_habits))
        assertTrue(!model.state.value.loading)
    }

    @Test
    fun aStreakIsShownFromOneOn() {
        runBlocking {
            val id = fixture.add("Lesen")
            fixture.repository.setChecked(id, fixture.today.minusDays(1), true)
            fixture.add("Dehnen")
        }
        show()
        compose.waitFor(circle("Dehnen"))
        compose.onNode(circle("Lesen")).assertIsOff()
        compose.onNodeWithText(streakText(fixture.context.resources, 1, eu.clearhabits.app.core.StreakUnit.DAYS))
            .assertExists()
        compose.onNodeWithText(streakText(fixture.context.resources, 0, eu.clearhabits.app.core.StreakUnit.DAYS))
            .assertDoesNotExist()
    }

    private val yesterday = fixture.today.minusDays(1)

    private fun showAll() = compose.onNodeWithText(fixture.text(R.string.filter_all)).performClick()

    @Test
    fun aForgottenDayIsCaughtUpOnUnderAll() {
        val id = runBlocking {
            fixture.add("Lesen").also { fixture.repository.setChecked(it, fixture.today.minusDays(2), true) }
        }
        show()
        compose.waitFor(circle("Lesen"))
        compose.onNode(dayCell("Lesen", yesterday)).assertDoesNotExist()

        showAll()
        compose.waitFor(dayCell("Lesen", yesterday) and isOff())
        compose.onNode(dayCell("Lesen", yesterday)).performClick()

        compose.waitFor(dayCell("Lesen", yesterday) and isOn())
        compose.onNode(circle("Lesen")).assertIsOff()
        assertEquals(setOf(yesterday.minusDays(1), yesterday), entries(id))
        compose.waitFor(streakText(fixture.context.resources, 2, eu.clearhabits.app.core.StreakUnit.DAYS))

        compose.onNode(dayCell("Lesen", yesterday)).performClick()
        compose.waitFor(dayCell("Lesen", yesterday) and isOff())
        assertEquals(setOf(yesterday.minusDays(1)), entries(id))
    }

    @Test
    fun aDayCaughtUpOnCanFulfilTheWeek() {
        runBlocking {
            fixture.repository.setChecked(fixture.add("Laufen", Goal.Weekly(2)), fixture.today, true)
        }
        show()
        showAll()
        compose.waitFor(dayCell("Laufen", yesterday))
        compose.onNode(dayCell("Laufen", yesterday)).performClick()
        compose.waitFor(dayCell("Laufen", yesterday) and isOn())

        model.setFilter(TodayFilter.DUE)
        compose.waitFor(fixture.text(R.string.done))
        compose.waitFor(fixture.text(R.string.progress, 2, 2))
        assertEquals(emptyList<String>() to listOf("Laufen"), sections())
    }

    @Test
    fun aDayTappedAfterMidnightIsTheOneShown() {
        fixture.now = fixture.at("2026-12-22T23:59")
        val id = runBlocking { fixture.add("Lesen") }
        show()
        showAll()
        compose.waitFor(dayCell("Lesen", yesterday))

        fixture.now = fixture.at("2026-12-23T00:01")
        compose.onNode(dayCell("Lesen", yesterday)).performClick()

        compose.waitFor(dayCell("Lesen", yesterday) and isOn())
        assertEquals(setOf(yesterday), entries(id))
    }

    @Test
    fun aHabitFromTodayHasNoDaysToCatchUpOn() {
        runBlocking {
            fixture.add("Neu", daysAgo = 0)
            fixture.add("Lesen", daysAgo = 1)
        }
        show()
        showAll()
        compose.waitFor(dayCell("Lesen", yesterday))

        compose.onNode(dayCell("Neu", yesterday)).assertDoesNotExist()
        compose.onNode(dayCell("Lesen", yesterday.minusDays(1))).assertDoesNotExist()
    }

    @Test
    fun theArchiveIsUnderAllOnlyWhenItHoldsSomething() {
        val id = runBlocking {
            fixture.add("Lesen")
            fixture.add("Alt")
        }
        show()
        showAll()
        compose.waitFor(circle("Alt"))
        compose.onNodeWithText(fixture.text(R.string.archive)).assertDoesNotExist()

        runBlocking { fixture.repository.archive(id) }
        compose.waitFor(fixture.text(R.string.archive))
        model.setFilter(TodayFilter.DUE)
        compose.waitFor(hasText(fixture.text(R.string.archive)), there = false)
    }

    @Test
    fun withEverythingArchivedTheWayToTheArchiveIsUnderToday() {
        runBlocking { fixture.repository.archive(fixture.add("Alt")) }
        show()
        compose.waitFor(fixture.text(R.string.archive))
        compose.onNodeWithText(fixture.text(R.string.no_habits)).assertDoesNotExist()

        compose.onNodeWithText(fixture.text(R.string.archive)).performClick()
        compose.waitForIdle()
        assertTrue(archiveOpened)
    }

    @Test
    fun checkingTheTopmostRowKeepsThePlaceInTheList() {
        runBlocking { for (number in 10..39) fixture.add("Nr $number") }
        show()
        compose.waitFor(circle("Nr 10"))
        // Behind the header, so Nr 15 is on top.
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(6)
        compose.waitForIdle()

        tap("Nr 15")
        compose.waitUntil(20_000) { model.state.value.done.size == 1 }
        compose.waitForIdle()

        compose.onNode(circle("Nr 16")).assertIsDisplayed()
        compose.onNode(circle("Nr 18")).assertIsDisplayed()
    }

    private fun row(name: String) = hasClickAction() and hasText(name, substring = true) and !isToggleable()

    private fun names() = runBlocking { fixture.repository.histories.first().map { it.habit.name } }

    private fun top(name: String) = compose.onNode(row(name)).fetchSemanticsNode().boundsInRoot.top

    private fun lift(name: String) = compose.onNode(row(name)).performTouchInput {
        down(center)
        advanceEventTime(viewConfiguration.longPressTimeoutMillis + 100)
        moveBy(Offset(0f, -1f))
    }

    /** With the finger down since [lift]. */
    private fun moveTo(name: String, y: Float) {
        val distance = y - top(name)
        repeat(20) {
            compose.onRoot().performTouchInput { moveBy(Offset(0f, distance / 20), 32) }
            compose.waitForIdle()
        }
    }

    private fun drop() {
        compose.onRoot().performTouchInput { up() }
        compose.waitForIdle()
    }

    private fun showAllOf(vararg names: String): List<Long> {
        val ids = runBlocking { names.map { fixture.add(it) } }
        show()
        showAll()
        // In a long list, the last row is not there yet.
        compose.waitFor(circle(names.first()))
        compose.waitForIdle()
        return ids
    }

    @Test
    fun aHabitDraggedToTheTopStaysThere() {
        showAllOf("AA", "BB", "CC")
        lift("CC")
        moveTo("CC", top("AA") - 20)
        drop()

        compose.waitUntil(20_000) { names() == listOf("CC", "AA", "BB") }
        model.setFilter(TodayFilter.DUE)
        compose.waitUntil(20_000) { model.state.value.open.map { it.habit.name } == listOf("CC", "AA", "BB") }
        assertTrue(top("CC") < top("AA") && top("AA") < top("BB"))
        assertEquals(null, opened)
    }

    @Test
    fun aTapOpensAndALongPressWithoutMovingDoesNothing() {
        val (a) = showAllOf("AA", "BB")
        compose.onNode(row("BB")).performTouchInput { longClick() }
        compose.waitForIdle()
        assertEquals(null, opened)
        assertEquals(listOf("AA", "BB"), names())

        compose.onNode(row("AA")).performClick()
        compose.waitForIdle()
        assertEquals(a, opened)
    }

    @Test
    fun aHabitAddedDuringTheDragIsNotLost() {
        showAllOf("AA", "BB", "CC")
        lift("CC")
        runBlocking { fixture.add("DD") }
        compose.waitFor(circle("DD"))
        moveTo("CC", top("AA") - 20)
        drop()

        compose.waitUntil(20_000) { names() == listOf("CC", "AA", "BB", "DD") }
    }

    @Test
    fun theOrderCanBeChangedWithoutDragging() {
        showAllOf("AA", "BB", "CC")
        val up = fixture.text(R.string.move_up)
        val down = fixture.text(R.string.move_down)
        fun actions(name: String) =
            compose.onNode(row(name)).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()
        assertEquals(listOf(listOf(down), listOf(up, down), listOf(up)), listOf("AA", "BB", "CC").map { n -> actions(n).map { it.label } })

        compose.runOnUiThread { actions("BB").first { it.label == up }.action() }

        compose.waitUntil(20_000) { names() == listOf("BB", "AA", "CC") }
    }

    @Test
    fun theListScrollsAlongWhenDraggedToItsEnd() {
        showAllOf(*Array(30) { "Nr ${it + 10}" })
        lift("Nr 10")
        val height = compose.onRoot().fetchSemanticsNode().size.height
        moveTo("Nr 10", height - 150f)
        // The clock of the test may run on to the very end at once, past the rows in between.
        compose.waitUntil(30_000) { compose.onAllNodes(row("Nr 39")).fetchSemanticsNodes().isNotEmpty() }
        drop()

        compose.waitUntil(20_000) { names().indexOf("Nr 10") > 8 }
        assertEquals(30, names().toSet().size)
    }

    @Test
    fun underTodayNothingCanBeDragged() {
        runBlocking { listOf("AA", "BB", "CC").forEach { fixture.add(it) } }
        show()
        compose.waitFor(circle("CC"))
        lift("CC")
        moveTo("CC", top("AA") - 20)
        drop()
        assertEquals(listOf("AA", "BB", "CC"), names())
    }
}

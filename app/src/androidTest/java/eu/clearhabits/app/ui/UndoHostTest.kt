package eu.clearhabits.app.ui

import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.ui.detail.DetailViewModel
import eu.clearhabits.app.ui.today.TodayViewModel
import java.time.DayOfWeek
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Which offers end another one. The day is Tuesday, 22 December 2026. */
@RunWith(AndroidJUnit4::class)
class UndoHostTest {
    private val fixture = Fixture()
    private val undo = UndoHost()
    private val today = TodayViewModel(
        fixture.repository, fixture.settings, { fixture.now }, { DayOfWeek.MONDAY }, { true }, undo = undo,
    )

    @After
    fun tearDown() = fixture.close()

    private fun detail(id: Long) = DetailViewModel(fixture.repository, { fixture.now }, { DayOfWeek.MONDAY }, id, undo)

    private suspend fun awaitOffer(message: UndoMessage?) =
        withTimeout(20_000) { undo.current.first { it?.message == message } }

    @Test
    fun takingBackAnotherHabitKeepsTheOfferForADeletedOne(): Unit = runBlocking {
        val gone = fixture.add("Lesen")
        val other = fixture.add("Laufen")
        val archived = fixture.add("Dehnen")
        fixture.repository.setChecked(other, fixture.today, true)
        fixture.repository.archive(archived)
        detail(gone).delete()
        awaitOffer(UndoMessage.DELETED)

        today.checkToday(other, fixture.today, false)
        detail(archived).restore()
        withTimeout(20_000) {
            fixture.repository.histories.first { all ->
                all.size == 2 && all.all { it.habit.archivedOn == null && it.entries.isEmpty() }
            }
        }
        // The offer would end just after the storing, on the main thread.
        delay(500)

        assertEquals(UndoMessage.DELETED, undo.current.value?.message)
    }

    @Test
    fun takingBackTheSameHabitEndsItsOffer(): Unit = runBlocking {
        val id = fixture.add("Lesen")
        today.checkToday(id, fixture.today, true)
        awaitOffer(UndoMessage.CHECKED)
        today.checkToday(id, fixture.today, false)
        awaitOffer(null)

        detail(id).archive()
        awaitOffer(UndoMessage.ARCHIVED)
        detail(id).restore()
        awaitOffer(null)
    }
}

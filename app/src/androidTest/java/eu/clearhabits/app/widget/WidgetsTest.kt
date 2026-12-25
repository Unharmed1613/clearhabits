package eu.clearhabits.app.widget

import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.reminders.AlarmSetter
import eu.clearhabits.app.ui.Fixture
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** The day is Tuesday, 22 December 2026. */
@RunWith(AndroidJUnit4::class)
class WidgetsTest {
    private val fixture = Fixture()
    private var ids = setOf(4)
    private val shown = mutableMapOf<Int, WidgetContent>()
    private val alarms = mutableListOf<Instant?>()

    private val host = object : WidgetHost {
        override fun widgetIds() = ids
        override fun show(widgetId: Int, content: WidgetContent) {
            shown[widgetId] = content
        }
    }
    private val alarm = object : AlarmSetter {
        override fun set(at: Instant?) {
            alarms += at
        }
    }
    private val widgets = Widgets(fixture.repository, host, alarm, { fixture.now }, { DayOfWeek.MONDAY })

    @After
    fun tearDown() = fixture.close()

    @Test
    fun withoutAWidgetNothingIsShownAndNoAlarmIsLeft() = runBlocking {
        ids = emptySet()
        fixture.add("Run")
        widgets.refresh()
        assertEquals(emptyMap<Int, WidgetContent>(), shown)
        assertEquals(listOf<Instant?>(null), alarms)
    }

    @Test
    fun aCheckShowsAndANewDayBeginsOpen() = runBlocking {
        val id = fixture.add("Run")
        widgets.refresh()
        assertEquals(Instant.parse("2026-12-22T23:00:00Z"), alarms.last())
        assertEquals(1, shown[4]!!.openCount)

        fixture.repository.setChecked(id, fixture.today, true)
        widgets.refresh()
        assertEquals(0, shown[4]!!.openCount)

        fixture.now = fixture.at("2026-12-23T00:05")
        widgets.refresh()
        assertEquals(LocalDate.of(2026, 12, 23), shown[4]!!.day)
        assertEquals(1, shown[4]!!.openCount)
        assertEquals(Instant.parse("2026-12-23T23:00:00Z"), alarms.last())
    }

    @Test
    fun allWidgetsShowTheSame() = runBlocking {
        ids = setOf(4, 9)
        fixture.add("Run")
        widgets.refresh()
        assertEquals(setOf(4, 9), shown.keys)
        assertEquals(shown[4], shown[9])
    }
}

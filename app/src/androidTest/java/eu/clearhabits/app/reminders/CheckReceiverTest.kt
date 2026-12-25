package eu.clearhabits.app.reminders

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.App
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.statusOn
import eu.clearhabits.app.reminders.CheckReceiver.Companion.putCheck
import eu.clearhabits.app.ui.Fixture
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZonedDateTime
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CheckReceiverTest {
    private val fixture = Fixture()
    private var changes = 0

    @After
    fun tearDown() = fixture.close()

    private val yesterday = fixture.today.minusDays(1)

    private fun entries(id: Long) = runBlocking { fixture.repository.history(id)!!.entries }

    private fun intent() = CheckReceiver.intent(fixture.context)

    @Test
    fun anIntentSaysWhatToCheck() {
        assertEquals(Check(7, yesterday, true), checkFrom(intent().putCheck(7, yesterday, true)))
        assertEquals(Check(7, yesterday, false), checkFrom(intent().putCheck(7, yesterday, false)))
    }

    @Test
    fun anIncompleteIntentSaysNothing() {
        val full = intent().putCheck(7, yesterday, true)
        for (missing in full.extras!!.keySet()) {
            val part = intent().putExtras(full).apply { removeExtra(missing) }
            assertNull(missing, checkFrom(part))
        }
        val dayKey = full.extras!!.keySet().single { full.getStringExtra(it) != null }
        assertNull(checkFrom(intent().putExtras(full).putExtra(dayKey, "2026-02-30")))
    }

    @Test
    fun theDayThatWasShownIsCheckedHoweverOften() = runBlocking {
        val id = fixture.add("Run")

        repeat(2) { fixture.repository.record(Check(id, yesterday, true)) }
        assertEquals(mapOf(yesterday to 1.0), entries(id))

        fixture.repository.record(Check(id, yesterday, false))
        assertEquals(emptyMap<LocalDate, Double>(), entries(id))
    }

    @Test
    fun aHabitThatIsArchivedOrGoneStaysAsItIs() = runBlocking {
        val archived = fixture.add("Old").also { fixture.repository.archive(it) }
        val gone = fixture.add("Gone").also { fixture.repository.delete(it) }
        fixture.onChanged = { changes++ }

        for (id in listOf(archived, gone)) fixture.repository.record(Check(id, fixture.today, true))

        assertEquals(emptyMap<LocalDate, Double>(), entries(archived))
        assertNull(fixture.repository.history(gone))
        assertEquals(0, changes)
    }

    /** On the app's own storage, with habits that are taken away again. */
    @Test
    fun theButtonOfAReminderChecksItsHabitOff() = runBlocking {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        // Only when needed: the system lends its automation to one test run at a time.
        if (Build.VERSION.SDK_INT >= 33 &&
            fixture.context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED
        ) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(fixture.context.packageName, permission)
        }
        val app = fixture.context.applicationContext as App
        val manager = app.getSystemService(NotificationManager::class.java)
        val ids = List(2) { app.repository.add(Fixture.habit("Test $it"), Goal.Daily) }
        try {
            val now = ZonedDateTime.now()
            val actions: List<PendingIntent> = ids.map { id ->
                val history = app.repository.history(id)!!
                Notifier(app).showReminder(history, history.statusOn(now.toLocalDate(), DayOfWeek.MONDAY), now)
                await { manager.activeNotifications.any { it.id == id.toInt() } }
                manager.activeNotifications.single { it.id == id.toInt() }.notification.actions.single().actionIntent
            }

            actions.first().send()

            await { runBlocking { app.repository.history(ids[0])!!.entries.keys == setOf(now.toLocalDate()) } }
            await { manager.activeNotifications.none { it.id == ids[0].toInt() } }
            assertTrue(app.repository.history(ids[1])!!.entries.isEmpty())
        } finally {
            ids.forEach { app.repository.delete(it) }
        }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 10_000
        while (!condition() && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
        assertTrue(condition())
    }
}

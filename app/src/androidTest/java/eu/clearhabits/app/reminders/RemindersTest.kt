package eu.clearhabits.app.reminders

import org.junit.Assert.assertNotEquals
import kotlinx.coroutines.withContext
import android.os.Looper
import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.App
import eu.clearhabits.app.R
import eu.clearhabits.app.core.DayStatus
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.data.HabitRepository
import eu.clearhabits.app.data.HabitsDb
import eu.clearhabits.app.data.Settings
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The day is Tuesday, 22 December 2026, and weeks begin on Monday. */
@RunWith(AndroidJUnit4::class)
class RemindersTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val file = File(context.cacheDir, "test-${UUID.randomUUID()}.preferences_pb")
    private val today = LocalDate.of(2026, 12, 22)

    private var now = at("07:00")
    private val alarms = mutableListOf<Instant?>()

    private class CountingNotifier(context: Context) : Notifier(context) {
        val shown = mutableListOf<Long>()

        override fun showReminder(history: HabitHistory, status: DayStatus, now: ZonedDateTime) {
            synchronized(shown) { shown += history.habit.id }
            super.showReminder(history, status, now)
        }
    }

    private val notifier = CountingNotifier(context)
    private lateinit var db: HabitsDb
    private lateinit var settings: Settings
    private lateinit var repository: HabitRepository
    private lateinit var reminders: Reminders

    @Before
    fun setUp() = runBlocking {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(permission) != PackageManager.PERMISSION_GRANTED
        ) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, permission)
        }
        // The app plans its own reminders when the process starts; that must be over first, or it
        // removes what a test is showing.
        (context.applicationContext as App).scope.coroutineContext.job.children.toList().joinAll()
        manager.cancelAll()

        db = Room.inMemoryDatabaseBuilder(context, HabitsDb::class.java).build()
        settings = Settings(PreferenceDataStoreFactory.create(scope = scope) { file }) { now }
        repository = HabitRepository(db, { now }, onChanged = { reminders.refresh() })
        val setter = object : AlarmSetter {
            override fun set(at: Instant?) {
                alarms += at
            }
        }
        reminders = Reminders(repository, settings, notifier, setter, { now }, { DayOfWeek.MONDAY })
    }

    @After
    fun tearDown() {
        manager.cancelAll()
        if (::db.isInitialized) db.close()
        scope.cancel()
        file.delete()
    }

    private fun at(time: String) =
        ZonedDateTime.of(LocalDateTime.of(LocalDate.of(2026, 12, 22), LocalTime.parse(time)), ZoneId.of("Europe/Berlin"))

    private suspend fun add(goal: Goal = Goal.Daily, reminder: String? = null, name: String = "Run") = repository.add(
        Habit(
            name = name,
            colorKey = "blue",
            symbolKey = "run",
            reminderTime = reminder?.let(LocalTime::parse),
            createdAt = now.toInstant(),
        ),
        goal,
    )

    private fun text(tag: String): String? = manager.activeNotifications.firstOrNull { it.tag == tag }
        ?.notification?.extras?.run { getCharSequence(Notification.EXTRA_TEXT) ?: getCharSequence(Notification.EXTRA_TITLE) }
        ?.toString()

    /** Posting and removing take effect a moment after the call. */
    private fun await(what: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + 5_000
        while (!condition() && SystemClock.uptimeMillis() < deadline) SystemClock.sleep(50)
        assertTrue(what, condition())
    }

    private fun awaitReminders(vararg ids: Long) = await("reminders ${ids.toList()}") {
        manager.activeNotifications.filter { it.tag == "reminder" }.map { it.id.toLong() }.toSet() == ids.toSet()
    }

    private fun evening(count: Int) = context.resources.getQuantityString(R.plurals.evening_open, count, count)

    private fun awaitEvening(count: Int) {
        await("evening notice of $count") {
            val shown = manager.activeNotifications.singleOrNull { it.tag == "evening" }
                ?.notification?.extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()
            shown == if (count == 0) null else evening(count)
        }
        // Android drops updates of a notification when an app sends more than five a second.
        SystemClock.sleep(1_000)
    }

    /** A habit whose reminder is on screen. */
    private suspend fun shown(goal: Goal = Goal.Daily): Long {
        val id = add(goal, reminder = "08:00")
        now = at("08:00")
        reminders.refresh()
        awaitReminders(id)
        return id
    }

    @Test
    fun twoRefreshesAtOnceShowOneNotification() = runBlocking {
        val id = add(reminder = "08:00")
        now = at("08:00")

        coroutineScope { repeat(2) { launch(Dispatchers.Default) { reminders.refresh() } } }

        assertEquals(listOf(id), notifier.shown)
        awaitReminders(id)
    }

    @Test
    fun aReminderNamesTheHabitAndIsGoneAtMidnight() = runBlocking {
        shown()

        val notification = manager.activeNotifications.single { it.tag == "reminder" }.notification
        assertEquals("Run", notification.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertEquals(context.getString(R.string.open_today), text("reminder"))
        assertEquals(16 * 60 * 60 * 1000L, notification.timeoutAfter)
    }

    private fun buttons(tag: String): List<String> =
        manager.activeNotifications.single { it.tag == tag }.notification.actions.orEmpty().map { it.title.toString() }

    @Test
    fun onlyTheReminderCanBeCheckedOff() = runBlocking {
        settings.setEveningNotice(true)
        shown()
        now = at("20:00")
        reminders.refresh()
        awaitEvening(1)

        assertEquals(listOf(context.getString(R.string.check_off)), buttons("reminder"))
        assertEquals(emptyList<String>(), buttons("evening"))
    }

    @Test
    fun aCheckFromOutsideRemovesTheReminderAndCountsForTheEvening() = runBlocking {
        settings.setEveningNotice(true)
        val id = shown()
        add()
        now = at("20:00")
        reminders.refresh()
        awaitEvening(2)

        repository.record(Check(id, today, true))

        awaitReminders()
        awaitEvening(1)
    }

    @Test
    fun aWeeklyGoalShowsHowFarTheWeekIs() = runBlocking {
        shown(Goal.Weekly(3))
        assertEquals(context.getString(R.string.week_progress, 0, 3), text("reminder"))
    }

    @Test
    fun checkingOffRemovesTheReminder() = runBlocking {
        repository.setChecked(shown(), today, true)
        awaitReminders()
    }

    @Test
    fun deletingRemovesTheReminder() = runBlocking {
        repository.delete(shown())
        awaitReminders()
    }

    @Test
    fun archivingRemovesTheReminder() = runBlocking {
        repository.archive(shown())
        awaitReminders()
    }

    @Test
    fun theEveningNoticeLeavesArchivedHabitsOut() = runBlocking {
        settings.setEveningNotice(true)
        val id = add()
        add()
        now = at("20:00")
        reminders.refresh()
        awaitEvening(2)

        repository.archive(id)

        awaitEvening(1)
    }

    @Test
    fun theAlarmLeavesArchivedHabitsOut() = runBlocking {
        add(reminder = "18:00")
        val id = add(reminder = "08:00")
        assertEquals(at("08:00").toInstant(), alarms.last())

        repository.archive(id)

        assertEquals(at("18:00").toInstant(), alarms.last())
    }

    @Test
    fun switchingTheReminderOffRemovesIt() = runBlocking {
        val history = repository.history(shown())!!
        repository.update(history.habit.copy(reminderTime = null), Goal.Daily)
        awaitReminders()
    }

    @Test
    fun theAlarmIsSetForTheNextTime() = runBlocking {
        add(reminder = "18:00")
        add(reminder = "08:00")
        assertEquals(at("08:00").toInstant(), alarms.last())

        now = at("08:00")
        reminders.refresh()
        assertEquals(at("18:00").toInstant(), alarms.last())
    }

    @Test
    fun withoutRemindersTheAlarmIsCancelled() = runBlocking {
        add()
        assertEquals(listOf<Instant?>(null), alarms)
    }

    @Test
    fun theEveningNoticeCountsWhatCanStillBeDone() = runBlocking {
        settings.setEveningNotice(true)
        val weekly = add(Goal.Weekly(3))
        val first = add()
        val second = add()
        add(Goal.Weekdays(setOf(DayOfWeek.MONDAY)))
        repository.setChecked(weekly, today, true)
        now = at("20:00")

        reminders.refresh()
        awaitEvening(2)

        repository.setChecked(first, today, true)
        awaitEvening(1)

        repository.setChecked(second, today, true)
        awaitEvening(0)
    }

    @Test
    fun withNothingOpenThereIsNoEveningNoticeEvenWhenACheckIsTakenBack() = runBlocking {
        settings.setEveningNotice(true)
        val id = add()
        repository.setChecked(id, today, true)
        now = at("20:00")
        reminders.refresh()

        repository.setChecked(id, today, false)

        SystemClock.sleep(300)
        awaitEvening(0)
    }

    @Test
    fun switchingTheEveningNoticeOffRemovesIt() = runBlocking {
        settings.setEveningNotice(true)
        add()
        now = at("20:00")
        reminders.refresh()
        awaitEvening(1)

        settings.setEveningNotice(false)
        reminders.refresh()

        awaitEvening(0)
    }

    @Test
    fun planningStaysOffTheMainThread() = runBlocking {
        var thread: Thread? = null
        val setter = object : AlarmSetter {
            override fun set(at: Instant?) = Unit
        }
        val observed = Reminders(repository, settings, notifier, setter, { now }) {
            thread = Thread.currentThread()
            DayOfWeek.MONDAY
        }

        withContext(Dispatchers.Main) { observed.refresh() }

        assertNotEquals(Looper.getMainLooper().thread, thread)
    }
}

package eu.clearhabits.app

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import eu.clearhabits.app.data.Backup
import eu.clearhabits.app.data.HabitRepository
import eu.clearhabits.app.data.HabitsDb
import eu.clearhabits.app.data.Settings
import eu.clearhabits.app.data.replaceDamagedSettings
import eu.clearhabits.app.reminders.Notifier
import eu.clearhabits.app.reminders.ReminderAlarm
import eu.clearhabits.app.reminders.Reminders
import eu.clearhabits.app.ui.deviceWeekStart
import java.time.ZonedDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private val Context.settingsStore by preferencesDataStore("settings", corruptionHandler = replaceDamagedSettings)

class App : Application() {
    /** For work that no screen and no receiver owns. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val settings by lazy { Settings(settingsStore, ::now) }

    val repository: HabitRepository by lazy {
        val db = Room.databaseBuilder(this, HabitsDb::class.java, "habits.db").build()
        HabitRepository(db, ::now, onChanged = { reminders.refresh() })
    }

    val reminders: Reminders by lazy {
        Reminders(repository, settings, Notifier(this), ReminderAlarm(this), ::now) { deviceWeekStart(this) }
    }

    val backup by lazy { Backup(contentResolver, repository, settings, reminders::refresh, ::now) }

    override fun onCreate() {
        super.onCreate()
        scope.launch { reminders.refresh() }
    }

    // Read anew each time, so that a new time zone counts at once.
    fun now(): ZonedDateTime = ZonedDateTime.now()
}

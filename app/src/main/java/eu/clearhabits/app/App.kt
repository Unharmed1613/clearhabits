package eu.clearhabits.app

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import eu.clearhabits.app.data.HabitRepository
import eu.clearhabits.app.data.HabitsDb
import eu.clearhabits.app.data.Settings
import eu.clearhabits.app.data.replaceDamagedSettings
import java.time.ZonedDateTime

private val Context.settingsStore by preferencesDataStore("settings", corruptionHandler = replaceDamagedSettings)

class App : Application() {
    val settings by lazy { Settings(settingsStore, ::now) }

    val repository: HabitRepository by lazy {
        val db = Room.databaseBuilder(this, HabitsDb::class.java, "habits.db").build()
        HabitRepository(db, ::now, onChanged = {})
    }

    // Read anew each time, so that a new time zone counts at once.
    private fun now(): ZonedDateTime = ZonedDateTime.now()
}

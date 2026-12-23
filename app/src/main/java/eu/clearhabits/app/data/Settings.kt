package eu.clearhabits.app.data

import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** A settings file that cannot be read starts over; without this the app would crash at every start. */
val replaceDamagedSettings = ReplaceFileCorruptionHandler { emptyPreferences() }

class Settings(private val store: DataStore<Preferences>, private val clock: () -> ZonedDateTime) {
    val eveningNotice: Flow<Boolean> = read { it[EVENING_NOTICE] ?: false }
    val eveningTime: Flow<LocalTime> = read { it.eveningTime() }

    /** The last day whose evening notice has been dealt with, shown or not. */
    val eveningShownOn: Flow<LocalDate?> = read { it[EVENING_SHOWN_ON]?.let(LocalDate::parse) }

    suspend fun setEveningNotice(on: Boolean) {
        store.edit {
            it[EVENING_NOTICE] = on
            it.decideAboutToday()
        }
    }

    suspend fun setEveningTime(time: LocalTime) {
        store.edit {
            it[EVENING_TIME] = time.toString()
            it.decideAboutToday()
        }
    }

    suspend fun setEvening(on: Boolean, time: LocalTime) {
        store.edit {
            it[EVENING_NOTICE] = on
            it[EVENING_TIME] = time.toString()
            it.decideAboutToday()
        }
    }

    suspend fun markEveningShown(day: LocalDate) {
        store.edit { it[EVENING_SHOWN_ON] = day.toString() }
    }

    private fun MutablePreferences.decideAboutToday() {
        val handled = handledOn(eveningTime(), clock())
        if (handled == null) remove(EVENING_SHOWN_ON) else this[EVENING_SHOWN_ON] = handled.toString()
    }

    private fun Preferences.eveningTime(): LocalTime =
        this[EVENING_TIME]?.let(LocalTime::parse) ?: LocalTime.of(20, 0)

    private fun <T> read(value: (Preferences) -> T): Flow<T> = store.data.map(value).distinctUntilChanged()

    private companion object {
        val EVENING_NOTICE = booleanPreferencesKey("evening_notice")
        val EVENING_TIME = stringPreferencesKey("evening_time")
        val EVENING_SHOWN_ON = stringPreferencesKey("evening_shown_on")
    }
}

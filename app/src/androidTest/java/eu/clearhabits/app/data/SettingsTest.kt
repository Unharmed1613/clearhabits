package eu.clearhabits.app.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SettingsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val file = File(context.cacheDir, "test-${UUID.randomUUID()}.preferences_pb")
    private val today = LocalDate.of(2026, 12, 22)
    private var now = at("21:00")
    private val settings by lazy {
        Settings(
            PreferenceDataStoreFactory.create(corruptionHandler = replaceDamagedSettings, scope = scope) { file },
        ) { now }
    }

    @After
    fun tearDown() {
        scope.cancel()
        file.delete()
    }

    private fun at(time: String) =
        ZonedDateTime.of(LocalDateTime.of(LocalDate.of(2026, 12, 22), LocalTime.parse(time)), ZoneId.of("Europe/Berlin"))

    private suspend fun assertDefaults() {
        assertEquals(false, settings.eveningNotice.first())
        assertEquals(LocalTime.of(20, 0), settings.eveningTime.first())
        assertEquals(null, settings.eveningShownOn.first())
    }

    @Test
    fun theNoticeIsOffAtFirst() = runBlocking { assertDefaults() }

    @Test
    fun switchedOnAfterItsTimeTheNoticeWaitsForTomorrow() = runBlocking {
        settings.setEveningNotice(true)

        assertEquals(true, settings.eveningNotice.first())
        assertEquals(today, settings.eveningShownOn.first())
    }

    @Test
    fun switchedOnBeforeItsTimeTheNoticeComesToday() = runBlocking {
        settings.markEveningShown(today)
        now = at("19:00")

        settings.setEveningNotice(true)

        assertEquals(null, settings.eveningShownOn.first())
    }

    @Test
    fun aNewTimeDecidesTheSameWay() = runBlocking {
        settings.setEveningTime(LocalTime.of(20, 30))
        assertEquals(LocalTime.of(20, 30), settings.eveningTime.first())
        assertEquals(today, settings.eveningShownOn.first())

        settings.setEveningTime(LocalTime.of(22, 0))
        assertEquals(null, settings.eveningShownOn.first())
    }

    @Test
    fun switchAndTimeCanBeSetTogether() = runBlocking {
        now = at("12:00")

        settings.setEvening(true, LocalTime.of(8, 0))

        assertEquals(true, settings.eveningNotice.first())
        assertEquals(LocalTime.of(8, 0), settings.eveningTime.first())
        assertEquals(today, settings.eveningShownOn.first())
    }

    @Test
    fun aDamagedFileGivesTheDefaultsAndTakesNewValues() = runBlocking {
        file.writeText("not a settings file")

        assertDefaults()
        settings.setEveningNotice(true)
        assertEquals(true, settings.eveningNotice.first())
    }
}

package eu.clearhabits.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.R
import eu.clearhabits.app.cloud.CloudFixture
import eu.clearhabits.app.cloud.CloudProblem
import eu.clearhabits.app.cloud.NoGoogle
import eu.clearhabits.app.data.GoogleBackup
import eu.clearhabits.app.ui.settings.CloudViewModel
import eu.clearhabits.app.ui.settings.SettingsScreen
import eu.clearhabits.app.ui.settings.SettingsViewModel
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudSectionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val fixture = CloudFixture()
    private val app = fixture.app
    private val googleBackup = GoogleBackup(app.context)
    private val googleBackupBefore = googleBackup.on

    @After
    fun tearDown() {
        googleBackup.on = googleBackupBefore
        fixture.close()
    }

    private fun show() {
        val settings = SettingsViewModel(app.settings, {}, fixture.backup, { true })
        val cloud = CloudViewModel(fixture.cloud, NoGoogle, googleBackup)
        compose.setContent {
            ClearHabitsTheme(darkTheme = false) { SettingsScreen(settings, onBack = {}, cloud = cloud) }
        }
    }

    private fun tap(id: Int) = compose.onNodeWithText(app.text(id)).performScrollTo().performClick()

    @Test
    fun googleBackupIsOffAtFirst() {
        app.context.deleteSharedPreferences("google_backup")
        assertFalse(GoogleBackup(app.context).on)
    }

    @Test
    fun googleBackupIsSwitched() {
        googleBackup.on = true
        show()
        val switch = compose.onNode(isToggleable() and hasText(app.text(R.string.automatic_backup)))
        switch.performScrollTo().assertIsOn().performClick()
        switch.assertIsOff()
        assertFalse(GoogleBackup(app.context).on)
    }

    @Test
    fun onlyRegisteredServicesAreThere() {
        show()
        compose.onNodeWithText(app.text(R.string.cloud_connect, "Dropbox")).assertExists()
        compose.onNodeWithText(app.text(R.string.cloud_connect, "Koofr")).assertDoesNotExist()
    }

    @Test
    fun aBackupIsMadeAndRestored() {
        runBlocking {
            fixture.connect()
            app.add("A")
        }
        show()
        tap(R.string.cloud_save_now)
        compose.waitUntil(20_000) { fixture.dropbox.files.size == 1 }
        runBlocking {
            app.repository.histories.first().forEach { app.repository.delete(it.habit.id) }
            app.add("B")
        }

        compose.waitUntil(20_000) { fixture.cloud.link.value?.savedAt != null }
        compose.waitForIdle()
        tap(R.string.cloud_restore)
        compose.waitFor(app.text(R.string.cloud_this_device))
        compose.onNodeWithText(app.text(R.string.cloud_this_device)).performClick()
        compose.waitFor(app.text(R.string.read_explanation))
        assertEquals(listOf("B"), names())
        compose.onNodeWithText(app.text(R.string.replace)).performClick()
        compose.waitUntil(20_000) { names() == listOf("A") }
    }

    private fun names() = runBlocking { app.repository.histories.first().map { it.habit.name } }

    @Test
    fun anExpiredConnectionOffersToSignInAgain() {
        runBlocking {
            fixture.connect()
            fixture.store.update(fixture.store.link.value!!.id) { it.copy(problem = CloudProblem.SIGN_IN_AGAIN) }
        }
        show()
        compose.onNodeWithText(app.text(R.string.cloud_sign_in_again)).assertExists()
        compose.onNodeWithText(app.text(R.string.cloud_save_now)).assertDoesNotExist()
        tap(R.string.cloud_disconnect)
        confirmDisconnect()
        compose.waitFor(app.text(R.string.cloud_connect, "Dropbox"))
    }

    private val question = app.text(R.string.cloud_disconnect_question, "Dropbox")

    private fun confirmDisconnect() {
        compose.waitFor(question)
        compose.onNode(hasText(app.text(R.string.cloud_disconnect)) and hasAnyAncestor(isDialog())).performClick()
    }

    @Test
    fun disconnectingAsksFirst() {
        runBlocking { fixture.connect() }
        show()
        tap(R.string.cloud_disconnect)
        compose.waitFor(question)
        compose.onNodeWithText(app.text(R.string.cloud_disconnect_explanation)).assertExists()
        compose.onNodeWithText(app.text(R.string.cancel)).performClick()
        compose.waitFor(hasText(question), there = false)
        assertNotNull(fixture.cloud.link.value)

        tap(R.string.cloud_disconnect)
        confirmDisconnect()
        compose.waitUntil(20_000) { fixture.cloud.link.value == null }
    }
}

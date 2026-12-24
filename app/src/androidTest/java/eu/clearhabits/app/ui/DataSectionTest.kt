package eu.clearhabits.app.ui

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.R
import eu.clearhabits.app.data.Backup
import eu.clearhabits.app.ui.settings.DataMessage
import eu.clearhabits.app.ui.settings.SettingsScreen
import eu.clearhabits.app.ui.settings.SettingsViewModel
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Export and import on storage of its own, without the file dialogs of the system. */
@RunWith(AndroidJUnit4::class)
class DataSectionTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val fixture = Fixture()
    private val file = File(fixture.context.cacheDir, "test-${UUID.randomUUID()}.json")
    private val backup =
        Backup(fixture.context.contentResolver, fixture.repository, fixture.settings, {}, { fixture.now })
    private val model = SettingsViewModel(fixture.settings, {}, backup, { true })
    private val messages = mutableListOf<DataMessage>()

    @After
    fun tearDown() {
        fixture.close()
        file.delete()
    }

    private fun show() {
        compose.setContent {
            // Before the screen shows and clears it.
            model.message?.let { if (messages.lastOrNull() != it) messages += it }
            ClearHabitsTheme(darkTheme = false) { SettingsScreen(model, onBack = {}, onInfo = {}) }
        }
        compose.onNodeWithText(fixture.text(R.string.save_backup)).performScrollTo().assertIsDisplayed()
    }

    private fun names() = runBlocking { fixture.repository.histories.first().map { it.habit.name } }

    private fun question(count: Int) = fixture.context.resources.getQuantityString(R.plurals.read_question, count, count)

    /** A backup of A and B in the file, and only C in the app. */
    private fun prepare() = runBlocking {
        val ids = listOf(fixture.add("A"), fixture.add("B"))
        check(backup.exportJson(Uri.fromFile(file)))
        ids.forEach { fixture.repository.delete(it) }
        fixture.add("C")
    }

    @Test
    fun cancellingLeavesEverythingAsItIs() {
        prepare()
        show()
        model.pickImport(Uri.fromFile(file))
        compose.waitFor(question(2))
        compose.onNodeWithText(fixture.text(R.string.read_explanation)).assertExists()

        compose.onNodeWithText(fixture.text(R.string.cancel)).performClick()

        compose.waitFor(hasText(question(2)), there = false)
        assertNull(model.pendingImport)
        assertEquals(listOf("C"), names())
        assertEquals(emptyList<DataMessage>(), messages)
    }

    @Test
    fun replacingReplaces() {
        prepare()
        show()
        model.pickImport(Uri.fromFile(file))
        compose.waitFor(question(2))
        // What was checked is what is read, whatever becomes of the file.
        file.writeText("gone")

        compose.onNodeWithText(fixture.text(R.string.replace)).performClick()

        compose.waitUntil(20_000) { messages == listOf(DataMessage.IMPORTED) }
        assertEquals(listOf("A", "B"), names())
        compose.waitUntil(20_000) { model.message == null }
    }

    @Test
    fun aWrongFileIsReportedWithoutAQuestion() {
        prepare()
        show()
        fun pick(expected: DataMessage) {
            messages.clear()
            model.pickImport(Uri.fromFile(file))
            compose.waitUntil(20_000) { messages == listOf(expected) }
            assertNull(model.pendingImport)
            compose.waitUntil(20_000) { model.message == null }
        }

        file.writeText("a photo")
        pick(DataMessage.NOT_A_BACKUP)
        file.writeText("""{ "app": "clearhabits", "formatVersion": 2 }""")
        pick(DataMessage.TOO_NEW)
        file.delete()
        pick(DataMessage.NOT_READ)
        assertEquals(listOf("C"), names())
    }

    @Test
    fun savingIsReported() {
        prepare()
        show()
        model.exportJson(Uri.fromFile(file))
        compose.waitUntil(20_000) { messages == listOf(DataMessage.SAVED) }
        compose.waitUntil(20_000) { model.message == null }
        messages.clear()
        model.exportJson(Uri.fromFile(File(file, "impossible")))
        compose.waitUntil(20_000) { messages == listOf(DataMessage.NOT_SAVED) }
    }
}

package eu.clearhabits.app.ui

import android.app.NotificationManager
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.App
import eu.clearhabits.app.MainActivity
import eu.clearhabits.app.R
import eu.clearhabits.app.info.Apache2
import eu.clearhabits.app.reminders.Notifier
import java.time.LocalTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The settings in the app as a whole; what was set before is put back. */
@RunWith(AndroidJUnit4::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val app = context.applicationContext as App
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var noticeBefore = false
    private lateinit var timeBefore: LocalTime

    @Before
    fun setUp() = runBlocking {
        noticeBefore = app.settings.eveningNotice.first()
        timeBefore = app.settings.eveningTime.first()
        app.settings.setEveningNotice(false)
        app.settings.setEveningTime(LocalTime.of(20, 0))
    }

    @After
    fun tearDown() = runBlocking {
        app.settings.setEveningTime(timeBefore)
        app.settings.setEveningNotice(noticeBefore)
        app.reminders.refresh()
    }

    private fun text(id: Int, vararg args: Any) = context.getString(id, *args)

    private val switch get() = isToggleable() and hasText(text(R.string.evening_notice))

    private fun open() {
        compose.waitFor(hasContentDescription(text(R.string.settings)))
        compose.onNodeWithContentDescription(text(R.string.settings)).performClick()
        compose.waitFor(switch)
    }

    @Test
    fun switchAndTimeAreStillThereNextTime() {
        ActivityScenario.launch(MainActivity::class.java).use {
            open()
            compose.onNode(switch).assertIsOff().performClick()
            compose.waitFor(switch and isOn())
            compose.waitFor(timeText(context, LocalTime.of(20, 0)))
        }
        runBlocking { app.settings.setEveningTime(LocalTime.of(21, 15)) }

        ActivityScenario.launch(MainActivity::class.java).use {
            open()
            compose.waitFor(switch and isOn())
            compose.onNode(switch).assertIsOn()
            compose.onNodeWithText(timeText(context, LocalTime.of(21, 15))).assertExists()
        }
    }

    @Test
    fun theTimeIsPickedInADialog() {
        runBlocking { app.settings.setEveningNotice(true) }
        ActivityScenario.launch(MainActivity::class.java).use {
            open()
            compose.onNodeWithText(timeText(context, LocalTime.of(20, 0))).performClick()
            // The hour on the clock face; the minutes stay at 0.
            compose.onAllNodes(hasText("21") or hasContentDescription("21", substring = true)).onFirst().performClick()
            compose.onNodeWithText(text(R.string.ok)).performClick()
            compose.waitUntil(20_000) {
                runBlocking { app.settings.eveningTime.first() } == LocalTime.of(21, 0)
            }
        }
    }

    @Test
    fun switchingOffRemovesTheNoticeOnScreen() {
        runBlocking { app.settings.setEveningNotice(true) }
        ActivityScenario.launch(MainActivity::class.java).use {
            open()
            compose.waitFor(switch and isOn())
            Notifier(context).showEvening(2, app.now())
            compose.waitUntil(20_000) { eveningShown() }

            compose.onNode(switch).performClick()

            compose.waitUntil(20_000) { !eveningShown() }
        }
    }

    private fun eveningShown() = manager.activeNotifications.any { it.tag == "evening" }

    @Test
    fun infoIsOnTheFirstScreenAndHoldsTheLinksAndLicences() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.waitFor(hasContentDescription(text(R.string.info_page_title)))
            compose.onNodeWithContentDescription(text(R.string.info_page_title)).performClick()
            val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName!!
            compose.waitFor(text(R.string.info_page_version, version))
            for (link in listOf(R.string.info_page_privacy, R.string.info_page_terms, R.string.info_page_source)) {
                compose.onNodeWithText(text(link)).performScrollTo().assertHasClickAction()
            }
            compose.onNodeWithText(text(R.string.info_page_libraries)).performScrollTo().performClick()
            // The licence texts stand below the libraries, which name the licence as well.
            compose.waitFor(hasText(Apache2.name) and hasClickAction())
            compose.onNode(hasText(Apache2.name) and hasClickAction()).performScrollTo().performClick()
            compose.waitFor("TERMS AND CONDITIONS")

            // Licence, libraries, info page: back leads through all three to the first screen.
            repeat(3) {
                compose.waitForIdle()
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            }
            compose.waitFor(hasContentDescription(text(R.string.settings)))
        }
    }
}

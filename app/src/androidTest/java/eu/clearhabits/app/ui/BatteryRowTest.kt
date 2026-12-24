package eu.clearhabits.app.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.R
import eu.clearhabits.app.data.Backup
import eu.clearhabits.app.reminders.BatteryLimit
import eu.clearhabits.app.ui.settings.SettingsScreen
import eu.clearhabits.app.ui.settings.SettingsViewModel
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The row in the settings that leads to the battery page of the system. */
@RunWith(AndroidJUnit4::class)
class BatteryRowTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val fixture = Fixture()
    private var limit = BatteryLimit.OPTIMIZED
    private val model = SettingsViewModel(
        fixture.settings,
        {},
        Backup(fixture.context.contentResolver, fixture.repository, fixture.settings, {}, { fixture.now }),
        { true },
        { limit },
    )

    @After
    fun tearDown() = fixture.close()

    @Test
    fun theRowIsThereForAsLongAsAndroidHoldsBack() {
        compose.setContent { ClearHabitsTheme(darkTheme = false) { SettingsScreen(model, onBack = {}, onInfo = {}) } }
        val row = hasText(fixture.text(R.string.reminders_late))
        compose.waitFor(row)

        limit = BatteryLimit.NONE
        compose.runOnUiThread { model.onResume() }
        compose.waitFor(row, there = false)

        limit = BatteryLimit.BLOCKED
        compose.runOnUiThread { model.onResume() }
        compose.waitFor(row)
    }
}

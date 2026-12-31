package eu.clearhabits.app.ui

import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.App
import eu.clearhabits.app.R
import eu.clearhabits.app.data.DecodeResult
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test

/**
 * Draws the pictures for the store and the website, nothing is tested here. Replaces the habits in the
 * debug app by those of files/store.json, so it only runs when asked to with `-e store true`.
 */
class StoreScreens {
    @get:Rule
    val compose = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext.applicationContext as App
    private lateinit var activity: ComponentActivity

    private fun text(id: Int) = activity.getString(id)

    /** On a display of its own when `-e display` names one, so that other apps cannot cover it. */
    private fun open() {
        val display = InstrumentationRegistry.getArguments().getString("display")?.toInt() ?: Display.DEFAULT_DISPLAY
        activity = instrumentation.startActivitySync(
            Intent(instrumentation.targetContext, ComponentActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            ActivityOptions.makeBasic().setLaunchDisplayId(display).toBundle(),
        ) as ComponentActivity
    }

    /** Android gives up on a picture after a moment, which is too soon on a busy emulator. */
    private fun picture(tries: Int = 10): Bitmap = try {
        compose.onNodeWithTag(TAG).captureToImage().asAndroidBitmap()
    } catch (e: AssertionError) {
        if (tries == 1) throw e
        Thread.sleep(1_000)
        picture(tries - 1)
    }

    private fun save(name: String) {
        compose.waitForIdle()
        val picture = picture()
        File(app.filesDir, "store-$name.png").outputStream().use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun draw() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("store") == "true")
        val habits = runBlocking {
            val file = app.backup.read(Uri.fromFile(File(app.filesDir, "store.json"))) as DecodeResult.Ok
            app.backup.import(file.file)
            file.file.habits
        }
        var dark by mutableStateOf(false)
        open()
        instrumentation.runOnMainSync {
            activity.setContent {
                // Without the bars of the system, whatever the size of the screen.
                val size = with(LocalDensity.current) { Modifier.requiredSize(1080.toDp(), 2280.toDp()) }
                Box(Modifier.consumeWindowInsets(WindowInsets.safeDrawing).then(size).testTag(TAG)) {
                    ClearHabitsTheme(darkTheme = dark) { AppNavigation(openToday = false, onTodayOpened = {}) }
                }
            }
        }
        val first = habits.first().name
        compose.waitFor(first)
        save("today")
        dark = true
        save("dark")
        dark = false
        compose.onNodeWithText(text(R.string.filter_all)).performClick()
        save("all")
        compose.onNodeWithText(first).performClick()
        compose.waitFor(text(R.string.longest_streak))
        save("detail")
        compose.onNodeWithContentDescription(text(R.string.edit)).performClick()
        compose.waitFor(hasContentDescription(text(R.string.edit)), there = false)
        compose.waitFor(text(R.string.save))
        save("edit")
        instrumentation.runOnMainSync { activity.finish() }
    }

    private companion object {
        const val TAG = "store"
    }
}

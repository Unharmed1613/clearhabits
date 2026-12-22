package eu.clearhabits.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import eu.clearhabits.app.reminders.ACTION_OPEN_TODAY
import eu.clearhabits.app.ui.AppNavigation
import eu.clearhabits.app.ui.theme.ClearHabitsTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    /** A notification was tapped while the app was open on some screen. */
    private var openToday by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ClearHabitsTheme { AppNavigation(openToday, onTodayOpened = { openToday = false }) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_OPEN_TODAY) openToday = true
    }

    // The process may live on for days, so its start alone is not every start of the app.
    override fun onStart() {
        super.onStart()
        val app = application as App
        app.scope.launch { app.reminders.refresh() }
    }
}

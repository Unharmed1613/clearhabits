package eu.clearhabits.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import eu.clearhabits.app.App
import eu.clearhabits.app.reminders.NotificationAccess
import eu.clearhabits.app.ui.today.TodayScreen
import eu.clearhabits.app.ui.today.TodayViewModel

private const val TODAY = "today"

/** The app's screens and the ways between them. [openToday] is what a tapped notification asks for. */
@Composable
fun AppNavigation(openToday: Boolean, onTodayOpened: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val nav = rememberNavController()
    LaunchedEffect(openToday) {
        if (openToday) {
            nav.popBackStack(TODAY, inclusive = false)
            onTodayOpened()
        }
    }
    NavHost(nav, startDestination = TODAY) {
        composable(TODAY) {
            val model = viewModel {
                TodayViewModel(
                    app.repository, app.settings, app::now, { deviceWeekStart(app) }, { NotificationAccess.allowed(app) },
                )
            }
            TodayScreen(model, onAdd = {}, onOpen = {}, onSettings = {})
        }
    }
}

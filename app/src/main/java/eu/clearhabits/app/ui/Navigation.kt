package eu.clearhabits.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import eu.clearhabits.app.App
import eu.clearhabits.app.reminders.NotificationAccess
import eu.clearhabits.app.ui.detail.DetailScreen
import eu.clearhabits.app.ui.detail.DetailViewModel
import eu.clearhabits.app.ui.edit.EditScreen
import eu.clearhabits.app.ui.edit.EditViewModel
import eu.clearhabits.app.ui.today.TodayScreen
import eu.clearhabits.app.ui.today.TodayViewModel

private const val TODAY = "today"
private const val EDIT = "edit"
private const val DETAIL = "detail"
private const val ID = "id"

/** The app's screens and the ways between them. [openToday] is what a tapped notification asks for. */
@Composable
fun AppNavigation(openToday: Boolean, onTodayOpened: () -> Unit) {
    val app = LocalContext.current.applicationContext as App
    val nav = rememberNavController()
    LaunchedEffect(openToday) {
        if (openToday) {
            // A form may hold unsaved input, so it stays.
            if (nav.currentDestination?.route?.startsWith(EDIT) != true) nav.popBackStack(TODAY, inclusive = false)
            onTodayOpened()
        }
    }
    NavHost(nav, startDestination = TODAY) {
        composable(TODAY) { entry ->
            val model = viewModel {
                TodayViewModel(
                    app.repository, app.settings, app::now, { deviceWeekStart(app) }, { NotificationAccess.allowed(app) },
                )
            }
            TodayScreen(
                model,
                onAdd = { nav.open(entry, "$EDIT/0") },
                onOpen = { nav.open(entry, "$DETAIL/$it") },
                onSettings = {},
            )
        }
        composable("$DETAIL/{$ID}", listOf(navArgument(ID) { type = NavType.LongType })) { entry ->
            val model = viewModel {
                DetailViewModel(app.repository, app::now, { deviceWeekStart(app) }, entry.habitId)
            }
            DetailScreen(
                model,
                onBack = { nav.close(entry) },
                onEdit = { nav.open(entry, "$EDIT/${entry.habitId}") },
            )
        }
        composable("$EDIT/{$ID}", listOf(navArgument(ID) { type = NavType.LongType })) { entry ->
            val model = viewModel {
                EditViewModel(
                    app.repository, app::now, createSavedStateHandle(), entry.habitId, { NotificationAccess.allowed(app) },
                )
            }
            EditScreen(model, deviceWeekStart(app), onClose = { nav.close(entry) })
        }
    }
}

private val NavBackStackEntry.habitId: Long get() = arguments?.getLong(ID) ?: 0

// Only from the screen on top: a second tap while it is leaving would open or close another one.

private fun NavController.open(from: NavBackStackEntry, route: String) {
    if (from.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) navigate(route)
}

private fun NavController.close(screen: NavBackStackEntry) {
    if (currentBackStackEntry == screen) popBackStack()
}

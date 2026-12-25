package eu.clearhabits.app.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import eu.clearhabits.app.App
import eu.clearhabits.app.R
import eu.clearhabits.app.reminders.BatteryAccess
import eu.clearhabits.app.reminders.NotificationAccess
import eu.clearhabits.app.ui.archive.ArchiveScreen
import eu.clearhabits.app.ui.archive.ArchiveViewModel
import eu.clearhabits.app.ui.detail.DetailScreen
import eu.clearhabits.app.ui.detail.DetailViewModel
import eu.clearhabits.app.ui.edit.EditScreen
import eu.clearhabits.app.ui.edit.EditViewModel
import eu.clearhabits.app.ui.settings.CloudViewModel
import eu.clearhabits.app.ui.settings.InfoScreen
import eu.clearhabits.app.ui.settings.LicenseScreen
import eu.clearhabits.app.ui.settings.SettingsScreen
import eu.clearhabits.app.ui.settings.SettingsViewModel
import eu.clearhabits.app.ui.today.TodayScreen
import eu.clearhabits.app.ui.today.TodayViewModel

private const val TODAY = "today"
private const val EDIT = "edit"
private const val DETAIL = "detail"
private const val ARCHIVE = "archive"
private const val SETTINGS = "settings"
private const val INFO = "info"
private const val APACHE_LICENSE = "license/apache"
private const val BSD_LICENSE = "license/bsd"
private const val ID = "id"

private const val POP_MILLIS = 100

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
    // Outside of the screens, so it belongs to the activity.
    val undo = viewModel { UndoHost() }
    WithUndo(undo) { Screens(app, nav, undo) }
}

@Composable
private fun Screens(app: App, nav: NavHostController, undo: UndoOffers) {
    NavHost(
        nav,
        startDestination = TODAY,
        // The leaving screen lies on top and takes every tap until it is gone, by default for 700 ms.
        popEnterTransition = { fadeIn(tween(POP_MILLIS)) },
        popExitTransition = { fadeOut(tween(POP_MILLIS)) },
    ) {
        composable(TODAY) { entry ->
            val model = viewModel {
                TodayViewModel(
                    app.repository, app.settings, app::now, { deviceWeekStart(app) }, { NotificationAccess.allowed(app) },
                    { BatteryAccess.limit(app) },
                    undo,
                )
            }
            TodayScreen(
                model,
                onAdd = { nav.open(entry, "$EDIT/0") },
                onOpen = { nav.open(entry, "$DETAIL/$it") },
                onArchive = { nav.open(entry, ARCHIVE) },
                onSettings = { nav.open(entry, SETTINGS) },
            )
        }
        composable("$DETAIL/{$ID}", listOf(navArgument(ID) { type = NavType.LongType })) { entry ->
            val model = viewModel {
                DetailViewModel(app.repository, app::now, { deviceWeekStart(app) }, entry.habitId, undo)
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
        composable(ARCHIVE) { entry ->
            val model = viewModel { ArchiveViewModel(app.repository, app::now) { deviceWeekStart(app) } }
            ArchiveScreen(
                model,
                deviceWeekStart(app),
                onBack = { nav.close(entry) },
                onOpen = { nav.open(entry, "$DETAIL/$it") },
            )
        }
        composable(SETTINGS) { entry ->
            val model = viewModel {
                SettingsViewModel(
                    app.settings,
                    refreshReminders = {
                        app.reminders.refresh()
                        // The evening notice is part of the backup.
                        app.cloud.changed()
                    },
                    app.backup,
                    { NotificationAccess.allowed(app) },
                    { BatteryAccess.limit(app) },
                )
            }
            val cloud = viewModel { CloudViewModel(app.cloud, app.googleAccess, app.googleBackup) }
            SettingsScreen(model, onBack = { nav.close(entry) }, onInfo = { nav.open(entry, INFO) }, cloud = cloud)
        }
        composable(INFO) { entry ->
            InfoScreen(
                onBack = { nav.close(entry) },
                onApacheLicense = { nav.open(entry, APACHE_LICENSE) },
                onBsdLicense = { nav.open(entry, BSD_LICENSE) },
            )
        }
        composable(APACHE_LICENSE) { entry ->
            LicenseScreen(R.string.license_apache, R.raw.apache_license_2_0, onBack = { nav.close(entry) })
        }
        composable(BSD_LICENSE) { entry ->
            LicenseScreen(R.string.license_bsd, R.raw.bsd_3_clause_protobuf, onBack = { nav.close(entry) })
        }
    }
}

private val NavBackStackEntry.habitId: Long get() = arguments?.getLong(ID) ?: 0

// Only from the screen on top: a second tap while it is leaving would open or close another one.

private fun NavController.open(from: NavBackStackEntry, route: String) {
    if (currentBackStackEntry == from) navigate(route)
}

private fun NavController.close(screen: NavBackStackEntry) {
    if (currentBackStackEntry == screen) popBackStack()
}

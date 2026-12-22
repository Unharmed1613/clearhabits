package eu.clearhabits.app.reminders

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings

object NotificationAccess {
    /** Whether the permission is there and the app's notifications are not switched off. */
    fun allowed(context: Context): Boolean =
        context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()

    /** The system's page for the app's notifications. */
    fun settingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
}

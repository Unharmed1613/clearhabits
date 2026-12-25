package eu.clearhabits.app.reminders

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager

/** How far Android holds the app back while no screen of it is open. */
enum class BatteryLimit {
    /** Exempt from the battery optimization. */
    NONE,

    /** The usual state: reminders come, though they can be late. */
    OPTIMIZED,

    /** Someone has forbidden the background: alarms do not go off, so no reminder comes. */
    BLOCKED,
}

object BatteryAccess {
    fun limit(context: Context): BatteryLimit = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            context.getSystemService(ActivityManager::class.java).isBackgroundRestricted -> BatteryLimit.BLOCKED
        context.getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName) -> BatteryLimit.NONE
        else -> BatteryLimit.OPTIMIZED
    }
}

/** Why reminders do not arrive at all. */
enum class ReminderProblem { NOTIFICATIONS_OFF, BACKGROUND_BLOCKED }

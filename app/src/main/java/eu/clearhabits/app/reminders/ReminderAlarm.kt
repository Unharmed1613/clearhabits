package eu.clearhabits.app.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.Instant

/** The one wake-up call for whatever comes next; null takes it back. */
interface AlarmSetter {
    fun set(at: Instant?)
}

/**
 * Two inexact alarms for the same moment; exact ones need a permission of their own. The one with
 * a window comes within ten minutes, but not while the device sleeps deeply. The other one comes
 * even then, though Android may take up to an hour for it.
 */
class ReminderAlarm(private val context: Context) : AlarmSetter {
    private val manager = context.getSystemService(AlarmManager::class.java)

    override fun set(at: Instant?) {
        val inWindow = wakeUp(IN_WINDOW)
        val whileIdle = wakeUp(WHILE_IDLE)
        if (at == null) {
            manager.cancel(inWindow)
            manager.cancel(whileIdle)
            return
        }
        val millis = at.toEpochMilli()
        manager.setWindow(AlarmManager.RTC_WAKEUP, millis, WINDOW_MILLIS, inWindow)
        manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, whileIdle)
    }

    private fun wakeUp(requestCode: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        requestCode,
        Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private companion object {
        const val WHILE_IDLE = 0
        const val IN_WINDOW = 1

        /** The shortest window Android 12 and newer grant. */
        const val WINDOW_MILLIS = 10 * 60 * 1000L
    }
}

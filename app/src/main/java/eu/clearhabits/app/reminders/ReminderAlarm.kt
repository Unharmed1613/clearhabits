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

/** Inexact on purpose: exact alarms need a permission of their own. */
class ReminderAlarm(private val context: Context) : AlarmSetter {
    private val manager = context.getSystemService(AlarmManager::class.java)

    override fun set(at: Instant?) {
        val wakeUp = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, ReminderReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (at == null) manager.cancel(wakeUp)
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toEpochMilli(), wakeUp)
    }
}

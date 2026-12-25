package eu.clearhabits.app.reminders

import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** The alarm has gone off. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = refreshAll(context)
}

/**
 * The alarm is gone or wrong: after a restart or an app update, or when time or time zone changed.
 * Or the widgets speak the old language.
 */
// Not exported, so nobody but the system can send it anything.
@SuppressLint("UnsafeProtectedBroadcastReceiver")
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = refreshAll(context)
}

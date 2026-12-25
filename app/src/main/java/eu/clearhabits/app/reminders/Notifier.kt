package eu.clearhabits.app.reminders

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import eu.clearhabits.app.MainActivity
import eu.clearhabits.app.R
import eu.clearhabits.app.core.DayStatus
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.reminders.CheckReceiver.Companion.putCheck
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/** The action of the intent that opens [MainActivity] on the today screen. */
const val ACTION_OPEN_TODAY = "eu.clearhabits.app.OPEN_TODAY"

private const val REMINDER_CHANNEL = "reminders"
private const val EVENING_CHANNEL = "evening"
private const val REMINDER_TAG = "reminder"
private const val EVENING_TAG = "evening"
private const val EXTRA_COUNT = "eu.clearhabits.app.COUNT"

/** Shows and removes notifications; does nothing while they are not allowed. */
open class Notifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    open fun showReminder(history: HabitHistory, status: DayStatus, now: ZonedDateTime) {
        val text = status.week
            ?.let { context.getString(R.string.week_progress, it.done, it.times) }
            ?: context.getString(R.string.open_today)
        val notification = builder(REMINDER_CHANNEL, R.string.reminders_channel, now)
            .setContentTitle(history.habit.name)
            .setContentText(text)
            .addAction(checkOff(history.habit.id, now.toLocalDate()))
            .build()
        post(REMINDER_TAG, history.habit.id.toInt(), notification)
    }

    fun showEvening(openCount: Int, now: ZonedDateTime) = postEvening(openCount, now, silently = false)

    /**
     * Removes the reminders of all habits but [openHabitIds], and brings the evening notice, if it
     * is showing, in line with [openCount].
     */
    fun keepOnly(openHabitIds: Set<Long>, openCount: Int, now: ZonedDateTime) {
        val active = manager.activeNotifications
        val openIds = openHabitIds.map { it.toInt() }.toSet()
        active.filter { it.tag == REMINDER_TAG && it.id !in openIds }
            .forEach { manager.cancel(REMINDER_TAG, it.id) }
        val evening = active.firstOrNull { it.tag == EVENING_TAG } ?: return
        when (openCount) {
            0 -> manager.cancel(EVENING_TAG, evening.id)
            evening.notification.extras.getInt(EXTRA_COUNT) -> {}
            else -> postEvening(openCount, now, silently = true)
        }
    }

    private fun postEvening(openCount: Int, now: ZonedDateTime, silently: Boolean) {
        val text = context.resources.getQuantityString(R.plurals.evening_open, openCount, openCount)
        val notification = builder(EVENING_CHANNEL, R.string.evening_channel, now)
            .setContentTitle(text)
            .setOnlyAlertOnce(silently)
            .apply { extras.putInt(EXTRA_COUNT, openCount) }
            .build()
        post(EVENING_TAG, 0, notification)
    }

    // Lint does not know that areNotificationsEnabled() covers the permission.
    @SuppressLint("MissingPermission")
    private fun post(tag: String, id: Int, notification: Notification) {
        if (manager.areNotificationsEnabled()) manager.notify(tag, id, notification)
    }

    private fun builder(channel: String, channelName: Int, now: ZonedDateTime): Notification.Builder {
        // Again each time, so that the name follows the language.
        manager.createNotificationChannel(
            NotificationChannel(channel, context.getString(channelName), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
        return Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(openTodayIntent(context))
            .setAutoCancel(true)
            // What was open yesterday is no longer of use.
            .setTimeoutAfter(Duration.between(now, midnight).toMillis())
    }

    /** Works on the lock screen as well, without unlocking. */
    private fun checkOff(habitId: Long, day: LocalDate): Notification.Action {
        val check = PendingIntent.getBroadcast(
            context,
            // Tells the intents of two habits apart, which extras alone do not.
            habitId.toInt(),
            CheckReceiver.intent(context).putCheck(habitId, day, checked = true),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val icon = Icon.createWithResource(context, R.drawable.ic_habit_check)
        return Notification.Action.Builder(icon, context.getString(R.string.check_off), check).build()
    }
}

/** Opens the app on the today screen. */
fun openTodayIntent(context: Context): PendingIntent = PendingIntent.getActivity(
    context,
    0,
    Intent(context, MainActivity::class.java)
        .setAction(ACTION_OPEN_TODAY)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
)

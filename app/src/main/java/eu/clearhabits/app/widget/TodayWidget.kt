package eu.clearhabits.app.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import eu.clearhabits.app.reminders.AlarmSetter
import eu.clearhabits.app.reminders.refreshAll
import java.time.Duration
import java.time.Instant

/** The widget with the habits of today. What it shows comes from [Widgets]. */
class TodayWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = refreshAll(context)

    /** The last one is gone, and with it the need for the alarm. */
    override fun onDisabled(context: Context) = refreshAll(context)
}

/** A new day has begun. */
class NewDayReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = refreshAll(context)
}

class AndroidWidgetHost(private val context: Context) : WidgetHost {
    /** Null on devices that have no widgets. */
    private val manager: AppWidgetManager? = context.getSystemService(AppWidgetManager::class.java)

    override fun widgetIds(): Set<Int> =
        manager?.getAppWidgetIds(ComponentName(context, TodayWidget::class.java))?.toSet().orEmpty()

    override fun show(widgetId: Int, content: WidgetContent) {
        try {
            manager?.updateAppWidget(widgetId, widgetViews(context, widgetId, content))
        } catch (e: RuntimeException) {
            // As when the system is gone or refuses the size: a check must not fail over a widget.
            Log.w("clearhabits", "The widget was not updated", e)
        }
    }
}

/**
 * Up to ten minutes late, as exact alarms need a permission of their own. It does not wake the device:
 * nobody sees the widget before the device wakes up, and then the alarm comes at once.
 */
class NewDayAlarm(private val context: Context) : AlarmSetter {
    private val manager = context.getSystemService(AlarmManager::class.java)

    override fun set(at: Instant?) {
        val newDay = PendingIntent.getBroadcast(
            context,
            0,
            Intent(context, NewDayReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (at == null) manager.cancel(newDay)
        else manager.setWindow(AlarmManager.RTC, at.toEpochMilli(), WINDOW.toMillis(), newDay)
    }

    private companion object {
        val WINDOW: Duration = Duration.ofMinutes(10)
    }
}

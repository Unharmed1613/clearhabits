package eu.clearhabits.app.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.widget.RemoteViewsCompat
import eu.clearhabits.app.R
import eu.clearhabits.app.reminders.CheckReceiver
import eu.clearhabits.app.reminders.CheckReceiver.Companion.putCheck
import eu.clearhabits.app.reminders.openTodayIntent
import eu.clearhabits.app.ui.dateFormat
import eu.clearhabits.app.ui.habitColor
import eu.clearhabits.app.ui.habitSymbol
import eu.clearhabits.app.ui.locale
import eu.clearhabits.app.ui.theme.ClearColors
import eu.clearhabits.app.ui.theme.DarkColors
import eu.clearhabits.app.ui.theme.LightColors
import java.time.LocalDate

/** A header that opens the app, and below it the rows or the message in their place. */
fun widgetViews(context: Context, widgetId: Int, content: WidgetContent): RemoteViews {
    val views = RemoteViews(context.packageName, R.layout.widget_today)
    val paint = Paint(context, views)
    val res = context.resources
    paint.image(android.R.id.background) { raised }
    views.setTextViewText(R.id.widget_day, dateFormat(res.locale, "EEEMMMd").format(content.day))
    views.setTextViewText(
        R.id.widget_open,
        when {
            content.rows.isEmpty() -> ""
            content.openCount == 0 -> res.getString(R.string.widget_all_done)
            else -> res.getQuantityString(R.plurals.widget_open, content.openCount, content.openCount)
        },
    )
    paint.text(R.id.widget_day) { heading }
    paint.text(R.id.widget_open) { mark }
    val open = openTodayIntent(context)
    views.setOnClickPendingIntent(R.id.widget_header, open)

    val message = content.message?.let {
        res.getString(
            when (it) {
                WidgetMessage.NO_HABITS -> R.string.widget_no_habits
                WidgetMessage.NOTHING_DUE -> R.string.nothing_due
            },
        )
    }
    views.setTextViewText(R.id.widget_message, message.orEmpty())
    paint.text(R.id.widget_message) { body }
    views.setOnClickPendingIntent(R.id.widget_message, open)
    views.setViewVisibility(R.id.widget_message, if (message == null) View.GONE else View.VISIBLE)
    views.setViewVisibility(R.id.widget_list, if (message == null) View.VISIBLE else View.GONE)

    val items = RemoteViewsCompat.RemoteCollectionItems.Builder().setHasStableIds(true).setViewTypeCount(2)
    for (row in content.rows) items.addItem(row.habitId, widgetRowViews(context, row, content.day))
    RemoteViewsCompat.setRemoteAdapter(context, views, widgetId, R.id.widget_list, items.build())
    views.setPendingIntentTemplate(R.id.widget_list, checkTemplate(context))
    return views
}

/** Each row adds which habit it is about, so it must be mutable. It names the receiver, so it can go nowhere else. */
private fun checkTemplate(context: Context): PendingIntent {
    val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
    // The requests of the reminders are the ids of habits, which start at 1.
    return PendingIntent.getBroadcast(context, 0, CheckReceiver.intent(context), PendingIntent.FLAG_UPDATE_CURRENT or mutable)
}

/** One habit; a tap anywhere on it checks it off on [day] or takes that back. */
internal fun widgetRowViews(context: Context, row: WidgetRow, day: LocalDate): RemoteViews {
    val views = RemoteViews(context.packageName, if (row.open) R.layout.widget_row_open else R.layout.widget_row_done)
    val paint = Paint(context, views)
    val res = context.resources
    val color = habitColor(row.colorKey)
    views.setTextViewText(R.id.widget_name, row.name)
    views.setTextViewText(R.id.widget_progress, row.week?.let { res.getString(R.string.progress, it.done, it.times) }.orEmpty())
    views.setViewVisibility(R.id.widget_progress, if (row.week == null) View.GONE else View.VISIBLE)
    views.setImageViewResource(R.id.widget_symbol, habitSymbol(row.symbolKey).icon)
    views.setViewVisibility(R.id.widget_ring, if (row.checked) View.GONE else View.VISIBLE)
    views.setViewVisibility(R.id.widget_tick, if (row.checked) View.VISIBLE else View.GONE)
    paint.text(R.id.widget_progress) { body }
    if (row.open) {
        paint.image(R.id.widget_row_ground) { soft }
        paint.text(R.id.widget_name) { heading }
        paint.image(R.id.widget_symbol, color.light, color.dark)
        paint.image(R.id.widget_ring, color.light, color.dark)
    } else {
        paint.text(R.id.widget_name) { body }
        for (image in listOf(R.id.widget_symbol, R.id.widget_ring, R.id.widget_tick)) paint.image(image) { line }
    }
    views.setContentDescription(
        R.id.widget_row,
        listOfNotNull(
            row.name,
            res.getString(if (row.checked) R.string.checked else R.string.not_checked),
            row.week?.let { res.getString(R.string.week_progress, it.done, it.times) },
        ).joinToString(", "),
    )
    views.setOnClickFillInIntent(R.id.widget_row, Intent().putCheck(row.habitId, day, !row.checked))
    return views
}

/**
 * Colours for light and dark. From Android 12 on, the launcher switches between them; before, all of them
 * are those of the moment, so that text and ground always go together.
 */
private class Paint(context: Context, private val views: RemoteViews) {
    private val isDark =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES

    fun text(id: Int, color: ClearColors.() -> Color) = set(id, "setTextColor", LightColors.color(), DarkColors.color())

    fun image(id: Int, color: ClearColors.() -> Color) = image(id, LightColors.color(), DarkColors.color())

    fun image(id: Int, light: Color, dark: Color) = set(id, "setColorFilter", light, dark)

    private fun set(id: Int, method: String, light: Color, dark: Color) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) views.setColorInt(id, method, light.toArgb(), dark.toArgb())
        else views.setInt(id, method, (if (isDark) dark else light).toArgb())
    }
}

package eu.clearhabits.app.ui

import android.app.LocaleManager
import android.content.Context
import android.content.res.Resources
import android.os.Build
import androidx.core.text.util.LocalePreferences
import androidx.core.text.util.LocalePreferences.FirstDayOfWeek
import java.time.DayOfWeek

/**
 * The first day of the week as the system's language and region have it, not the language chosen
 * for this app.
 */
fun deviceWeekStart(context: Context): DayOfWeek {
    val locales = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.getSystemService(LocaleManager::class.java).systemLocales
    } else {
        Resources.getSystem().configuration.locales
    }
    if (locales.isEmpty) return DayOfWeek.MONDAY
    return weekStartOf(LocalePreferences.getFirstDayOfWeek(locales[0]))
}

internal fun weekStartOf(day: String): DayOfWeek = when (day) {
    FirstDayOfWeek.TUESDAY -> DayOfWeek.TUESDAY
    FirstDayOfWeek.WEDNESDAY -> DayOfWeek.WEDNESDAY
    FirstDayOfWeek.THURSDAY -> DayOfWeek.THURSDAY
    FirstDayOfWeek.FRIDAY -> DayOfWeek.FRIDAY
    FirstDayOfWeek.SATURDAY -> DayOfWeek.SATURDAY
    FirstDayOfWeek.SUNDAY -> DayOfWeek.SUNDAY
    else -> DayOfWeek.MONDAY
}

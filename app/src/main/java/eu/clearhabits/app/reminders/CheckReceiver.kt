package eu.clearhabits.app.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import eu.clearhabits.app.data.HabitRepository
import java.time.DateTimeException
import java.time.LocalDate

private const val EXTRA_HABIT = "eu.clearhabits.app.HABIT"
private const val EXTRA_DAY = "eu.clearhabits.app.DAY"
private const val EXTRA_CHECKED = "eu.clearhabits.app.CHECKED"

/** What a tap outside of the app asks for. [day] is the one that was shown when it was tapped. */
data class Check(val habitId: Long, val day: LocalDate, val checked: Boolean)

/** Checks habits off for the reminder and the widget. Not exported, so only the app's own intents come here. */
class CheckReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val check = checkFrom(intent)
        // Also when nothing changes: what was tapped may show a habit that is long gone.
        refreshAll(context) { check?.let { repository.record(it) } }
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, CheckReceiver::class.java)

        /** The state to bring about, not a change of state, so that a second tap does no harm. */
        fun Intent.putCheck(habitId: Long, day: LocalDate, checked: Boolean): Intent =
            putExtra(EXTRA_HABIT, habitId).putExtra(EXTRA_DAY, day.toString()).putExtra(EXTRA_CHECKED, checked)
    }
}

/** Null when something is missing or not a day. */
internal fun checkFrom(intent: Intent): Check? {
    if (!intent.hasExtra(EXTRA_HABIT) || !intent.hasExtra(EXTRA_CHECKED)) return null
    val day = try {
        LocalDate.parse(intent.getStringExtra(EXTRA_DAY) ?: return null)
    } catch (_: DateTimeException) {
        return null
    }
    return Check(intent.getLongExtra(EXTRA_HABIT, 0), day, intent.getBooleanExtra(EXTRA_CHECKED, false))
}

/** Nothing happens to a habit that is gone or archived. */
internal suspend fun HabitRepository.record(check: Check) {
    val habit = history(check.habitId)?.habit ?: return
    if (habit.archivedOn == null) setChecked(check.habitId, check.day, check.checked)
}

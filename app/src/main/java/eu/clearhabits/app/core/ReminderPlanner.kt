package eu.clearhabits.app.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** The slot of the evening notice; the ids of habits start at 1. */
const val EVENING_SLOT = 0L

/**
 * A time of day at which something is to be reported. [handledOn] is the last day on which it was
 * dealt with, [open] whether there is something to report now.
 */
data class ReminderSlot(val id: Long, val time: LocalTime, val handledOn: LocalDate?, val open: Boolean)

/** What to show now, what is dealt with for today, and when to look again. */
data class ReminderPlan(val show: Set<Long>, val handled: Set<Long>, val nextAt: LocalDateTime?)

/**
 * A time that has passed is dealt with even when nothing is open, so that taking a check back
 * later brings no late reminder.
 */
fun planReminders(slots: List<ReminderSlot>, now: LocalDateTime): ReminderPlan {
    val today = now.toLocalDate()
    val (doneToday, pending) = slots.partition { it.handledOn == today }
    val (passed, coming) = pending.partition { it.time <= now.toLocalTime() }
    val next = coming.map { today.atTime(it.time) } +
        (doneToday + passed).map { today.plusDays(1).atTime(it.time) }
    return ReminderPlan(
        show = passed.filter { it.open }.map { it.id }.toSet(),
        handled = passed.map { it.id }.toSet(),
        nextAt = next.minOrNull(),
    )
}

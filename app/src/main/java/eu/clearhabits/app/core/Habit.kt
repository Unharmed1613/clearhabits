package eu.clearhabits.app.core

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/** How a habit is recorded. */
enum class HabitKind { CHECK_OFF }

data class Habit(
    val id: Long = 0,
    val kind: HabitKind = HabitKind.CHECK_OFF,
    val name: String,
    val colorKey: String,
    val symbolKey: String,
    val reminderTime: LocalTime? = null,
    val createdAt: Instant,
    /** The day it was ended, if it was; its streak stands still from then on. */
    val archivedOn: LocalDate? = null,
)

/** The last day that counts: today, or the day the habit was archived if that is earlier. */
fun Habit.lastDay(today: LocalDate): LocalDate = archivedOn?.let { minOf(it, today) } ?: today

/** goals: sorted by validFrom, never empty. entries: value per day, checked = 1. */
data class HabitHistory(
    val habit: Habit,
    val goals: List<DatedGoal>,
    val entries: Map<LocalDate, Double>,
)

fun HabitHistory.isChecked(day: LocalDate): Boolean = (entries[day] ?: 0.0) >= 1.0

/** On how many days from [from] to [to] the habit was checked off. */
internal fun HabitHistory.checkedDays(from: LocalDate, to: LocalDate): Int =
    generateSequence(from) { it.plusDays(1) }.takeWhile { it <= to }.count(::isChecked)

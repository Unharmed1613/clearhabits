package eu.clearhabits.app.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation
import eu.clearhabits.app.core.DatedGoal
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.HabitKind
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

// Days and times are stored as ISO text without a zone: 2026-12-22 and 08:00.

@Entity(tableName = "habits")
data class HabitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long,
    val kind: String,
    val name: String,
    val color: String,
    val symbol: String,
    val reminderTime: String?,
    /** The last day whose reminder has been dealt with, shown or not. */
    val remindedOn: String?,
    /** Milliseconds, UTC. */
    val createdAt: Long,
    /** The last day of a habit that was ended. */
    val archivedOn: String?,
    /** Smaller comes first. Before version 1.2 all had 0, so then the creation decides. */
    @ColumnInfo(defaultValue = "0") val position: Int,
)

@Entity(
    tableName = "goals",
    primaryKeys = ["habitId", "validFrom"],
    foreignKeys = [
        ForeignKey(HabitEntity::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class GoalEntity(val habitId: Long, val validFrom: String, val goal: String)

@Entity(
    tableName = "entries",
    primaryKeys = ["habitId", "day"],
    foreignKeys = [
        ForeignKey(HabitEntity::class, ["id"], ["habitId"], onDelete = ForeignKey.CASCADE),
    ],
)
data class EntryEntity(val habitId: Long, val day: String, val value: Double)

data class HabitRows(
    @Embedded val habit: HabitEntity,
    @Relation(parentColumn = "id", entityColumn = "habitId") val goals: List<GoalEntity>,
    @Relation(parentColumn = "id", entityColumn = "habitId") val entries: List<EntryEntity>,
)

internal fun HabitRows.toHistory() = HabitHistory(
    habit = habit.toHabit(),
    goals = goals.map { DatedGoal(LocalDate.parse(it.validFrom), goalFromText(it.goal)) }
        .sortedBy { it.validFrom },
    entries = entries.associate { LocalDate.parse(it.day) to it.value },
)

private fun HabitEntity.toHabit() = Habit(
    id = id,
    kind = kindFromText(kind),
    name = name,
    colorKey = color,
    symbolKey = symbol,
    reminderTime = reminderTime?.let(LocalTime::parse),
    createdAt = Instant.ofEpochMilli(createdAt),
    archivedOn = archivedOn?.let(LocalDate::parse),
)

internal fun Habit.toEntity(remindedOn: LocalDate?, position: Int) = HabitEntity(
    id = id,
    kind = kind.toText(),
    name = name,
    color = colorKey,
    symbol = symbolKey,
    reminderTime = reminderTime?.toString(),
    remindedOn = remindedOn?.toString(),
    createdAt = createdAt.toEpochMilli(),
    archivedOn = archivedOn?.toString(),
    position = position,
)

private const val CHECK_OFF = "check_off"

internal fun HabitKind.toText(): String = when (this) {
    HabitKind.CHECK_OFF -> CHECK_OFF
}

internal fun kindFromText(text: String): HabitKind = when (text) {
    CHECK_OFF -> HabitKind.CHECK_OFF
    else -> throw IllegalArgumentException("Unknown kind: $text")
}

private const val DAILY = "daily"
private const val WEEKDAYS = "weekdays:"
private const val WEEKLY = "weekly:"

/** Weekdays by their ISO numbers, Monday = 1. */
fun Goal.toText(): String = when (this) {
    Goal.Daily -> DAILY
    is Goal.Weekdays -> WEEKDAYS + days.sorted().joinToString(",") { it.value.toString() }
    is Goal.Weekly -> WEEKLY + times
}

fun goalFromText(text: String): Goal = when {
    text == DAILY -> Goal.Daily
    text.startsWith(WEEKDAYS) ->
        Goal.Weekdays(text.removePrefix(WEEKDAYS).split(",").map { DayOfWeek.of(it.toInt()) }.toSet())
    text.startsWith(WEEKLY) -> Goal.Weekly(text.removePrefix(WEEKLY).toInt())
    else -> throw IllegalArgumentException("Unknown goal: $text")
}

package eu.clearhabits.app.core

import java.time.Instant
import java.time.LocalDate

/** Day [day] of December 2026; 0 is 30 November. The 21st is a Monday. */
fun december(day: Int): LocalDate = LocalDate.of(2026, 11, 30).plusDays(day.toLong())

fun habit(id: Long = 1) =
    Habit(id = id, name = "Run", colorKey = "blue", symbolKey = "run", createdAt = Instant.EPOCH)

fun history(vararg goals: Pair<Int, Goal>, checked: List<Int> = emptyList()) = HabitHistory(
    habit(),
    goals.map { (from, goal) -> DatedGoal(december(from), goal) },
    checked.associate { december(it) to 1.0 },
)

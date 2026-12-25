package eu.clearhabits.app.data

import androidx.room.withTransaction
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.goalOn
import eu.clearhabits.app.core.reordered
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/** What [HabitRepository.delete] took away, for [HabitRepository.putBack]. */
class DeletedHabit internal constructor(internal val rows: HabitRows)

/** The only way to the stored habits. [onChanged] is called after every change people make. */
class HabitRepository(
    private val db: HabitsDb,
    private val clock: () -> ZonedDateTime,
    private val onChanged: suspend () -> Unit,
) {
    private val dao = db.habits()

    /** In the order people gave them; new ones come last. */
    val histories: Flow<List<HabitHistory>> =
        dao.all().map { rows -> rows.map { it.toHistory() } }.flowOn(Dispatchers.Default)

    suspend fun history(id: Long): HabitHistory? = dao.rows(id)?.toHistory()

    /** [goal] is valid from today on. */
    suspend fun add(habit: Habit, goal: Goal): Long {
        var id = 0L
        change {
            val now = clock()
            id = dao.insert(habit.copy(id = 0).toEntity(handledOn(habit.reminderTime, now), dao.nextPosition()))
            dao.insert(GoalEntity(id, now.toLocalDate().toString(), goal.toText()))
            true
        }
        return id
    }

    /** Keeps the time of creation and whether it is archived. A new [goal] is valid from today on. */
    suspend fun update(habit: Habit, goal: Goal) = change {
        val rows = dao.rows(habit.id) ?: return@change false
        val stored = rows.toHistory()
        val now = clock()
        val today = now.toLocalDate()
        val newGoal = goal != stored.goals.goalOn(today)
        val remindedOn =
            if (newGoal || habit.reminderTime != stored.habit.reminderTime) handledOn(habit.reminderTime, now)
            else rows.habit.remindedOn?.let(LocalDate::parse)
        val kept = stored.habit.run { habit.copy(createdAt = createdAt, archivedOn = archivedOn) }
        dao.update(kept.toEntity(remindedOn, rows.habit.position))
        if (newGoal) {
            dao.deleteGoalsFrom(habit.id, today.toString())
            // Back to the goal from before today is as if it had never changed.
            if (stored.goals.lastOrNull { it.validFrom < today }?.goal != goal) {
                dao.insert(GoalEntity(habit.id, today.toString(), goal.toText()))
            }
        }
        true
    }

    /** Null when it was gone already. */
    suspend fun delete(id: Long): DeletedHabit? {
        var deleted: DeletedHabit? = null
        change {
            deleted = dao.rows(id)?.let(::DeletedHabit)
            dao.delete(id) > 0
        }
        return deleted
    }

    /** Takes [delete] back: everything is as it was, the id too. Once is enough. */
    suspend fun putBack(deleted: DeletedHabit) = change {
        val (habit, goals, entries) = deleted.rows
        if (dao.exists(habit.id)) return@change false
        dao.insert(habit)
        dao.insertGoals(goals)
        dao.insertEntries(entries)
        true
    }

    /** Ends the habit today; nothing happens when it is gone or already archived. */
    suspend fun archive(id: Long) = change { dao.archive(id, clock().toLocalDate().toString()) > 0 }

    /** Takes [archive] back. The days in between count as missed. */
    suspend fun restore(id: Long) = change {
        val habit = dao.rows(id)?.toHistory()?.habit
        if (habit?.archivedOn == null) return@change false
        dao.restore(id, handledOn(habit.reminderTime, clock())?.toString())
        true
    }

    suspend fun setChecked(id: Long, day: LocalDate, checked: Boolean) = change {
        when {
            !dao.exists(id) -> false
            checked -> {
                dao.put(EntryEntity(id, day.toString(), 1.0))
                true
            }
            else -> {
                dao.deleteEntry(id, day.toString())
                true
            }
        }
    }

    /** Puts the habits with [ids] in this order, among the places they have now. */
    suspend fun reorder(ids: List<Long>) = change {
        val before = dao.ids()
        val after = reordered(before, ids)
        if (after == before) return@change false
        after.forEachIndexed { position, id -> dao.setPosition(id, position) }
        true
    }

    /** Puts [histories] in the place of everything stored, or leaves it all when that fails. */
    suspend fun replaceAll(histories: List<HabitHistory>) = change {
        val now = clock()
        dao.deleteAll()
        histories.forEachIndexed { position, (habit, goals, entries) ->
            val id = dao.insert(habit.copy(id = 0).toEntity(handledOn(habit.reminderTime, now), position))
            dao.insertGoals(goals.map { GoalEntity(id, it.validFrom.toString(), it.goal.toText()) })
            dao.insertEntries(entries.map { (day, value) -> EntryEntity(id, day.toString(), value) })
        }
        true
    }

    /** For each habit the last day whose reminder has been dealt with. */
    suspend fun remindedOn(): Map<Long, LocalDate?> =
        dao.reminded().associate { it.id to it.remindedOn?.let(LocalDate::parse) }

    /** Not a change to report: planning the reminders calls it. */
    suspend fun markReminded(ids: Set<Long>, day: LocalDate) = dao.markReminded(ids, day.toString())

    /**
     * Runs [block] in one transaction; it returns whether it changed anything. Once begun, the
     * change is finished and reported even when the screen that asked for it has gone.
     */
    private suspend fun change(block: suspend () -> Boolean) = withContext(NonCancellable) {
        if (db.withTransaction { block() }) onChanged()
    }
}

/** A time of day that has already passed counts as dealt with, so that nothing comes at once. */
internal fun handledOn(time: LocalTime?, now: ZonedDateTime): LocalDate? =
    now.toLocalDate().takeIf { time != null && time <= now.toLocalTime() }

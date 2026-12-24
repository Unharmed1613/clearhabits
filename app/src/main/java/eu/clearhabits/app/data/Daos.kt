package eu.clearhabits.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

data class RemindedRow(val id: Long, val remindedOn: String?)

@Dao
interface HabitDao {
    @Transaction
    @Query("SELECT * FROM habits ORDER BY position, createdAt, id")
    fun all(): Flow<List<HabitRows>>

    /** In the order of [all]. */
    @Query("SELECT id FROM habits ORDER BY position, createdAt, id")
    suspend fun ids(): List<Long>

    /** The place behind all others. */
    @Query("SELECT COALESCE(MAX(position) + 1, 0) FROM habits")
    suspend fun nextPosition(): Int

    @Query("UPDATE habits SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    @Transaction
    @Query("SELECT * FROM habits WHERE id = :id")
    suspend fun rows(id: Long): HabitRows?

    @Query("SELECT EXISTS(SELECT 1 FROM habits WHERE id = :id)")
    suspend fun exists(id: Long): Boolean

    @Insert
    suspend fun insert(habit: HabitEntity): Long

    @Update
    suspend fun update(habit: HabitEntity)

    /** Returns how many habits were deleted. */
    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun delete(id: Long): Int

    /** Returns how many habits were archived; one that already is stays as it is. */
    @Query("UPDATE habits SET archivedOn = :day WHERE id = :id AND archivedOn IS NULL")
    suspend fun archive(id: Long, day: String): Int

    @Query("UPDATE habits SET archivedOn = NULL, remindedOn = :remindedOn WHERE id = :id")
    suspend fun restore(id: Long, remindedOn: String?)

    @Query("DELETE FROM habits")
    suspend fun deleteAll()

    @Query("SELECT id, remindedOn FROM habits")
    suspend fun reminded(): List<RemindedRow>

    @Query("UPDATE habits SET remindedOn = :day WHERE id IN (:ids)")
    suspend fun markReminded(ids: Set<Long>, day: String)

    @Insert
    suspend fun insert(goal: GoalEntity)

    @Insert
    suspend fun insertGoals(goals: List<GoalEntity>)

    @Insert
    suspend fun insertEntries(entries: List<EntryEntity>)

    @Query("DELETE FROM goals WHERE habitId = :habitId AND validFrom >= :day")
    suspend fun deleteGoalsFrom(habitId: Long, day: String)

    @Upsert
    suspend fun put(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE habitId = :habitId AND day = :day")
    suspend fun deleteEntry(habitId: Long, day: String)
}

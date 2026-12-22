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
    @Query("SELECT * FROM habits ORDER BY createdAt, id")
    fun all(): Flow<List<HabitRows>>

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

    @Query("SELECT id, remindedOn FROM habits")
    suspend fun reminded(): List<RemindedRow>

    @Query("UPDATE habits SET remindedOn = :day WHERE id IN (:ids)")
    suspend fun markReminded(ids: Set<Long>, day: String)

    @Insert
    suspend fun insert(goal: GoalEntity)

    @Query("DELETE FROM goals WHERE habitId = :habitId AND validFrom >= :day")
    suspend fun deleteGoalsFrom(habitId: Long, day: String)

    @Upsert
    suspend fun put(entry: EntryEntity)

    @Query("DELETE FROM entries WHERE habitId = :habitId AND day = :day")
    suspend fun deleteEntry(habitId: Long, day: String)
}

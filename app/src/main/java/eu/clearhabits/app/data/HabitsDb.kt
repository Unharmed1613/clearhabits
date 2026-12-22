package eu.clearhabits.app.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(entities = [HabitEntity::class, GoalEntity::class, EntryEntity::class], version = 1)
abstract class HabitsDb : RoomDatabase() {
    abstract fun habits(): HabitDao
}

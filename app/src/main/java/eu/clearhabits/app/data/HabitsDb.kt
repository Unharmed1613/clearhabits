package eu.clearhabits.app.data

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [HabitEntity::class, GoalEntity::class, EntryEntity::class],
    version = 3,
    autoMigrations = [AutoMigration(1, 2), AutoMigration(2, 3)],
)
abstract class HabitsDb : RoomDatabase() {
    abstract fun habits(): HabitDao
}

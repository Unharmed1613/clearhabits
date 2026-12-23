package eu.clearhabits.app.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** On a database file of its own. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), HabitsDb::class.java)

    private fun SupportSQLiteDatabase.rows(table: String, columns: String): List<List<String?>> =
        query("SELECT $columns FROM $table ORDER BY 1, 2").use { cursor ->
            List(cursor.count) {
                cursor.moveToNext()
                List(cursor.columnCount) { if (cursor.isNull(it)) null else cursor.getString(it) }
            }
        }

    @Test
    fun version2KeepsEverythingAndHasNothingArchived() {
        val habits = "id, kind, name, color, symbol, reminderTime, remindedOn, createdAt"
        val before = helper.createDatabase(FILE, 1).use { db ->
            db.execSQL("INSERT INTO habits ($habits) VALUES (7, 'check_off', 'Run', 'teal', 'run', '08:00', '2026-12-22', 5)")
            db.execSQL("INSERT INTO goals VALUES (7, '2026-12-10', 'daily'), (7, '2026-12-16', 'weekly:3')")
            db.execSQL("INSERT INTO entries VALUES (7, '2026-12-10', 1), (7, '2026-12-11', 1), (7, '2026-12-17', 1)")
            listOf(db.rows("habits", habits), db.rows("goals", "*"), db.rows("entries", "*"))
        }

        helper.runMigrationsAndValidate(FILE, 2, true).use { db ->
            assertEquals(before, listOf(db.rows("habits", habits), db.rows("goals", "*"), db.rows("entries", "*")))
            assertEquals(listOf(1, 2, 3), before.map { it.size })
            assertEquals(listOf(listOf("7", null)), db.rows("habits", "id, archivedOn"))
        }
    }

    private companion object {
        const val FILE = "migration-test.db"
    }
}

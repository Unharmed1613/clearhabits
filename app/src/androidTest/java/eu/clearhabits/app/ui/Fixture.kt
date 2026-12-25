package eu.clearhabits.app.ui

import android.content.Context
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.data.HabitRepository
import eu.clearhabits.app.data.HabitsDb
import eu.clearhabits.app.data.Settings
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking

/** Storage of its own for one test, with a clock that stands still at noon on 22 December 2026. */
class Fixture : AutoCloseable {
    val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    var now: ZonedDateTime = at("2026-12-22T12:00")
    val today: LocalDate = LocalDate.of(2026, 12, 22)

    private val scope = CoroutineScope(Dispatchers.IO + Job())
    private val file = File(context.cacheDir, "test-${UUID.randomUUID()}.preferences_pb")
    private val db = Room.inMemoryDatabaseBuilder(context, HabitsDb::class.java).build()
    val settings = Settings(PreferenceDataStoreFactory.create(scope = scope) { file }) { now }
    var onChanged: suspend () -> Unit = {}
    val repository = HabitRepository(db, { now }, onChanged = { onChanged() })

    override fun close() {
        // Transactions run one after the other, so this one waits for what a tap has just begun to
        // store. On a closed database that would fail, and the next test would get the blame.
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        runBlocking { db.withTransaction {} }
        db.close()
        scope.cancel()
        file.delete()
    }

    fun at(text: String): ZonedDateTime = ZonedDateTime.of(LocalDateTime.parse(text), ZoneId.of("Europe/Berlin"))

    /** Created [daysAgo] days ago, so that the goal has been valid since then. */
    suspend fun add(name: String, goal: Goal = Goal.Daily, reminder: LocalTime? = null, daysAgo: Long = 10): Long {
        val present = now
        now = present.minusDays(daysAgo)
        val habit = habit(name).copy(reminderTime = reminder, createdAt = now.toInstant())
        return repository.add(habit, goal).also { now = present }
    }

    fun text(id: Int, vararg args: Any): String = context.getString(id, *args)

    companion object {
        fun habit(name: String) =
            Habit(name = name, colorKey = "teal", symbolKey = "run", createdAt = Instant.ofEpochMilli(1))
    }
}

/** The circle that checks a habit off. */
fun circle(name: String): SemanticsMatcher = isToggleable() and hasContentDescription(name)

/** One day of a habit's history. */
fun dayCell(name: String, day: LocalDate): SemanticsMatcher {
    val resources = InstrumentationRegistry.getInstrumentation().targetContext.resources
    return hasContentDescription("$name, ${dayText(resources, day)}")
}

fun ComposeTestRule.waitFor(matcher: SemanticsMatcher, there: Boolean = true) = waitUntil(20_000) {
    onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() == there
}

fun ComposeTestRule.waitFor(text: String) = waitFor(hasText(text, substring = true))

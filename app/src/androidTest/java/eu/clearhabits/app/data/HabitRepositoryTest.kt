package eu.clearhabits.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.core.DatedGoal
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HabitRepositoryTest {
    private var now = at("2026-12-22T12:00")
    private var changes = 0
    private lateinit var db: HabitsDb
    private lateinit var repository: HabitRepository

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(context, HabitsDb::class.java).build()
        repository = HabitRepository(db, { now }, onChanged = { changes++ })
    }

    @After
    fun tearDown() = db.close()

    private fun at(text: String) = ZonedDateTime.of(LocalDateTime.parse(text), ZoneId.of("Europe/Berlin"))

    private fun december(day: Int) = LocalDate.of(2026, 12, day)

    private fun habit(name: String = "Run", reminder: String? = null) = Habit(
        name = name,
        colorKey = "teal",
        symbolKey = "run",
        reminderTime = reminder?.let(LocalTime::parse),
        createdAt = Instant.parse("2026-12-22T11:00:00Z"),
    )

    private suspend fun goals(id: Long) = repository.history(id)!!.goals

    private suspend fun change(id: Long, goal: Goal? = null, edit: Habit.() -> Habit = { this }) {
        val history = repository.history(id)!!
        repository.update(history.habit.edit(), goal ?: history.goals.last().goal)
    }

    @Test
    fun aNewHabitHasOneGoalFromToday() = runBlocking {
        val id = repository.add(habit(reminder = "08:00"), Goal.Weekly(3))

        val history = repository.history(id)!!
        assertEquals(habit(reminder = "08:00").copy(id = id), history.habit)
        assertEquals(listOf(DatedGoal(december(22), Goal.Weekly(3))), history.goals)
        assertEquals(emptyMap<LocalDate, Double>(), history.entries)
    }

    @Test
    fun aChangedGoalLeavesThePastAlone() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)
        now = at("2026-12-23T12:00")

        change(id, Goal.Weekly(3))

        assertEquals(
            listOf(DatedGoal(december(22), Goal.Daily), DatedGoal(december(23), Goal.Weekly(3))),
            goals(id),
        )
    }

    @Test
    fun aDayHasOneGoalAndGoingBackIsAsIfNeverChanged() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)
        now = at("2026-12-23T12:00")

        change(id, Goal.Weekly(3))
        change(id, Goal.Weekly(5))
        assertEquals(
            listOf(DatedGoal(december(22), Goal.Daily), DatedGoal(december(23), Goal.Weekly(5))),
            goals(id),
        )

        change(id, Goal.Daily)
        assertEquals(listOf(DatedGoal(december(22), Goal.Daily)), goals(id))
    }

    @Test
    fun withTheClockSetBackAChangeReplacesLaterGoals() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)
        now = at("2026-12-23T12:00")
        change(id, Goal.Weekly(3))
        now = at("2026-12-20T12:00")

        change(id, Goal.Weekly(5))

        assertEquals(listOf(DatedGoal(december(20), Goal.Weekly(5))), goals(id))
    }

    @Test
    fun aNewNameKeepsGoalsAndCreationTime() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)
        now = at("2026-12-23T12:00")

        change(id) { copy(name = "Jog", createdAt = Instant.EPOCH) }

        val history = repository.history(id)!!
        assertEquals(habit("Jog").copy(id = id), history.habit)
        assertEquals(listOf(DatedGoal(december(22), Goal.Daily)), history.goals)
    }

    @Test
    fun checkingOffTwiceGivesOneEntryAndUncheckingNone() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)

        repository.setChecked(id, december(22), true)
        repository.setChecked(id, december(22), true)
        assertEquals(mapOf(december(22) to 1.0), repository.history(id)!!.entries)

        repository.setChecked(id, december(22), false)
        assertEquals(emptyMap<LocalDate, Double>(), repository.history(id)!!.entries)
    }

    @Test
    fun nothingHappensToADeletedHabit() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)
        val gone = repository.history(id)!!.habit
        repository.delete(id)
        changes = 0

        repository.setChecked(id, december(22), true)
        repository.update(gone, Goal.Weekly(2))
        repository.delete(id)

        assertNull(repository.history(id))
        assertEquals(0, changes)
    }

    @Test
    fun deletingTakesGoalsAndEntriesAlong() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)
        repository.setChecked(id, december(22), true)

        repository.delete(id)

        for (table in listOf("habits", "goals", "entries")) {
            db.query("SELECT COUNT(*) FROM $table", null).use {
                it.moveToFirst()
                assertEquals(table, 0, it.getInt(0))
            }
        }
    }

    @Test
    fun aTimeThatHasPassedIsNotRemindedOfToday() = runBlocking {
        val morning = repository.add(habit(reminder = "08:00"), Goal.Daily)
        val evening = repository.add(habit(reminder = "18:00"), Goal.Daily)
        assertEquals(mapOf(morning to december(22), evening to null), repository.remindedOn())

        change(morning) { copy(reminderTime = LocalTime.of(18, 0)) }
        change(evening) { copy(reminderTime = LocalTime.of(8, 0)) }
        assertEquals(mapOf(morning to null, evening to december(22)), repository.remindedOn())
    }

    @Test
    fun aNewGoalDecidesAnewAndANewNameDoesNot() = runBlocking {
        val id = repository.add(habit(reminder = "08:00"), Goal.Daily)
        now = at("2026-12-23T12:00")

        change(id) { copy(name = "Jog") }
        assertEquals(december(22), repository.remindedOn()[id])

        change(id, Goal.Weekly(2))
        assertEquals(december(23), repository.remindedOn()[id])
    }

    @Test
    fun everyChangeIsReportedOnce() = runBlocking {
        val id = repository.add(habit(reminder = "18:00"), Goal.Daily)
        assertEquals(1, changes)
        change(id, Goal.Weekly(2))
        assertEquals(2, changes)
        repository.setChecked(id, december(22), true)
        assertEquals(3, changes)
        repository.markReminded(setOf(id), december(22))
        assertEquals(3, changes)
        assertEquals(december(22), repository.remindedOn()[id])
        repository.delete(id)
        assertEquals(4, changes)
    }

    private suspend fun archivedOn(id: Long) = repository.history(id)!!.habit.archivedOn

    @Test
    fun archivingKeepsGoalsAndEntriesAndTheFirstDay() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)
        repository.setChecked(id, december(22), true)
        changes = 0

        repository.archive(id)
        assertEquals(1, changes)
        now = at("2026-12-23T12:00")
        repository.archive(id)

        assertEquals(december(22), archivedOn(id))
        assertEquals(1, changes)
        assertEquals(listOf(DatedGoal(december(22), Goal.Daily)), goals(id))
        assertEquals(mapOf(december(22) to 1.0), repository.history(id)!!.entries)
    }

    @Test
    fun aChangeKeepsTheHabitArchived() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)
        repository.archive(id)

        change(id) { copy(name = "Jog", archivedOn = null) }

        assertEquals(december(22), archivedOn(id))
    }

    @Test
    fun restoringBringsNoReminderForATimeThatHasPassed() = runBlocking {
        val morning = repository.add(habit(reminder = "08:00"), Goal.Daily)
        val evening = repository.add(habit(reminder = "18:00"), Goal.Daily)
        repository.archive(morning)
        repository.archive(evening)
        repository.markReminded(setOf(morning, evening), december(21))
        changes = 0

        repository.restore(morning)
        repository.restore(evening)
        assertEquals(2, changes)
        repository.restore(evening)

        assertEquals(2, changes)
        assertNull(archivedOn(morning))
        assertEquals(mapOf(morning to december(22), evening to null), repository.remindedOn())
    }

    @Test
    fun aDeletedHabitIsNeitherArchivedNorRestored() = runBlocking {
        val id = repository.add(habit(), Goal.Daily)
        repository.delete(id)
        changes = 0

        repository.archive(id)
        repository.restore(id)

        assertEquals(0, changes)
    }

    @Test
    fun habitsComeInTheOrderOfTheirCreation() = runBlocking {
        val later = repository.add(habit("B").copy(createdAt = Instant.ofEpochMilli(2)), Goal.Daily)
        val first = repository.add(habit("A").copy(createdAt = Instant.ofEpochMilli(1)), Goal.Daily)
        val last = repository.add(habit("C").copy(createdAt = Instant.ofEpochMilli(2)), Goal.Daily)

        assertEquals(listOf(first, later, last), repository.histories.first().map { it.habit.id })
    }
}

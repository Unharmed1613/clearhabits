package eu.clearhabits.app.data

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import eu.clearhabits.app.core.DatedGoal
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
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
import org.junit.Assert.assertTrue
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

    private fun imported(name: String, vararg goals: DatedGoal, reminder: String? = null) = HabitHistory(
        habit(name, reminder).copy(createdAt = Instant.ofEpochMilli(name.first().code.toLong())),
        goals.toList(),
        mapOf(december(20) to 1.0),
    )

    @Test
    fun replacingLeavesOnlyWhatWasImported() = runBlocking {
        repeat(2) { repository.setChecked(repository.add(habit("Old $it"), Goal.Daily), december(22), true) }
        changes = 0
        val new = listOf(
            imported("A", DatedGoal(december(10), Goal.Daily), DatedGoal(december(15), Goal.Weekly(2))),
            imported("B", DatedGoal(december(11), Goal.Weekly(6))).let {
                it.copy(habit = it.habit.copy(archivedOn = december(21)))
            },
            imported("C", DatedGoal(december(12), Goal.Daily), reminder = "08:00"),
        )

        repository.replaceAll(new)

        val stored = repository.histories.first()
        assertEquals(new, stored.map { it.copy(habit = it.habit.copy(id = 0)) })
        assertEquals(1, changes)
        assertEquals(listOf(null, null, december(22)), stored.map { repository.remindedOn()[it.habit.id] })
    }

    @Test
    fun aReplacementThatFailsChangesNothing() = runBlocking {
        repository.add(habit("Old"), Goal.Daily)
        val before = repository.histories.first()
        changes = 0
        val goal = DatedGoal(december(10), Goal.Daily)

        val failure = runCatching { repository.replaceAll(listOf(imported("A", goal), imported("B", goal, goal))) }

        assertTrue(failure.isFailure)
        assertEquals(before, repository.histories.first())
        assertEquals(0, changes)
    }

    private suspend fun names() = repository.histories.first().map { it.habit.name }

    private suspend fun addAll(vararg names: String): List<Long> = names.map { repository.add(habit(it), Goal.Daily) }

    @Test
    fun withoutAnOrderOfTheirOwnHabitsComeByCreation() = runBlocking {
        val (b, a, c) = addAll("B", "A", "C")
        for ((id, created) in listOf(b to 2, a to 1, c to 2)) {
            db.openHelper.writableDatabase.execSQL("UPDATE habits SET position = 0, createdAt = $created WHERE id = $id")
        }

        assertEquals(listOf("A", "B", "C"), names())
        // As after the update from version 1.1.
        addAll("D")
        assertEquals(listOf("A", "B", "C", "D"), names())
    }

    @Test
    fun aNewOrderStaysThroughEveryOtherChange() = runBlocking {
        val (a, b, c) = addAll("A", "B", "C")
        changes = 0

        repository.reorder(listOf(c, a, b))
        assertEquals(listOf("C", "A", "B"), names())
        assertEquals(1, changes)

        addAll("D")
        change(a) { copy(name = "A2") }
        repository.archive(c)
        repository.restore(c)
        assertEquals(listOf("C", "A2", "B", "D"), names())
    }

    @Test
    fun theOrderThatIsAlreadyThereIsNoChange() = runBlocking {
        val ids = addAll("A", "B")
        changes = 0

        repository.reorder(ids)

        assertEquals(0, changes)
    }

    @Test
    fun aDeletedHabitComesBackAsItWas() = runBlocking {
        val (a, b, c) = addAll("A", "B", "C")
        now = at("2026-12-23T12:00")
        change(b, Goal.Weekly(3))
        for (day in 21..23) repository.setChecked(b, december(day), true)
        repository.markReminded(setOf(b), december(23))
        repository.reorder(listOf(c, b, a))
        repository.archive(b)
        val before = repository.histories.first() to repository.remindedOn()
        changes = 0

        val deleted = repository.delete(b)!!
        assertEquals(listOf("C", "A"), names())
        repository.putBack(deleted)

        assertEquals(before, repository.histories.first() to repository.remindedOn())
        assertEquals(2, changes)
        repository.putBack(deleted)
        assertEquals(before.first, repository.histories.first())
        assertEquals(2, changes)
    }

    @Test
    fun deletingWhatIsGoneGivesNothingToPutBack() = runBlocking {
        val (id) = addAll("A")
        repository.delete(id)
        changes = 0

        assertNull(repository.delete(id))
        assertEquals(0, changes)
    }
}

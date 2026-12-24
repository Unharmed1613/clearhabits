package eu.clearhabits.app.data

import eu.clearhabits.app.core.DatedGoal
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
import eu.clearhabits.app.core.december
import java.time.DayOfWeek.FRIDAY
import java.time.DayOfWeek.MONDAY
import java.time.DayOfWeek.WEDNESDAY
import java.time.Instant
import java.time.LocalTime
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportFormatTest {
    private val example = """
        {
          "app": "clearhabits",
          "formatVersion": 1,
          "settings": { "eveningNotice": false, "eveningTime": "20:00" },
          "habits": [
            {
              "name": "Run", "kind": "check_off", "color": "teal", "symbol": "run",
              "reminderTime": "08:00", "createdAt": "2026-12-10T09:00:00Z", "archivedOn": null,
              "goals": [ { "validFrom": "2026-12-10", "goal": "weekdays:1,3,5" } ],
              "entries": { "2026-12-16": 1.0 }
            }
          ]
        }
    """.trimIndent()

    private val run = HabitHistory(
        Habit(
            name = "Run", colorKey = "teal", symbolKey = "run",
            reminderTime = LocalTime.of(8, 0), createdAt = Instant.parse("2026-12-10T09:00:00Z"),
        ),
        listOf(DatedGoal(december(10), Goal.Weekdays(setOf(MONDAY, WEDNESDAY, FRIDAY)))),
        mapOf(december(16) to 1.0),
    )

    /** The example with [old] replaced; fails when there is nothing to replace. */
    private fun with(old: String, new: String): String {
        check(old in example) { old }
        return example.replace(old, new)
    }

    private fun assertNotABackup(text: String) = assertEquals(text, DecodeResult.NotABackup, decodeExport(text))

    @Test
    fun whatIsWrittenIsReadBack() {
        val read = HabitHistory(
            Habit(
                name = "Read “more”\n", colorKey = "red", symbolKey = "read",
                createdAt = Instant.parse("2026-12-01T09:00:00.123Z"), archivedOn = december(20),
            ),
            listOf(DatedGoal(december(1), Goal.Daily), DatedGoal(december(9), Goal.Weekly(3))),
            mapOf(december(2) to 1.0, december(12) to 1.0),
        )
        val histories = listOf(run.copy(habit = run.habit.copy(id = 7)), read.copy(habit = read.habit.copy(id = 9)))

        val file = exportOf(histories, eveningNotice = true, eveningTime = LocalTime.of(21, 15))
        val result = decodeExport(encodeExport(file)) as DecodeResult.Ok

        assertEquals(ExportSettings(eveningNotice = true, eveningTime = "21:15"), result.file.settings)
        assertEquals(listOf(run, read), result.file.toHistories())
    }

    @Test
    fun theDocumentedExampleIsRead() {
        assertEquals(listOf(run), (decodeExport(example) as DecodeResult.Ok).file.toHistories())
    }

    @Test
    fun unknownFieldsAndAByteOrderMarkDoNotMatter() {
        val text = "\uFEFF" + with("\"name\"", "\"note\": [1], \"name\"")
        assertEquals(listOf(run), (decodeExport(text) as DecodeResult.Ok).file.toHistories())
    }

    @Test
    fun optionalFieldsMayBeMissing() {
        val text = with("\"reminderTime\": \"08:00\", ", "").replace(", \"archivedOn\": null", "")
        val expected = run.copy(habit = run.habit.copy(reminderTime = null))
        assertEquals(listOf(expected), (decodeExport(text) as DecodeResult.Ok).file.toHistories())
    }

    @Test
    fun entriesMayBeMissingOrNull() {
        val entries = "\"entries\": { \"2026-12-16\": 1.0 }"
        for (text in listOf(with(entries, "\"entries\": null"), with(",\n      $entries", ""))) {
            val file = (decodeExport(text) as DecodeResult.Ok).file
            assertEquals(listOf(run.copy(entries = emptyMap())), file.toHistories())
        }
    }

    @Test
    fun goalsComeInTheOrderOfTheirDays() {
        val text = with("\"goals\": [", "\"goals\": [ { \"validFrom\": \"2026-12-20\", \"goal\": \"daily\" },")
        val goals = (decodeExport(text) as DecodeResult.Ok).file.toHistories().single().goals
        assertEquals(listOf(december(10), december(20)), goals.map { it.validFrom })
    }

    @Test
    fun aLaterFormatIsToldApartWhateverItHolds() {
        assertEquals(DecodeResult.TooNew, decodeExport("""{ "app": "clearhabits", "formatVersion": 2, "habits": "elsewhere" }"""))
    }

    @Test
    fun theFileNamesTheApp() {
        val text = encodeExport(exportOf(emptyList(), eveningNotice = false, eveningTime = LocalTime.of(20, 0)))
        assertEquals("clearhabits", Json.parseToJsonElement(text).jsonObject["app"]?.jsonPrimitive?.content)
    }

    @Test
    fun aFileOfAnotherAppIsNotABackupWhateverItsVersion() {
        listOf(
            with("\"app\": \"clearhabits\"", "\"app\": \"clearsubs\""),
            with("\"app\": \"clearhabits\",", ""),
            with("\"app\": \"clearhabits\"", "\"app\": null"),
            """{ "app": "clearsubs", "formatVersion": 2 }""",
            """{ "formatVersion": 2 }""",
        ).forEach(::assertNotABackup)
    }

    @Test
    fun anythingElseIsNotABackup() {
        listOf(
            "", "[]", "null", "\uFFFD\uFFFD\u0000JFIF\u0000", example.dropLast(20), "[".repeat(200_000),
            with("\"formatVersion\": 1,", ""),
            with("\"formatVersion\": 1", "\"formatVersion\": 0"),
            with("\"formatVersion\": 1", "\"formatVersion\": \"1\""),
        ).forEach(::assertNotABackup)
    }

    @Test
    fun aWrongValueMakesTheWholeFileInvalid() {
        val goal = "{ \"validFrom\": \"2026-12-10\", \"goal\": \"weekdays:1,3,5\" }"
        listOf(
            "check_off" to "amount",
            "weekdays:1,3,5" to "weekly:9",
            "weekdays:1,3,5" to "weekdays:1,8",
            "weekdays:1,3,5" to "sometimes",
            goal to "",
            goal to "$goal, $goal",
            "\"2026-12-16\"" to "\"2026-02-30\"",
            "\"2026-12-16\"" to "\"1969-12-31\"",
            "\"2026-12-16\"" to "\"2101-01-01\"",
            "\"validFrom\": \"2026-12-10\"" to "\"validFrom\": \"0026-12-10\"",
            "\"archivedOn\": null" to "\"archivedOn\": \"9999-12-31\"",
            "2026-12-10T09:00:00Z" to "+99999-12-10T09:00:00Z",
            "2026-12-10T09:00:00Z" to "yesterday",
            "08:00" to "25:00",
            "20:00" to "25:00",
            "\"Run\"" to "\" \"",
            "1.0" to "0",
            "1.0" to "-1",
            "1.0" to "1e999",
        ).forEach { (old, new) -> assertNotABackup(with(old, new)) }
    }

    @Test
    fun aLookFromALaterVersionIsKept() {
        val file = (decodeExport(with("teal", "gold").replace("\"run\"", "\"swim\"")) as DecodeResult.Ok).file
        assertEquals("gold" to "swim", file.toHistories().single().habit.run { colorKey to symbolKey })
    }
}

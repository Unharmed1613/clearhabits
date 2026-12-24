package eu.clearhabits.app.data

import eu.clearhabits.app.core.DatedGoal
import eu.clearhabits.app.core.Habit
import eu.clearhabits.app.core.HabitHistory
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull

// The format is described in docs/export-format.md. It is a public contract: old files stay readable.

/** Goes up only when an older version of the app would misread the file. */
const val EXPORT_FORMAT_VERSION = 1

/** Tells the file apart from those of other apps, which may count their formats the same way. */
private const val EXPORT_APP = "clearhabits"

@Serializable
data class ExportFile(
    val app: String,
    val formatVersion: Int,
    val settings: ExportSettings,
    val habits: List<ExportHabit>,
)

@Serializable
data class ExportSettings(val eveningNotice: Boolean, val eveningTime: String)

@Serializable
data class ExportHabit(
    val name: String,
    val kind: String,
    val color: String,
    val symbol: String,
    val reminderTime: String? = null,
    val createdAt: String,
    val archivedOn: String? = null,
    val goals: List<ExportGoal>,
    /** Value per day, checked = 1. */
    val entries: Map<String, Double>? = null,
)

/** [goal] as in [eu.clearhabits.app.core.Goal.toText]. */
@Serializable
data class ExportGoal(val validFrom: String, val goal: String)

private val json = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = true
}

fun exportOf(histories: List<HabitHistory>, eveningNotice: Boolean, eveningTime: LocalTime) = ExportFile(
    app = EXPORT_APP,
    formatVersion = EXPORT_FORMAT_VERSION,
    settings = ExportSettings(eveningNotice, eveningTime.toString()),
    habits = histories.map { (habit, goals, entries) ->
        ExportHabit(
            name = habit.name,
            kind = habit.kind.toText(),
            color = habit.colorKey,
            symbol = habit.symbolKey,
            reminderTime = habit.reminderTime?.toString(),
            createdAt = habit.createdAt.toString(),
            archivedOn = habit.archivedOn?.toString(),
            goals = goals.map { ExportGoal(it.validFrom.toString(), it.goal.toText()) },
            entries = entries.toSortedMap().mapKeys { (day, _) -> day.toString() },
        )
    },
)

fun encodeExport(file: ExportFile): String = json.encodeToString(file)

sealed interface DecodeResult {
    /** Every value has been checked. */
    data class Ok(val file: ExportFile) : DecodeResult

    /** Written by a later version of the app, in a format this one does not know. */
    data object TooNew : DecodeResult

    data object NotABackup : DecodeResult
}

fun decodeExport(text: String): DecodeResult {
    // App and version first: the rest of a later format may look different altogether.
    val root = parsed { json.parseToJsonElement(text.removePrefix("\uFEFF")) } as? JsonObject
    val app = (root?.get("app") as? JsonPrimitive)?.contentOrNull
    val version = (root?.get("formatVersion") as? JsonPrimitive)?.takeIf { !it.isString }?.intOrNull
    return when {
        root == null || app != EXPORT_APP || version == null || version < 1 -> DecodeResult.NotABackup
        version > EXPORT_FORMAT_VERSION -> DecodeResult.TooNew
        else -> parsed {
            val file = json.decodeFromJsonElement<ExportFile>(root)
            file.eveningTime()
            file.toHistories()
            DecodeResult.Ok(file)
        } ?: DecodeResult.NotABackup
    }
}

/** Null when [read] meets something that is not in the format. */
private fun <T> parsed(read: () -> T): T? = try {
    read()
} catch (_: IllegalArgumentException) { // SerializationException is one too.
    null
} catch (_: DateTimeException) {
    null
} catch (_: StackOverflowError) { // Brackets within brackets without end.
    null
}

/** Only for a file from [DecodeResult.Ok]; throws when a value is invalid. The ids are 0. */
fun ExportFile.toHistories(): List<HabitHistory> = habits.map { it.toHistory() }

/** Only for a file from [DecodeResult.Ok]. */
fun ExportFile.eveningTime(): LocalTime = timeOf(settings.eveningTime)

private fun ExportHabit.toHistory(): HabitHistory {
    require(name.isNotBlank()) { "No name" }
    require(goals.isNotEmpty()) { "No goal" }
    require(goals.distinctBy { it.validFrom }.size == goals.size) { "Two goals from the same day" }
    val entries = entries.orEmpty()
    require(entries.values.all { it > 0 && it.isFinite() }) { "An entry without a value" }
    val created = Instant.parse(createdAt)
    requireKnownTime(created.atOffset(ZoneOffset.UTC).toLocalDate())
    return HabitHistory(
        habit = Habit(
            kind = kindFromText(kind),
            name = name,
            colorKey = color,
            symbolKey = symbol,
            reminderTime = reminderTime?.let(::timeOf),
            createdAt = created,
            archivedOn = archivedOn?.let(::dayOf),
        ),
        goals = goals.map { DatedGoal(dayOf(it.validFrom), goalFromText(it.goal)) }.sortedBy { it.validFrom },
        entries = entries.mapKeys { (day, _) -> dayOf(day) },
    )
}

private fun dayOf(text: String): LocalDate = LocalDate.parse(text).also(::requireKnownTime)

private fun timeOf(text: String): LocalTime =
    LocalTime.parse(text).also { require(it.second == 0 && it.nano == 0) { "Not a full minute: $text" } }

/** Streaks and the CSV file go through every day, so a year such as 9999 would take ages. */
private fun requireKnownTime(day: LocalDate) = require(day.year in 1970..2100) { "Out of range: $day" }

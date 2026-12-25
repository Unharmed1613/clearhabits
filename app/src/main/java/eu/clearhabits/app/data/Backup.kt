package eu.clearhabits.app.data

import android.content.ContentResolver
import android.net.Uri
import eu.clearhabits.app.core.HabitHistory
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** Twenty years with thirty habits; a larger file is something else, such as a video. */
const val MAX_IMPORT_BYTES = 8 * 1024 * 1024

/** Writes everything to files people have chosen, and reads it back. */
class Backup(
    private val resolver: ContentResolver,
    private val repository: HabitRepository,
    private val settings: Settings,
    private val refreshReminders: suspend () -> Unit,
    private val clock: () -> ZonedDateTime,
) {
    fun fileName(extension: String): String = "clearhabits-${clock().toLocalDate()}.$extension"

    /** False when the file could not be written. */
    suspend fun exportJson(uri: Uri): Boolean = write(uri) {
        textOf(repository.histories.first())
    }

    /** The same as [exportJson] writes, or null when there are no habits. */
    suspend fun text(): String? = repository.histories.first().takeIf { it.isNotEmpty() }?.let { textOf(it) }

    private suspend fun textOf(histories: List<HabitHistory>): String =
        encodeExport(exportOf(histories, settings.eveningNotice.first(), settings.eveningTime.first()))

    /** False when the file could not be written. */
    suspend fun exportCsv(uri: Uri, locale: Locale, dateHeader: String): Boolean = write(uri) {
        csvOf(repository.histories.first(), clock().toLocalDate(), locale, dateHeader)
    }

    /** Null when the file could not be read. Changes nothing in the app. */
    suspend fun read(uri: Uri): DecodeResult? = withContext(Dispatchers.IO) {
        try {
            attempt {
                resolver.openInputStream(uri)?.use { input ->
                    input.textOfObject()?.let(::decodeExport) ?: DecodeResult.NotABackup
                }
            }
        } catch (_: OutOfMemoryError) {
            // Text of another kind can take many times its size once it is taken apart.
            DecodeResult.NotABackup
        }
    }

    /** Puts a [file] from [read] in the place of all habits and of the evening notice. */
    suspend fun import(file: ExportFile) = withContext(NonCancellable) {
        val histories = file.toHistories()
        // First, as the new habits lead to new reminders: the old evening notice might come for them.
        settings.setEvening(file.settings.eveningNotice, file.eveningTime())
        repository.replaceAll(histories)
        refreshReminders()
    }

    /** Finished even when the screen is left meanwhile: half a backup is worse than none. */
    private suspend fun write(uri: Uri, text: suspend () -> String): Boolean =
        withContext(NonCancellable + Dispatchers.IO) {
            val bytes = text().toByteArray()
            attempt {
                // Without the t, the end of a longer file would stay behind the new text.
                resolver.openOutputStream(uri, "wt")?.use { it.write(bytes) }
            } != null
        }

    /** Null when the file is gone or not open to this app, or its provider fails in a way of its own. */
    private inline fun <T> attempt(access: () -> T): T? = try {
        access()
    } catch (_: IOException) {
        null
    } catch (_: RuntimeException) {
        null
    }
}

/**
 * The whole text, or null when it is too long or does not begin like a JSON object. Photos and videos
 * are told by their first bytes, before they fill the memory.
 */
internal fun InputStream.textOfObject(): String? {
    val bytes = ByteArrayOutputStream()
    val buffer = ByteArray(64 * 1024)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        val first = bytes.size() == 0
        bytes.write(buffer, 0, count)
        if (bytes.size() > MAX_IMPORT_BYTES) return null
        if (first && buffer.decodeToString(0, count).trimStart('\uFEFF', ' ', '\t', '\r', '\n').firstOrNull() !in OBJECT_START) {
            return null
        }
    }
    return bytes.toString(Charsets.UTF_8.name())
}

/** Null: so far only blanks. */
private val OBJECT_START = setOf('{', null)

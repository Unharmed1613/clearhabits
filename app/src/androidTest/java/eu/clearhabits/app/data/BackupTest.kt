package eu.clearhabits.app.data

import android.net.Uri
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.core.Goal
import eu.clearhabits.app.ui.Fixture
import java.io.File
import java.time.LocalTime
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Files in the cache of the app, habits in storage of its own: an import deletes everything. */
@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val fixture = Fixture()
    private val file = File(fixture.context.cacheDir, "test-${UUID.randomUUID()}.json")
    private val missing = Uri.fromFile(File(fixture.context.cacheDir, "nowhere/${UUID.randomUUID()}.json"))

    /** A document nobody has let this app open. */
    private val forbidden = "content://com.android.externalstorage.documents/document/primary%3Ax.json".toUri()

    private var refreshedWith: List<String>? = null
    private val backup = Backup(
        fixture.context.contentResolver,
        fixture.repository,
        fixture.settings,
        { refreshedWith = names() + fixture.settings.eveningNotice.first().toString() },
        { fixture.now },
    )

    @After
    fun tearDown() {
        fixture.close()
        file.delete()
    }

    private suspend fun names() = fixture.repository.histories.first().map { it.habit.name }

    @Test
    fun whatWasExportedComesBack() = runBlocking {
        val run = fixture.add("Run", Goal.Weekly(3), reminder = LocalTime.of(18, 0))
        fixture.repository.setChecked(run, fixture.today, true)
        fixture.repository.archive(fixture.add("Old"))
        fixture.settings.setEvening(true, LocalTime.of(21, 30))
        val before = fixture.repository.histories.first()

        assertTrue(backup.exportJson(Uri.fromFile(file)))
        before.forEach { fixture.repository.delete(it.habit.id) }
        fixture.settings.setEvening(false, LocalTime.of(8, 0))
        val result = backup.read(Uri.fromFile(file)) as DecodeResult.Ok
        assertEquals(emptyList<String>(), names())
        assertNull(refreshedWith)
        backup.import(result.file)

        fun ids(of: List<eu.clearhabits.app.core.HabitHistory>) = of.map { it.copy(habit = it.habit.copy(id = 0)) }
        assertEquals(ids(before), ids(fixture.repository.histories.first()))
        assertEquals(true, fixture.settings.eveningNotice.first())
        assertEquals(LocalTime.of(21, 30), fixture.settings.eveningTime.first())
        assertEquals(listOf("Run", "Old", "true").sorted(), refreshedWith!!.sorted())
    }

    @Test
    fun nothingOfALongerFileIsLeft() = runBlocking {
        file.writeText("x".repeat(100_000))
        fixture.add("Run", daysAgo = 0)

        assertTrue(backup.exportCsv(Uri.fromFile(file), Locale.GERMANY, "Datum"))

        assertEquals("\uFEFF\"Datum\";\"Run\"\r\n2026-12-22;\r\n", file.readText())
    }

    @Test
    fun filesOutOfReachAreReported() = runBlocking {
        for (uri in listOf(missing, forbidden)) {
            assertNull("$uri", backup.read(uri))
            assertFalse("$uri", backup.exportJson(uri))
        }
    }

    @Test
    fun aFileThatIsTooLargeIsNotABackup() = runBlocking {
        file.writeText("{}")
        java.io.RandomAccessFile(file, "rw").use { it.setLength(MAX_IMPORT_BYTES + 1L) }
        assertEquals(DecodeResult.NotABackup, backup.read(Uri.fromFile(file)))
    }

    @Test
    fun aPhotoIsNotABackup() = runBlocking {
        file.writeBytes(byteArrayOf(-1, -40, -1, -32) + ByteArray(5_000_000) { (it * 31).toByte() })
        assertEquals(DecodeResult.NotABackup, backup.read(Uri.fromFile(file)))
        file.writeBytes(ByteArray(0))
        assertEquals(DecodeResult.NotABackup, backup.read(Uri.fromFile(file)))
    }

    @Test
    fun theNameOfAFileTellsTheDay() {
        assertEquals("clearhabits-2026-12-22.json", backup.fileName("json"))
    }
}

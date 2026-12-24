package eu.clearhabits.app.data

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.ParcelFileDescriptor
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
import org.junit.Assume.assumeTrue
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
    fun theOrderComesBack() = runBlocking {
        val (a, b, c) = listOf("A", "B", "C").map { fixture.add(it) }
        fixture.repository.reorder(listOf(c, a, b))
        check(backup.exportJson(Uri.fromFile(file)))
        fixture.repository.reorder(listOf(a, b, c))

        backup.import((backup.read(Uri.fromFile(file)) as DecodeResult.Ok).file)

        assertEquals(listOf("C", "A", "B"), names())
    }

    @Test
    fun theRemindersNeverSeeTheOldEveningNoticeWithTheNewHabits() = runBlocking {
        fixture.add("Run")
        check(backup.exportJson(Uri.fromFile(file)))
        fixture.settings.setEvening(true, LocalTime.of(20, 0))
        val seen = mutableListOf<Boolean>()
        fixture.onChanged = { seen += fixture.settings.eveningNotice.first() }

        backup.import((backup.read(Uri.fromFile(file)) as DecodeResult.Ok).file)

        assertEquals(listOf(false), seen)
    }

    /** A document provider whose files fail with [error] when they are opened. */
    private class Failing(private val error: Throwable) : ContentProvider() {
        override fun onCreate() = true
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, where: String?, args: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?) = 0
        override fun query(uri: Uri, columns: Array<String>?, where: String?, args: Array<String>?, order: String?): Cursor? =
            null
        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor = throw error
    }

    private fun backupOver(error: Throwable) = Backup(
        ContentResolver.wrap(Failing(error)), fixture.repository, fixture.settings, {}, { fixture.now },
    )

    @Test
    fun aProviderThatFailsInItsOwnWayIsReported() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        for (error in listOf(IllegalArgumentException("mode"), UnsupportedOperationException(), IllegalStateException())) {
            assertNull("$error", backupOver(error).read("content://test/x".toUri()))
            assertFalse("$error", backupOver(error).exportJson("content://test/x".toUri()))
        }
    }

    @Test
    fun aFileThatFillsTheMemoryIsNotABackup() = runBlocking {
        assumeTrue(Build.VERSION.SDK_INT >= 29)
        assertEquals(DecodeResult.NotABackup, backupOver(OutOfMemoryError()).read("content://test/x".toUri()))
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
        check(backup.exportJson(Uri.fromFile(file)))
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

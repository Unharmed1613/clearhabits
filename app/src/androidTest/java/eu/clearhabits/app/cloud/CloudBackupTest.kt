package eu.clearhabits.app.cloud

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.clearhabits.app.data.DecodeResult
import eu.clearhabits.app.data.decodeExport
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudBackupTest {
    private val fixture = CloudFixture()
    private val cloud = fixture.cloud
    private val dropbox = fixture.dropbox

    @After
    fun tearDown() = fixture.close()

    private fun answer(text: String) = Uri.parse("eu.test://oauth/$text")

    @Test
    fun signingInConnectsAndIsRemembered() = runBlocking {
        val state = fixture.beginSignIn()
        cloud.finishSignIn(answer("dropbox?code=c&state=$state"))

        assertEquals(CloudMessage.CONNECTED_WITHOUT_HABITS, cloud.message.value)
        assertEquals(emptySet<String>(), dropbox.files.keys)
        // As after a restart of the app.
        assertEquals(cloud.link.value, LinkStore(fixture.file, KeystoreSealer).link.value)
        // On the disk it is encrypted.
        assertFalse(fixture.file.readBytes().decodeToString().contains("DROPBOX"))
    }

    private suspend fun signIn() = cloud.finishSignIn(answer("dropbox?code=c&state=${fixture.beginSignIn()}"))

    @Test
    fun connectingMakesABackupAtOnce() = runBlocking {
        fixture.app.add("Run")
        signIn()
        assertEquals(CloudMessage.CONNECTED_AND_SAVED, cloud.message.value)
        assertEquals(setOf("clearhabits-2026-12-22-00aa.json"), dropbox.files.keys)
        assertNotNull(cloud.link.value!!.savedAt)
        assertEquals(0, fixture.scheduled)
        assertFalse(cloud.isSaving.value)
    }

    @Test
    fun aFirstBackupThatFailsIsTriedAgain() = runBlocking {
        fixture.app.add("Run")
        dropbox.full = true
        signIn()
        assertEquals(CloudMessage.CONNECTED, cloud.message.value)
        assertEquals(CloudProblem.NO_ANSWER, cloud.link.value!!.problem)
        assertEquals(1, fixture.scheduled)
        assertFalse(cloud.isSaving.value)
    }

    @Test
    fun strangersAnswersCountForNothing() = runBlocking {
        val state = fixture.beginSignIn()
        cloud.finishSignIn(answer("dropbox?code=c&state=wrong"))
        cloud.finishSignIn(answer("dropbox?code=c"))
        assertNull(cloud.message.value)
        cloud.finishSignIn(answer("dropbox?error=access_denied&state=$state"))
        assertEquals(CloudMessage.NOT_CONNECTED, cloud.message.value)
        // Used up.
        cloud.finishSignIn(answer("dropbox?code=c&state=$state"))
        assertNull(cloud.link.value)
    }

    @Test
    fun aBackupIsSavedAndComesBack() = runBlocking {
        fixture.connect()
        fixture.app.add("Run")
        assertEquals(SaveResult.SAVED, cloud.save())
        assertEquals(setOf("clearhabits-2026-12-22-00aa.json"), dropbox.files.keys)
        assertNotNull(cloud.link.value!!.savedAt)

        val text = cloud.read(cloud.backups()!!.single())!!
        assertEquals("Run", (decodeExport(text) as DecodeResult.Ok).file.habits.single().name)
    }

    @Test
    fun withoutAChangeNothingIsSent() = runBlocking {
        fixture.connect()
        val id = fixture.app.add("Run")
        cloud.save()
        assertEquals(SaveResult.UNCHANGED, cloud.save())
        assertEquals(1, dropbox.uploads)
        fixture.app.repository.setChecked(id, fixture.app.today, true)
        assertEquals(SaveResult.SAVED, cloud.save())
        assertEquals(SaveResult.SAVED, cloud.save(always = true))
        assertEquals(3, dropbox.uploads)
    }

    @Test
    fun anEmptyAppNeverReplacesABackup() = runBlocking {
        dropbox.files["clearhabits-2026-12-22-00aa.json"] = "precious"
        fixture.connect()
        assertEquals(SaveResult.EMPTY, cloud.save(always = true))
        assertEquals("precious", dropbox.files.values.single())
    }

    @Test
    fun sevenDaysAreKeptAndOtherFilesLeftAlone() = runBlocking {
        val others = listOf("clearhabits-2020-01-01-ffff.json", "notes.txt")
        others.forEach { dropbox.files[it] = "x" }
        fixture.connect()
        val id = fixture.app.add("Run")
        repeat(9) { day ->
            fixture.app.now = fixture.app.at("2026-12-22T12:00").plusDays(day.toLong())
            fixture.app.repository.setChecked(id, fixture.app.now.toLocalDate(), true)
            assertEquals(SaveResult.SAVED, cloud.save())
        }
        val own = (24..30).map { "clearhabits-2026-12-$it-00aa.json" }
        assertEquals((own + others).toSet(), dropbox.files.keys)
    }

    @Test
    fun aFailureIsShownUntilItWorksAgain() = runBlocking {
        fixture.connect()
        fixture.app.add("Run")
        cloud.save()
        val savedAt = cloud.link.value!!.savedAt
        dropbox.offline = true
        assertEquals(SaveResult.FAILED, cloud.save(always = true))
        assertEquals(CloudProblem.NO_ANSWER, cloud.link.value!!.problem)
        assertEquals(savedAt, cloud.link.value!!.savedAt)
        assertNull(cloud.backups())
        dropbox.offline = false
        // Even without another change.
        assertEquals(SaveResult.SAVED, cloud.save())
        assertNull(cloud.link.value!!.problem)
    }

    @Test
    fun aWithdrawnGrantAsksToSignInAgain() = runBlocking {
        fixture.connect()
        fixture.app.add("Run")
        dropbox.signedOut = true
        assertEquals(SaveResult.SIGN_IN_AGAIN, cloud.save())
        val before = fixture.scheduled
        cloud.changed()
        assertEquals(before, fixture.scheduled)

        dropbox.signedOut = false
        fixture.connect()
        assertNull(cloud.link.value!!.problem)
        assertEquals(1, dropbox.uploads)
        assertEquals(SaveResult.UNCHANGED, cloud.save())
    }

    @Test
    fun disconnectingLeavesTheBackups() = runBlocking {
        fixture.connect()
        fixture.app.add("Run")
        cloud.save()
        cloud.disconnect()
        assertNull(cloud.link.value)
        assertEquals(SaveResult.NOT_LINKED, cloud.save())
        cloud.changed()
        assertEquals(0, fixture.scheduled)
        assertEquals(1, dropbox.files.size)
    }

    @Test
    fun aDamagedLinkStartsOver() {
        fixture.file.writeBytes(ByteArray(100) { 7 })
        assertNull(LinkStore(fixture.file, KeystoreSealer).link.value)
    }

    @Test
    fun theBrowserFindsTheWayBack() {
        val context = fixture.app.context
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("${context.packageName}://oauth/koofr?code=c"))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        val found = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        assertTrue(found.any { it.activityInfo.packageName == context.packageName })
    }
}

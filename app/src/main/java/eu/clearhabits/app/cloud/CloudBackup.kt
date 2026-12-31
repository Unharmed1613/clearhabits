package eu.clearhabits.app.cloud

import android.net.Uri
import androidx.core.net.toUri
import java.io.IOException
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeParseException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** What the person has to be told. */
enum class CloudMessage {
    /** Without a backup, which is tried again on its own. */
    CONNECTED,
    CONNECTED_AND_SAVED,
    CONNECTED_WITHOUT_HABITS,
    NOT_CONNECTED,
    NOTHING_TO_SAVE,
    SAVED,
    NOT_SAVED,
    NO_BACKUPS,
    NOT_READ,
    NO_PLAY_SERVICES,
}

/** A backup at the service. [own] tells those of this installation from those of other devices. */
data class SavedBackup(val file: CloudFile, val day: LocalDate, val own: Boolean)

enum class SaveResult { SAVED, UNCHANGED, EMPTY, NOT_LINKED, SIGN_IN_AGAIN, FAILED }

/** Keeps one backup per day at the service the person has connected, the last [KEPT_DAYS] of them. */
class CloudBackup(
    val config: CloudConfig,
    private val store: LinkStore,
    private val oauth: OAuth,
    private val google: GoogleAccess,
    private val transport: Transport,
    private val installId: () -> String,
    /** Everything as JSON, or null when there are no habits. */
    private val export: suspend () -> String?,
    private val clock: () -> ZonedDateTime,
    /** Has a backup made soon, once there is a network. */
    private val schedule: () -> Unit,
    private val cancelScheduled: () -> Unit,
) {
    private val saving = Mutex()
    private val messages = MutableStateFlow<CloudMessage?>(null)

    val link: StateFlow<CloudLink?> = store.link
    val message: StateFlow<CloudMessage?> = messages.asStateFlow()

    private val underWay = MutableStateFlow(false)

    /** A backup is being made right now. */
    val isSaving: StateFlow<Boolean> = underWay.asStateFlow()

    fun tell(message: CloudMessage) {
        messages.value = message
    }

    fun messageShown() {
        messages.value = null
    }

    /** Something in the app has changed. */
    fun changed() {
        val link = link.value ?: return
        if (link.problem != CloudProblem.SIGN_IN_AGAIN) schedule()
    }

    /** The page to sign in on. The answer comes to [finishSignIn]. */
    suspend fun signInPage(service: CloudService): String = withContext(Dispatchers.IO) {
        oauth.begin(service).also(store::begin).let(oauth::pageFor)
    }

    /** Takes the address the browser came back with. */
    suspend fun finishSignIn(answer: Uri) = withContext(Dispatchers.IO) {
        // Anyone can open such an address, so an answer nobody waits for is not worth a word.
        val signIn = answer.getQueryParameter("state")?.let(store::takeSignIn) ?: return@withContext
        val code = answer.getQueryParameter("code")
        val expected = oauth.redirect(signIn.service).toUri()
        if (code.isNullOrBlank() || !oauth.isFresh(signIn) || answer.path != expected.path) {
            tell(CloudMessage.NOT_CONNECTED)
            return@withContext
        }
        connect {
            val tokens = oauth.exchange(signIn, code)
            CloudLink(
                signIn.service,
                accessToken = tokens.access,
                refreshToken = tokens.refresh.orEmpty(),
                expiresAt = tokens.expiresAt,
            )
        }
    }

    /** [token] is what Play services gave after the person agreed. */
    suspend fun finishGoogle(token: String) = withContext(Dispatchers.IO) {
        connect {
            val account = google.accountOf(token, transport)
            // Several accounts may be on the phone, so it has to work for this one without a question.
            google.forAccount(account).token(null)
            CloudLink(CloudService.GOOGLE_DRIVE, account = account)
        }
    }

    private suspend fun connect(newLink: suspend () -> CloudLink) {
        val link = try {
            newLink()
        } catch (_: IOException) {
            tell(CloudMessage.NOT_CONNECTED)
            return
        }
        store.connect(link)
        // At once, as nobody thinks of it: whoever connects a service wants to see that it works.
        when (save(always = true)) {
            SaveResult.SAVED, SaveResult.UNCHANGED -> tell(CloudMessage.CONNECTED_AND_SAVED)
            // The first habit has a backup made.
            SaveResult.EMPTY -> tell(CloudMessage.CONNECTED_WITHOUT_HABITS)
            SaveResult.FAILED -> {
                tell(CloudMessage.CONNECTED)
                schedule()
            }
            SaveResult.SIGN_IN_AGAIN -> tell(CloudMessage.NOT_CONNECTED)
            SaveResult.NOT_LINKED -> Unit
        }
    }

    /** Forgets the service. The backups there stay. */
    suspend fun disconnect() = withContext(Dispatchers.IO) {
        cancelScheduled()
        store.disconnect()
    }

    /** Saves when something has changed since the last time, or [always]. */
    suspend fun save(always: Boolean = false): SaveResult = saving.withLock {
        val link = link.value ?: return SaveResult.NOT_LINKED
        // An empty app is most likely a new phone that is yet to be restored.
        val text = export() ?: return SaveResult.EMPTY
        val hash = hashOf(text)
        if (!always && hash == link.savedHash && link.problem == null) return SaveResult.UNCHANGED
        underWay.value = true
        try {
            val files = filesOf(link)
            files.write(backupName(clock().toLocalDate(), installId()), text)
            store.update(link.id) {
                it.copy(savedAt = clock().toInstant().toEpochMilli(), savedHash = hash, problem = null)
            }
            tidyUp(files)
            SaveResult.SAVED
        } catch (_: SignInNeededException) {
            store.update(link.id) { it.copy(problem = CloudProblem.SIGN_IN_AGAIN) }
            SaveResult.SIGN_IN_AGAIN
        } catch (_: IOException) {
            store.update(link.id) { it.copy(problem = CloudProblem.NO_ANSWER) }
            SaveResult.FAILED
        } finally {
            underWay.value = false
        }
    }

    /** Only backups of this installation. When it fails, the next backup does it. */
    private suspend fun tidyUp(files: CloudFiles) = try {
        backupsIn(files.list(), installId()).filter { it.own }.drop(KEPT_DAYS).forEach { files.delete(it.file) }
    } catch (_: IOException) {
        // The backup itself is safe.
    }

    /** Newest first; null when the service does not answer. */
    suspend fun backups(): List<SavedBackup>? = asking { backupsIn(it.list(), installId()) }

    /** Null when the service does not answer. */
    suspend fun read(backup: SavedBackup): String? = asking { it.read(backup.file) }

    private suspend fun <T> asking(question: suspend (CloudFiles) -> T): T? {
        val link = link.value ?: return null
        return try {
            question(filesOf(link))
        } catch (_: SignInNeededException) {
            withContext(Dispatchers.IO) {
                store.update(link.id) { it.copy(problem = CloudProblem.SIGN_IN_AGAIN) }
            }
            null
        } catch (_: IOException) {
            null
        }
    }

    private fun filesOf(link: CloudLink): CloudFiles {
        val access = when (link.service) {
            CloudService.GOOGLE_DRIVE -> google.forAccount(link.account.orEmpty())
            else -> OAuthAccess(link, store, oauth) { clock().toInstant().toEpochMilli() }
        }
        return cloudFiles(link.service, access, transport)
    }

    companion object {
        const val KEPT_DAYS = 7
    }
}

private val BACKUP_NAME = Regex("""clearhabits-(\d{4}-\d{2}-\d{2})-([0-9a-f]{4})\.json""")

internal fun backupName(day: LocalDate, installId: String) = "clearhabits-$day-$installId.json"

/** Newest first; files of another kind are left out, so they are never deleted either. */
internal fun backupsIn(files: List<CloudFile>, installId: String): List<SavedBackup> = files.mapNotNull { file ->
    val (day, id) = BACKUP_NAME.matchEntire(file.name)?.destructured ?: return@mapNotNull null
    try {
        SavedBackup(file, LocalDate.parse(day), own = id == installId)
    } catch (_: DateTimeParseException) {
        null
    }
}.sortedWith(compareByDescending<SavedBackup> { it.day }.thenByDescending { it.own }.thenBy { it.file.name })

private fun hashOf(text: String): String = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
    .joinToString("") { "%02x".format(it) }

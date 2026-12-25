package eu.clearhabits.app.cloud

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.io.IOException
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class CloudProblem { NO_ANSWER, SIGN_IN_AGAIN }

/** The connection to one service, and what became of the last backup. */
@Serializable
data class CloudLink(
    val service: CloudService,
    /** Tells this connection from a later one, which work begun for this one must not touch. */
    val id: String = UUID.randomUUID().toString(),
    /** Only for Google, whose tokens stay with Play services. */
    val account: String? = null,
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAt: Long = 0,
    /** Epoch milliseconds of the last successful backup. */
    val savedAt: Long? = null,
    /** Of what was saved then. */
    val savedHash: String? = null,
    val problem: CloudProblem? = null,
)

/** A sign-in that is under way in the browser. */
@Serializable
data class SignIn(val service: CloudService, val state: String, val verifier: String, val startedAt: Long)

@Serializable
private data class Stored(val link: CloudLink? = null, val signIn: SignIn? = null)

/** Turns text into bytes for the disk and back; null for bytes it cannot read. */
interface Sealer {
    fun seal(text: String): ByteArray
    fun open(bytes: ByteArray): String?
}

/**
 * Keeps the connection in [file], which has to lie outside of Android's backup: a second phone must
 * not get the tokens of the first.
 */
class LinkStore(file: File, private val sealer: Sealer) {
    private val file = AtomicFile(file)
    private var stored = load()
    private val links = MutableStateFlow(stored.link)

    val link: StateFlow<CloudLink?> = links.asStateFlow()

    /** Changes the link with [id]; does nothing when it has been cut or replaced since. */
    @Synchronized
    fun update(id: String, change: (CloudLink) -> CloudLink) {
        val link = stored.link?.takeIf { it.id == id } ?: return
        save(stored.copy(link = change(link)))
    }

    @Synchronized
    fun connect(link: CloudLink) = save(Stored(link))

    @Synchronized
    fun disconnect() = save(Stored())

    @Synchronized
    fun begin(signIn: SignIn) = save(stored.copy(signIn = signIn))

    /** The sign-in that waits for its answer; each one counts for one answer only. */
    @Synchronized
    fun takeSignIn(state: String): SignIn? {
        val signIn = stored.signIn?.takeIf { it.state == state } ?: return null
        save(stored.copy(signIn = null))
        return signIn
    }

    private fun load(): Stored = try {
        sealer.open(file.readFully())?.let { json.decodeFromString<Stored>(it) } ?: Stored()
    } catch (_: IOException) {
        Stored()
    } catch (_: IllegalArgumentException) {
        Stored()
    }

    private fun save(value: Stored) {
        val bytes = sealer.seal(json.encodeToString(value))
        val out = file.startWrite()
        try {
            out.write(bytes)
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            throw e
        }
        stored = value
        links.value = value.link
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}

/** With a key that never leaves the keystore of the device. */
object KeystoreSealer : Sealer {
    private const val KEY = "cloud-link"
    private const val STORE = "AndroidKeyStore"
    private const val IV_BYTES = 12

    override fun seal(text: String): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key() ?: newKey())
        return cipher.iv + cipher.doFinal(text.toByteArray())
    }

    override fun open(bytes: ByteArray): String? = try {
        val key = key()
        if (key == null || bytes.size <= IV_BYTES) {
            null
        } else {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, bytes, 0, IV_BYTES))
            cipher.doFinal(bytes, IV_BYTES, bytes.size - IV_BYTES).decodeToString()
        }
    } catch (_: GeneralSecurityException) {
        null
    }

    private fun key(): SecretKey? =
        KeyStore.getInstance(STORE).apply { load(null) }.getKey(KEY, null) as SecretKey?

    private fun newKey(): SecretKey = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).run {
        init(
            KeyGenParameterSpec.Builder(KEY, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        generateKey()
    }
}

fun linkFile(context: Context) = File(context.noBackupFilesDir, "cloud-link")

/** Four characters that tell the backups of this installation from those of others. */
fun installId(context: Context): String {
    val file = File(context.noBackupFilesDir, "install-id")
    file.takeIf { it.exists() }?.readText()?.takeIf { it.matches(Regex("[0-9a-f]{4}")) }?.let { return it }
    return UUID.randomUUID().toString().take(4).also(file::writeText)
}

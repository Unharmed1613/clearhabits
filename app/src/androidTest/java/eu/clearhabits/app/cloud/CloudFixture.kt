package eu.clearhabits.app.cloud

import android.content.Intent
import eu.clearhabits.app.data.Backup
import eu.clearhabits.app.ui.Fixture
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.util.UUID
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Enough of Dropbox to keep files in, without a network. */
class FakeDropbox : Transport {
    val files = sortedMapOf<String, String>()
    var offline = false
    var signedOut = false

    /** Signing in works, saving does not. */
    var full = false
    var uploads = 0

    override fun send(request: HttpRequest): HttpResponse {
        if (offline) throw IOException("No network")
        fun answer(text: String, status: Int = 200) = HttpResponse(status, text.toByteArray())
        val path = URI(request.url).path
        if (signedOut) return answer("""{"error":"invalid_grant"}""", if (path == "/oauth2/token") 400 else 401)
        val argument = jsonOf(request.headers["Dropbox-API-Arg"] ?: request.body?.decodeToString().orEmpty())
        val name = argument.text("path").orEmpty().removePrefix("/")
        return when (path) {
            "/oauth2/token" -> answer("""{"access_token":"a","refresh_token":"r","expires_in":14400}""")
            "/2/files/upload" -> {
                if (full) throw IOException("No answer")
                uploads++
                files[name] = request.body!!.decodeToString()
                answer("{}")
            }
            "/2/files/download" -> files[name]?.let { answer(it) } ?: answer("{}", 409)
            "/2/files/delete_v2" -> answer("{}").also { files.remove(name) }
            "/2/files/list_folder" -> answer(
                buildJsonObject {
                    put("entries", buildJsonArray {
                        files.keys.forEach { add(buildJsonObject { put(".tag", "file"); put("name", it) }) }
                    })
                    put("has_more", JsonPrimitive(false))
                }.toString(),
            )
            else -> answer("{}", 404)
        }
    }
}

object NoGoogle : GoogleAccess {
    override fun available() = false
    override suspend fun authorize() = throw CloudException("None")
    override fun grantFrom(answer: Intent?): GoogleGrant? = null
    override fun forAccount(account: String) = Access { throw CloudException("None") }
}

class CloudFixture : AutoCloseable {
    val app = Fixture()
    val dropbox = FakeDropbox()
    val file = File(app.context.cacheDir, "test-link-${UUID.randomUUID()}")
    val store = LinkStore(file, KeystoreSealer)
    var scheduled = 0
    var installId = "00aa"
    val backup = Backup(app.context.contentResolver, app.repository, app.settings, {}, { app.now })
    private val config = CloudConfig(dropboxAppKey = "key")
    private val oauth = OAuth(config, "eu.test", dropbox) { app.now.toInstant().toEpochMilli() }
    val cloud = CloudBackup(
        config, store, oauth, NoGoogle, dropbox, { installId }, backup::text, { app.now },
        schedule = { scheduled++ }, cancelScheduled = { scheduled = 0 },
    )

    suspend fun beginSignIn(): String =
        cloud.signInPage(CloudService.DROPBOX).substringAfter("&state=").substringBefore("&")
            .let { URLDecoder.decode(it, "UTF-8") }

    suspend fun connect() {
        val state = beginSignIn()
        cloud.finishSignIn(android.net.Uri.parse("eu.test://oauth/dropbox?code=c&state=$state"))
        cloud.messageShown()
    }

    override fun close() {
        app.close()
        file.delete()
    }
}

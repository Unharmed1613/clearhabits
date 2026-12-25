package eu.clearhabits.app.cloud

import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The requests as the services document them, against answers written down here. */
class CloudFilesTest {
    private val requests = mutableListOf<HttpRequest>()
    private var answers = mutableListOf<HttpResponse>()
    private val transport = Transport { request ->
        requests += request
        answers.removeAt(0)
    }
    private val refused = mutableListOf<String?>()
    private val access = Access { old -> refused += old; if (old == null) "first" else "second" }

    private fun files(service: CloudService) = cloudFiles(service, access, transport)

    private fun answer(status: Int, text: String = "{}") {
        answers += HttpResponse(status, text.toByteArray())
    }

    private fun HttpRequest.query(): Map<String, String> = URI(url).rawQuery.split("&").associate {
        val (name, value) = it.split("=")
        name to URLDecoder.decode(value, "UTF-8")
    }

    private fun HttpRequest.path() = url.substringBefore('?')

    private val places = """{"places":[{"id":"other","isPrimary":false},{"id":"m-1","isPrimary":true}]}"""

    @Test
    fun koofrMakesTheFolderForTheFirstFile() = runBlocking {
        answer(200, places)
        answer(404)
        answer(200)
        answer(200)

        files(CloudService.KOOFR).write("a.json", "{\"ü\":1}")

        assertEquals(
            listOf(
                "https://app.koofr.net/api/v2.1/places",
                "https://app.koofr.net/content/api/v2.1/mounts/m-1/files/put",
                "https://app.koofr.net/api/v2.1/mounts/m-1/files/folder",
                "https://app.koofr.net/content/api/v2.1/mounts/m-1/files/put",
            ),
            requests.map { it.path() },
        )
        assertEquals("""{"name":"clearhabits"}""", requests[2].body!!.decodeToString())
        val put = requests[3]
        assertEquals(
            mapOf("path" to "/clearhabits", "filename" to "a.json", "autorename" to "false", "overwrite" to "true"),
            put.query(),
        )
        val boundary = put.headers.getValue("Content-Type").substringAfter("boundary=")
        val body = put.body!!.decodeToString()
        assertTrue(body.startsWith("--$boundary\r\n"))
        assertTrue(body.contains("\r\n\r\n{\"ü\":1}\r\n--$boundary--"))
        assertEquals("Bearer first", put.headers["Authorization"])
    }

    @Test
    fun koofrListsReadsAndDeletes() = runBlocking {
        val koofr = files(CloudService.KOOFR)
        answer(200, places)
        answer(200, """{"files":[{"name":"a.json","type":"file"},{"name":"sub","type":"dir"}]}""")
        val file = koofr.list().single()
        assertEquals(CloudFile("/clearhabits/a.json", "a.json"), file)

        answer(200, "text")
        assertEquals("text", koofr.read(file))
        assertEquals("/clearhabits/a.json", requests.last().query()["path"])

        answer(404)
        koofr.delete(file)
        assertEquals("DELETE", requests.last().method)

        // Nothing has been saved yet.
        answer(404)
        assertEquals(emptyList<CloudFile>(), koofr.list())
    }

    @Test
    fun dropboxFollowsEveryPage() = runBlocking {
        answer(200, """{"entries":[{".tag":"file","name":"a.json"}],"cursor":"c1","has_more":true}""")
        answer(200, """{"entries":[{".tag":"folder","name":"x"},{".tag":"file","name":"b.json"}],"cursor":"c2","has_more":false}""")
        assertEquals(listOf("a.json", "b.json"), files(CloudService.DROPBOX).list().map { it.name })
        assertEquals("""{"cursor":"c1"}""", requests[1].body!!.decodeToString())
    }

    @Test
    fun dropboxWritesReadsAndDeletes() = runBlocking {
        val dropbox = files(CloudService.DROPBOX)
        answer(200)
        dropbox.write("a.json", "text")
        assertEquals("https://content.dropboxapi.com/2/files/upload", requests[0].url)
        assertEquals("""{"path":"/a.json","mode":"overwrite","mute":true}""", requests[0].headers["Dropbox-API-Arg"])
        assertEquals("text", requests[0].body!!.decodeToString())

        answer(200, "text")
        assertEquals("text", dropbox.read(CloudFile("/a.json", "a.json")))

        answer(409, """{"error_summary":"path_lookup/not_found/.."}""")
        dropbox.delete(CloudFile("/a.json", "a.json"))
        answer(409, """{"error_summary":"path_write/no_write_permission/.."}""")
        fails { dropbox.delete(CloudFile("/a.json", "a.json")) }
    }

    @Test
    fun driveReplacesAFileOfTheSameName() = runBlocking {
        answer(200, """{"files":[{"id":"1","name":"b.json"}],"nextPageToken":"p2"}""")
        answer(200, """{"files":[{"id":"2","name":"a.json"}]}""")
        answer(200)
        files(CloudService.GOOGLE_DRIVE).write("a.json", "text")
        assertEquals("p2", requests[1].query()["pageToken"])
        assertEquals("appDataFolder", requests[1].query()["spaces"])
        assertEquals("PATCH", requests[2].method)
        assertEquals("https://www.googleapis.com/upload/drive/v3/files/2", requests[2].path())
        assertEquals("text", requests[2].body!!.decodeToString())
    }

    @Test
    fun drivePutsANewFileInItsHiddenFolder() = runBlocking {
        answer(200, """{"files":[]}""")
        answer(200)
        files(CloudService.GOOGLE_DRIVE).write("a.json", "text")
        assertEquals("POST", requests[1].method)
        val body = requests[1].body!!.decodeToString()
        assertTrue(body.contains(""""parents":["appDataFolder"]"""))
        assertTrue(body.contains("\r\n\r\ntext\r\n--"))
    }

    @Test
    fun aRefusedTokenIsRenewedOnce() = runBlocking {
        answer(401)
        answer(200, "text")
        assertEquals("text", files(CloudService.DROPBOX).read(CloudFile("/a", "a")))
        assertEquals(listOf(null, "first"), refused)
        assertEquals("Bearer second", requests[1].headers["Authorization"])

        answer(401)
        answer(401)
        assertThrows(SignInNeededException::class.java) {
            runBlocking { files(CloudService.DROPBOX).read(CloudFile("/a", "a")) }
        }
        Unit
    }

    @Test
    fun anErrorIsNeverTakenForAFile() {
        for (service in CloudService.entries) {
            answers.clear()
            if (service == CloudService.KOOFR) answer(200, places)
            answer(507, "full")
            fails { files(service).read(CloudFile("/a", "a")) }
            answers.clear()
            repeat(3) { answer(500) }
            fails { files(service).write("a", "text") }
            answers.clear()
            repeat(3) { answer(500) }
            fails { files(service).list() }
        }
    }

    private fun fails(block: suspend () -> Unit) {
        assertThrows(IOException::class.java) { runBlocking { block() } }
    }
}

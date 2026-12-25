package de.drehtuer.nextauth.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.DownloadResult
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.nextcloud.UploadResult
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.test.runTest
import mockwebserver3.RecordedRequest
import okhttp3.Credentials
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

/** The answers are those of Nextcloud 35.0.4 (design.md, D6). */
class NextcloudVaultRemoteTest {
    private val server = HttpsServer()
    private val account = NextcloudAccount(server.url + "/cloud", "alice@example.org", "app-password")
    private val remote = remote(RemotePath(listOf("My files", "50 %"), "a&b.kdbx"))
    private val file = byteArrayOf(3, 0, -1, 7)
    private val etag = "\"10defc36\""
    private val path = "/cloud/remote.php/dav/files/al%20ice/My%20files/50%20%25/a&b.kdbx"

    @AfterEach
    fun stopServer() = server.close()

    private fun remote(path: RemotePath) = NextcloudVaultRemote(server.client, account, path)

    /** The login name can be a mail address, so the app first asks for the user ID. */
    private fun answerUser() = server.answer(body = """{"ocs":{"meta":{"status":"ok"},"data":{"id":"al ice","x":1}}}""")

    private fun fileRequest(): RecordedRequest {
        val user = server.request()
        assertEquals("/cloud/ocs/v2.php/cloud/user?format=json", user.target)
        assertEquals("true", user.headers["OCS-APIRequest"])
        return server.request().also { request ->
            val authorization = Credentials.basic("alice@example.org", "app-password", Charsets.UTF_8)
            assertEquals(
                listOf(authorization, authorization),
                listOf(user, request).map {
                    it.headers["Authorization"]
                },
            )
        }
    }

    @Test
    fun `the file is downloaded with its ETag and age`() = runTest {
        answerUser()
        server.answer(
            200,
            file,
            "ETag" to etag,
            "Date" to "Thu, 24 Dec 2026 20:33:13 GMT",
            "Last-Modified" to "Thu, 24 Dec 2026 20:33:11 GMT",
        )
        val result = assertIs<DownloadResult.Downloaded>(remote.download())
        assertContentEquals(file, result.file)
        assertEquals(etag, result.etag)
        assertEquals(2.seconds, result.age)
        val request = fileRequest()
        assertEquals("GET $path", "${request.method} ${request.target}")
        assertNull(request.headers["If-None-Match"])
        assertEquals("identity", request.headers["Accept-Encoding"])
    }

    @Test
    fun `without the times of the server the age is unknown`() = runTest {
        answerUser()
        server.answer(200, file, "ETag" to etag)
        assertNull(assertIs<DownloadResult.Downloaded>(remote.download()).age)
        server.answer(200, file, "ETag" to etag, "Date" to "Thu, 24 Dec 2026 20:33:13 GMT")
        assertNull(assertIs<DownloadResult.Downloaded>(remote.download()).age)
    }

    @Test
    fun `an ETag that cannot be sent back is none`() = runTest {
        answerUser()
        for (unusable in listOf("\"é\"", "\"a b\"", "\"${"x".repeat(256)}\"", "")) {
            server.answer(200, file, "ETag" to unusable)
            assertEquals(DownloadResult.Failed(RemoteProblem.NOT_A_VAULT), remote.download(), unusable)
            // One that was stored before is not sent, so there is nothing the file could be unchanged since.
            server.answer(code = 304)
            assertEquals(DownloadResult.Failed(RemoteProblem.SERVER_ERROR), remote.download(unusable), unusable)
        }
    }

    @Test
    fun `an account whose address is none leads to an error`() = runTest {
        val broken = NextcloudVaultRemote(server.client, account.copy(serverUrl = "https://"), RemotePath.DEFAULT)
        assertEquals(DownloadResult.Failed(RemoteProblem.SERVER_ERROR), broken.download())
    }

    @Test
    fun `an ETag that a proxy has marked as weak is the same`() = runTest {
        answerUser()
        server.answer(200, file, "ETag" to "W/$etag")
        assertEquals(etag, assertIs<DownloadResult.Downloaded>(remote.download()).etag)
    }

    @Test
    fun `a known version is not downloaded again`() = runTest {
        answerUser()
        server.answer(code = 304)
        assertEquals(DownloadResult.Unchanged, remote.download(etag))
        assertEquals(etag, fileRequest().headers["If-None-Match"])
    }

    @Test
    fun `a missing file, a folder and a huge file are told apart from a vault`() = runTest {
        answerUser()
        server.answer(code = 404)
        assertEquals(DownloadResult.Missing, remote.download())
        server.answer(body = "<html>A folder has no ETag</html>")
        assertEquals(DownloadResult.Failed(RemoteProblem.NOT_A_VAULT), remote.download())
        server.answer(200, ByteArray(MAX_FILE_SIZE + 1), "ETag" to etag)
        assertEquals(DownloadResult.Failed(RemoteProblem.NOT_A_VAULT), remote.download())
        server.answer(200, ByteArray(MAX_FILE_SIZE), "ETag" to etag)
        assertIs<DownloadResult.Downloaded>(remote.download())
    }

    @Test
    fun `the first upload never replaces a file`() = runTest {
        answerUser()
        server.answer(code = 201, headers = arrayOf("ETag" to etag))
        assertEquals(UploadResult.Uploaded(etag), remote.upload(file, replaces = null))
        val request = fileRequest()
        assertEquals("PUT $path", "${request.method} ${request.target}")
        assertEquals("*", request.headers["If-None-Match"])
        assertNull(request.headers["If-Match"])
        assertContentEquals(file, request.body?.toByteArray())
    }

    @Test
    fun `later uploads replace only the known version`() = runTest {
        answerUser()
        server.answer(code = 204)
        assertEquals(UploadResult.Uploaded(null), remote.upload(file, replaces = etag))
        val request = fileRequest()
        assertEquals(etag, request.headers["If-Match"])
        assertNull(request.headers["If-None-Match"])
    }

    @Test
    fun `an upload that does not take effect is reported`() = runTest {
        answerUser()
        server.answer(code = 412, headers = arrayOf("ETag" to "\"other\""))
        assertEquals(UploadResult.Changed, remote.upload(file, replaces = etag))
        for (code in listOf(404, 409)) {
            server.answer(code)
            assertEquals(UploadResult.FolderMissing, remote.upload(file, replaces = null))
        }
    }

    @Test
    fun `every operation reports the problem of the server`() = runTest {
        answerUser()
        val problems = mapOf(
            401 to RemoteProblem.ACCESS_REJECTED,
            423 to RemoteProblem.LOCKED,
            507 to RemoteProblem.STORAGE_FULL,
            500 to RemoteProblem.SERVER_ERROR,
            503 to RemoteProblem.SERVER_ERROR,
            302 to RemoteProblem.SERVER_ERROR,
        )
        for ((code, problem) in problems) {
            repeat(3) { server.answer(code, headers = arrayOf("Location" to server.url)) }
            assertEquals(DownloadResult.Failed(problem), remote.download(etag))
            assertEquals(UploadResult.Failed(problem), remote.upload(file, etag))
            assertEquals(problem, remote.createFolders())
        }
        assertEquals(1 + 3 * problems.size, server.requestCount)
    }

    @Test
    fun `the folders of the path are created one after the other`() = runTest {
        answerUser()
        server.answer(code = 405)
        server.answer(code = 201)
        assertNull(remote.createFolders())
        val first = fileRequest()
        assertEquals("MKCOL /cloud/remote.php/dav/files/al%20ice/My%20files", "${first.method} ${first.target}")
        assertEquals("/cloud/remote.php/dav/files/al%20ice/My%20files/50%20%25", server.request().target)
        assertNull(remote(RemotePath(emptyList(), "auth.kdbx")).createFolders())
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `without the user ID no other request is sent`() = runTest {
        server.answer(code = 401)
        assertEquals(DownloadResult.Failed(RemoteProblem.ACCESS_REJECTED), remote.download())
        server.answer(body = "{}")
        assertEquals(UploadResult.Failed(RemoteProblem.SERVER_ERROR), remote.upload(file, null))
        server.answer(code = 500)
        assertEquals(RemoteProblem.SERVER_ERROR, remote.createFolders())
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `a server that cannot be reached or trusted gets nothing`() = runTest {
        val untrusted = NextcloudVaultRemote(nextcloudClient(), account, RemotePath.DEFAULT)
        assertEquals(DownloadResult.Failed(RemoteProblem.UNTRUSTED_CERTIFICATE), untrusted.download())
        assertEquals(0, server.requestCount)
        val plain = account.copy(serverUrl = server.url.replace("https", "http"))
        val withoutHttps = NextcloudVaultRemote(server.client, plain, RemotePath.DEFAULT)
        assertEquals(DownloadResult.Failed(RemoteProblem.SERVER_ERROR), withoutHttps.download())
        assertEquals(0, server.requestCount)
        answerUser()
        server.answerSlowly()
        assertEquals(DownloadResult.Failed(RemoteProblem.UNREACHABLE), remote.download())
        server.close()
        assertEquals(UploadResult.Failed(RemoteProblem.UNREACHABLE), remote.upload(file, null))
    }
}

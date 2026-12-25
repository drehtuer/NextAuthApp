package de.drehtuer.nextauth.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.LoginProblem
import de.drehtuer.nextauth.domain.nextcloud.LoginStart
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.domain.nextcloud.PollResult
import de.drehtuer.nextauth.domain.nextcloud.StartResult
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockWebServer
import okhttp3.Credentials
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class NextcloudLoginFlowServiceTest {
    private val server = HttpsServer()
    private val service = NextcloudLoginFlowService(server.client)
    private val start = LoginStart("${server.url}/login/v2/flow/abc", "${server.url}/login/v2/poll", "to&ken")
    private val account = NextcloudAccount(server.url, "alice", "app-password")

    @AfterEach
    fun stopServer() = server.close()

    private fun startAnswer(login: String = start.loginUrl, poll: String = start.pollUrl) =
        """{"poll":{"token":"to&ken","endpoint":"$poll"},"login":"$login","new":1}"""

    private fun grantedAnswer(address: String = server.url) =
        """{"server":"$address","loginName":"alice","appPassword":"app-password"}"""

    @Test
    fun `a login is started without credentials`() = runTest {
        server.answer(body = startAnswer())
        assertEquals(StartResult.Started(start), service.start(server.url + "/nextcloud"))
        val request = server.request()
        assertEquals("POST", request.method)
        assertEquals("/nextcloud/index.php/login/v2", request.url.encodedPath)
        assertEquals("NextAuth (Android)", request.headers["User-Agent"])
        assertNull(request.headers["Authorization"])
    }

    @Test
    fun `a server that does not answer like Nextcloud is recognised`() = runTest {
        server.answer(code = 404)
        server.answer(code = 301, headers = arrayOf("Location" to "${server.url}/other"))
        for (body in listOf("", "<html>Welcome</html>", "{}", "[]")) server.answer(body = body)
        repeat(6) { assertEquals(StartResult.Failed(LoginProblem.NOT_NEXTCLOUD), service.start(server.url)) }
        assertEquals(6, server.requestCount)
    }

    @Test
    fun `an error of the server does not mean that it is no Nextcloud`() = runTest {
        server.answer(code = 503)
        assertEquals(StartResult.Failed(LoginProblem.SERVER_ERROR), service.start(server.url))
    }

    @Test
    fun `a login page or poll address without HTTPS is refused`() = runTest {
        server.answer(body = startAnswer(login = "http://localhost/flow"))
        server.answer(body = startAnswer(poll = "http://localhost/poll"))
        repeat(2) { assertEquals(StartResult.Failed(LoginProblem.NOT_HTTPS), service.start(server.url)) }
    }

    @Test
    fun `addresses that are none are refused`() = runTest {
        for (address in listOf("https://", "https://cloud.example.org:99999", "nonsense")) {
            server.answer(body = startAnswer(login = address))
            server.answer(body = startAnswer(poll = address))
            repeat(2) { assertEquals(StartResult.Failed(LoginProblem.NOT_NEXTCLOUD), service.start(server.url)) }
            // The address can come from what Android has kept of a waiting login.
            assertEquals(
                PollResult.Failed(LoginProblem.SERVER_ERROR),
                service.poll(LoginStart(start.loginUrl, address, start.pollToken)),
            )
        }
        val invalid = "https://cloud.example.org:99999"
        assertEquals(StartResult.Failed(LoginProblem.MALFORMED_ADDRESS), service.start(invalid))
        assertFalse(service.revoke(NextcloudAccount(invalid, "alice", "app-password")))
    }

    @Test
    fun `an app password that is far too long is refused`() = runTest {
        server.answer(body = """{"server":"${server.url}","loginName":"alice","appPassword":"${"x".repeat(513)}"}""")
        assertEquals(PollResult.Failed(LoginProblem.SERVER_ERROR), service.poll(start))
    }

    @Test
    fun `the poll sends the token and returns the account`() = runTest {
        server.answer(body = grantedAnswer(server.url + "/"))
        assertEquals(PollResult.Granted(account), service.poll(start))
        val request = server.request()
        assertEquals("POST", request.method)
        assertEquals("/login/v2/poll", request.url.encodedPath)
        assertEquals("token=to%26ken", request.body?.utf8())
    }

    @Test
    fun `without access the server answers 404`() = runTest {
        server.answer(code = 404)
        assertEquals(PollResult.NotYet, service.poll(start))
    }

    @Test
    fun `a failed poll is no refusal`() = runTest {
        server.answer(code = 500)
        server.answer(body = "{}")
        server.answer(code = 302, headers = arrayOf("Location" to "${server.url}/other"))
        repeat(3) { assertEquals(PollResult.Failed(LoginProblem.SERVER_ERROR), service.poll(start)) }
        server.answer(body = grantedAnswer("http://localhost"))
        assertEquals(PollResult.Failed(LoginProblem.NOT_HTTPS), service.poll(start))
    }

    @Test
    fun `a server that does not answer is unreachable`() = runTest {
        server.answerSlowly()
        assertEquals(StartResult.Failed(LoginProblem.UNREACHABLE), service.start(server.url))
        server.close()
        assertEquals(StartResult.Failed(LoginProblem.UNREACHABLE), service.start(server.url))
        assertEquals(PollResult.Failed(LoginProblem.UNREACHABLE), service.poll(start))
        assertFalse(service.revoke(account))
    }

    @Test
    fun `nothing is sent to a server whose certificate is not trusted`() = runTest {
        val untrusted = StartResult.Failed(LoginProblem.UNTRUSTED_CERTIFICATE)
        val appService = NextcloudLoginFlowService(nextcloudClient())
        assertEquals(untrusted, appService.start(server.url))
        assertEquals(PollResult.Failed(LoginProblem.UNTRUSTED_CERTIFICATE), appService.poll(start))
        assertFalse(appService.revoke(account))
        assertEquals(0, server.requestCount)
        HttpsServer("other.example.org").use { other ->
            assertEquals(untrusted, NextcloudLoginFlowService(other.client).start(other.url))
            assertEquals(0, other.requestCount)
        }
    }

    @Test
    fun `nothing is ever sent without HTTPS`() = runTest {
        MockWebServer().use { plain ->
            plain.start()
            val url = "http://localhost:${plain.port}"
            assertEquals(StartResult.Failed(LoginProblem.NOT_HTTPS), service.start(url))
            assertEquals(PollResult.Failed(LoginProblem.NOT_HTTPS), service.poll(start.copy(pollUrl = url)))
            assertFalse(service.revoke(account.copy(serverUrl = url)))
            assertEquals(0, plain.requestCount)
        }
    }

    @Test
    fun `the app password is deleted with itself`() = runTest {
        server.answer()
        assertTrue(service.revoke(account))
        val request = server.request()
        assertEquals("DELETE", request.method)
        assertEquals("/ocs/v2.php/core/apppassword", request.url.encodedPath)
        assertEquals("true", request.headers["OCS-APIRequest"])
        assertEquals(Credentials.basic("alice", "app-password", Charsets.UTF_8), request.headers["Authorization"])
    }

    @Test
    fun `an app password that the server does not know is no longer valid`() = runTest {
        server.answer(code = 401)
        assertTrue(service.revoke(account))
        server.answer(code = 500)
        assertFalse(service.revoke(account))
    }
}

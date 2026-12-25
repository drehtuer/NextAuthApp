package de.drehtuer.nextauth.nextcloud

import de.drehtuer.nextauth.domain.nextcloud.DownloadResult
import de.drehtuer.nextauth.domain.nextcloud.LoginProblem
import de.drehtuer.nextauth.domain.nextcloud.NextcloudAccount
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.StartResult
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

class OkHttpNextcloudTest {
    private val server = HttpsServer()
    private val nextcloud = OkHttpNextcloud(server.client)
    private val account = NextcloudAccount(server.url, "alice", "app-password")

    @AfterEach
    fun stopServer() = server.close()

    @Test
    fun `the user is asked for only once`() = runTest {
        server.answer(body = """{"ocs":{"data":{"id":"alice"}}}""")
        repeat(2) { server.answer(404) }
        repeat(2) { assertEquals(DownloadResult.Missing, nextcloud.vault(account, RemotePath.DEFAULT).download()) }
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `another account or path is another file`() {
        val vault = nextcloud.vault(account, RemotePath.DEFAULT)
        assertSame(vault, nextcloud.vault(account.copy(), RemotePath.DEFAULT))
        val other = nextcloud.vault(account, RemotePath(emptyList(), "auth.kdbx"))
        assertNotSame(vault, other)
        assertNotSame(other, nextcloud.vault(account.copy(loginName = "bob"), RemotePath(emptyList(), "auth.kdbx")))
    }

    @Test
    fun `the login uses the same client`() = runTest {
        server.answer(404)
        assertEquals(StartResult.Failed(LoginProblem.NOT_NEXTCLOUD), nextcloud.logins.start(server.url))
    }

    @Test
    fun `the app itself does not trust the server of the test`() = runTest {
        val problem = StartResult.Failed(LoginProblem.UNTRUSTED_CERTIFICATE)
        assertEquals(problem, OkHttpNextcloud().logins.start(server.url))
    }
}

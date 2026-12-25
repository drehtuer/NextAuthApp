package de.drehtuer.nextauth.nextcloud

import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import okhttp3.Request
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test

/** The limits for a server that is slow or sends too much. The times are real ones. */
class NextcloudHttpTest {
    private val server = HttpsServer()
    private val request = Request.Builder().url(server.url).build()

    @AfterEach
    fun stopServer() = server.close()

    private fun limit(time: Duration, size: Int = 1000) = Limit(time, size)

    @Test
    fun `a server that sends a little from time to time does not keep the app waiting`() = runBlocking {
        server.answerInPieces()
        val time = measureTime {
            val answer = assertIs<Answer.Failed>(server.client.send(request, limit(600.milliseconds)))
            assertEquals(ConnectionProblem.UNREACHABLE, answer.problem)
        }
        assertTrue(time < 3.seconds, "$time")
    }

    @Test
    fun `reading an answer ends at once when it is no longer needed`() = runBlocking {
        server.answerInPieces()
        val sending = async(Dispatchers.Default) { server.client.send(request, limit(1.minutes)) }
        server.request()
        delay(300.milliseconds)
        val time = measureTime { sending.cancelAndJoin() }
        assertTrue(time < 2.seconds, "$time")
    }

    @Test
    fun `an answer that is too large is not read`() = runTest {
        for (size in listOf(1000, 1001)) server.answer(body = "x".repeat(size))
        assertEquals(1000, assertIs<Answer.Received>(server.client.send(request, limit(10.seconds))).body?.size)
        assertNull(assertIs<Answer.Received>(server.client.send(request, limit(10.seconds))).body)
    }

    @Test
    fun `only the vault may be large and take long`() {
        assertEquals(64 * 1024, Limit.SHORT.size)
        assertTrue(Limit.SHORT.time < Limit.FILE.time)
    }
}

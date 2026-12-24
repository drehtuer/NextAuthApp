package de.drehtuer.nextauth.domain.nextcloud

import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import org.junit.jupiter.api.Test

class EtagWaitTest {
    private val time = TestTimeSource()
    private val wait = EtagWait(time)

    @Test
    fun `a version is replaced one second after it was seen first`() {
        for (age in listOf(null, 0.seconds)) {
            val etag = "etag $age"
            wait.seen(etag, age)
            assertEquals(1.seconds, wait.remaining(etag))
            time += 400.milliseconds
            wait.seen(etag, age)
            assertEquals(600.milliseconds, wait.remaining(etag))
            time += 5.seconds
            assertEquals(Duration.ZERO, wait.remaining(etag))
        }
    }

    @Test
    fun `a version that is known to be older can be replaced at once`() {
        wait.seen("etag", 1.seconds)
        assertEquals(Duration.ZERO, wait.remaining("etag"))
        wait.seen("etag", null)
        assertEquals(Duration.ZERO, wait.remaining("etag"))
        wait.seen("other", null)
        wait.seen("other", 2.seconds)
        assertEquals(Duration.ZERO, wait.remaining("other"))
    }

    @Test
    fun `nothing is known about a version that was not seen`() {
        assertEquals(1.seconds, wait.remaining("etag"))
        wait.seen("etag", 9.seconds)
        assertEquals(1.seconds, wait.remaining("other"))
    }
}

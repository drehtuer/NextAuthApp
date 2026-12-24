package de.drehtuer.nextauth.domain.lock

import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class LockTimeTest {
    @ParameterizedTest
    @CsvSource(
        "IMMEDIATELY, 0, true",
        "ONE_MINUTE, 30, false",
        "ONE_MINUTE, 60, true",
        "ONE_MINUTE, 120, true",
        "FIVE_MINUTES, 120, false",
        "FIVE_MINUTES, 300, true",
    )
    fun `the app locks after the chosen time in the background`(time: LockTime, seconds: Int, locks: Boolean) {
        val left = 7.hours
        assertEquals(locks, time.isExceeded(left, now = left + seconds.seconds))
    }

    @Test
    fun `the time is exceeded exactly at its end`() {
        assertEquals(false, LockTime.ONE_MINUTE.isExceeded(0.seconds, 60.seconds - 1.milliseconds))
    }

    @Test
    fun `one minute is the default`() {
        assertEquals(LockTime.ONE_MINUTE, LockTime.DEFAULT)
    }
}

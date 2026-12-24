package de.drehtuer.nextauth.domain.otp

import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.CsvSource

class CodeValidityTest {
    @ParameterizedTest
    @CsvSource(
        "30, 0, 30000",
        "30, 1, 29999",
        "30, 29999, 1",
        "30, 30000, 30000",
        "60, 30000, 30000",
        "60, 60000, 60000",
        "1, 999, 1",
        "300, 299000, 1000",
        "30, -1, 1",
        "30, -30000, 30000",
    )
    fun `the remaining time follows the period of the entry`(period: Int, now: Long, remaining: Long) {
        assertEquals(remaining.milliseconds, validity(period, Instant.fromEpochMilliseconds(now)).remaining)
    }

    @Test
    fun `the code changes exactly when its remaining time ends`() {
        val parameters = parameters(30)
        val now = Instant.fromEpochSeconds(1_000_000_007, 123)
        val end = now + parameters.validityAt(now).remaining
        assertEquals(parameters.codeAt(now), parameters.codeAt(end - 1.nanoseconds))
        assertEquals(30.seconds, parameters.validityAt(end).remaining)
    }

    @ParameterizedTest
    @CsvSource("30, 0, 1.0", "30, 15, 0.5", "60, 15, 0.75")
    fun `the fraction is the part of the period that remains`(period: Int, now: Long, fraction: Float) {
        assertEquals(fraction, validity(period, Instant.fromEpochSeconds(now)).fraction)
    }

    @ParameterizedTest
    @CsvSource("0, 30", "1, 30", "1000, 29", "24999, 6", "25000, 5", "29000, 1", "29999, 1")
    fun `the seconds are rounded up, so that a valid code never shows 0`(now: Long, seconds: Int) {
        assertEquals(seconds, validity(30, Instant.fromEpochMilliseconds(now)).seconds)
    }

    @ParameterizedTest
    @CsvSource(
        "30, 24999, false",
        "30, 25000, true",
        "30, 29999, true",
        "30, 30000, false",
        "5, 0, true",
        "6, 0, false",
    )
    fun `a code expires soon with 5 seconds or less`(period: Int, now: Long, expiresSoon: Boolean) {
        assertEquals(expiresSoon, validity(period, Instant.fromEpochMilliseconds(now)).expiresSoon)
    }

    private fun validity(period: Int, now: Instant) = parameters(period).validityAt(now)

    private fun parameters(period: Int) = OtpParameters(OtpKey(byteArrayOf(1)), period = period)
}

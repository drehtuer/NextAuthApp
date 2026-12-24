package de.drehtuer.nextauth.domain.otp

import kotlin.math.ceil
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.DurationUnit
import kotlin.time.Instant

/** How long a code is still valid: the [remaining] time of its [period]. It is never zero, as the next code follows. */
data class CodeValidity(val remaining: Duration, val period: Duration) {
    /** The part of the period that remains, from 1 down to 0. */
    val fraction: Float get() = (remaining / period).toFloat()

    /** The remaining seconds, rounded up. */
    val seconds: Int get() = ceil(remaining.toDouble(DurationUnit.SECONDS)).toInt()

    val expiresSoon: Boolean get() = remaining <= WARNING_TIME

    private companion object {
        val WARNING_TIME = 5.seconds
    }
}

/** How long the code that is valid at the time [now] remains so. */
fun OtpParameters.validityAt(now: Instant): CodeValidity {
    val elapsed = Math.floorMod(now.epochSeconds, period).seconds + now.nanosecondsOfSecond.nanoseconds
    return CodeValidity(period.seconds - elapsed, period.seconds)
}

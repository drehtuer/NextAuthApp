package de.drehtuer.nextauth.domain.lock

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** How long the app may be in the background before it locks itself. */
enum class LockTime(val duration: Duration) {
    IMMEDIATELY(Duration.ZERO),
    ONE_MINUTE(1.minutes),
    FIVE_MINUTES(5.minutes),
    ;

    /**
     * Whether the app has to be locked at the time [now] if the user left it at the time [left]. Both are the time
     * since the phone was started, which the user cannot set and which goes on while the phone sleeps.
     */
    fun isExceeded(left: Duration, now: Duration): Boolean = now - left >= duration

    companion object {
        val DEFAULT = ONE_MINUTE
    }
}

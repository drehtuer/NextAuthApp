package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.settings.AppSettings
import kotlin.time.Duration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Locks the app after it was in the background for the chosen time. A timer does this, and it is checked again on
 * return, because Android can stop the app in between.
 *
 * @param elapsed the time since the phone was started, which goes on while the phone sleeps
 */
class AutoLock(
    private val lock: LockController,
    private val settings: AppSettings,
    private val scope: CoroutineScope,
    private val elapsed: () -> Duration,
) {
    private var timer: Job? = null
    private var left: Duration? = null

    /** The app is no longer on the screen. */
    fun appLeft() {
        left = elapsed()
        timer = scope.launch {
            delay(settings.current.value.lockTime.duration)
            // A vault that is just being opened or created cannot be locked yet, but as soon as it is open.
            lock.state.collect { check() }
        }
    }

    /** To be called before anything of the app is shown again. */
    fun appReturned() {
        timer?.cancel()
        check()
        left = null
    }

    private fun check() {
        val left = left ?: return
        if (settings.current.value.lockTime.isExceeded(left, elapsed())) lock.lock(LockEvent.BackgroundTimeExceeded)
    }
}

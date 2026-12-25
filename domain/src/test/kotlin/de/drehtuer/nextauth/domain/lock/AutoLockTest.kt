package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AutoLockTest {
    private val phone = FakePhone().apply { store(testVault(), "the passphrase") }
    private val process = phone.Process()

    /** How long the phone has slept, during which timers stand still. */
    private var slept = Duration.ZERO
    private val isLocked get() = process.lock.state.value is LockState.Locked

    private suspend fun TestScope.unlocked(lockTime: LockTime = LockTime.DEFAULT): AutoLock {
        process.settings.update { it.copy(lockTime = lockTime) }
        process.lock.unlock("the passphrase")
        return AutoLock(process.lock, process.settings, backgroundScope) { currentTime.milliseconds + slept }
    }

    private fun TestScope.pass(time: Duration) {
        advanceTimeBy(time)
        runCurrent()
    }

    @Test
    fun `a short switch to another app does not lock`() = runTest {
        val autoLock = unlocked()
        autoLock.appLeft()
        pass(30.seconds)
        autoLock.appReturned()
        // The timer does not go on after the return.
        pass(5.minutes)
        assertEquals(false, isLocked)
    }

    @Test
    fun `locks in the background when the time is up`() = runTest {
        for ((lockTime, before) in mapOf(LockTime.ONE_MINUTE to 59.seconds, LockTime.FIVE_MINUTES to 299.seconds)) {
            unlocked(lockTime).appLeft()
            pass(before)
            assertEquals(false, isLocked)
            pass(1.seconds)
            assertEquals(true, isLocked)
        }
    }

    @Test
    fun `can lock immediately`() = runTest {
        unlocked(LockTime.IMMEDIATELY).appLeft()
        pass(Duration.ZERO)
        assertEquals(true, isLocked)
    }

    @Test
    fun `a vault that is still opening when the time is up is locked at once`() = runTest {
        phone.dispatcher = StandardTestDispatcher(testScheduler)
        val slow = phone.Process()
        slow.settings.update { it.copy(lockTime = LockTime.IMMEDIATELY) }
        val autoLock = AutoLock(slow.lock, slow.settings, backgroundScope) { currentTime.milliseconds }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { slow.lock.unlock("the passphrase") }
        assertIs<LockState.Opening>(slow.lock.state.value)
        autoLock.appLeft()
        pass(1.minutes)
        assertIs<LockState.Locked>(slow.lock.state.value)
        assertNull(slow.lock.session.value)

        // Back in the app, nothing is left of this.
        autoLock.appReturned()
        slow.lock.unlock("the passphrase")
        pass(1.minutes)
        assertIs<LockState.Unlocked>(slow.lock.state.value)
    }

    @Test
    fun `locks on return if the phone has slept`() = runTest {
        val autoLock = unlocked()
        autoLock.appLeft()
        slept = 1.hours
        assertEquals(false, isLocked)
        autoLock.appReturned()
        assertEquals(true, isLocked)
    }

    @Test
    fun `returning without having left does nothing`() = runTest {
        unlocked().appReturned()
        assertEquals(false, isLocked)
    }
}

package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class UnlockAgainTest {
    private val phone = FakePhone().apply { store(testVault(), PASSPHRASE) }
    private val process = phone.Process()
    private val lock = process.lock
    private val again = UnlockAgain(lock, process.access)
    private val pin = QuickUnlockInput.Pin("123456")
    private val wrongPin = QuickUnlockInput.Pin("654321")

    private suspend fun unlockWith(input: QuickUnlockInput?) {
        lock.unlock(PASSPHRASE)
        assertNull(lock.choose(input))
    }

    @Test
    fun `accepts the active method and keeps the vault open`() = runTest {
        for (input in listOf(pin, QuickUnlockInput.Fingerprint)) {
            unlockWith(input)
            val session = lock.session.value
            assertNull(again.check(input))
            assertIs<LockState.Unlocked>(lock.state.value)
            assertEquals(session, lock.session.value)
        }
    }

    @Test
    fun `wrong PINs count as for unlocking, also after locking`() = runTest {
        unlockWith(pin)
        assertEquals(AccessResult.PinRejected(4), again.check(wrongPin))
        assertEquals(4, again.quickUnlock.remainingAttempts)
        lock.lock()
        assertEquals(LockState.Locked(QuickUnlock(QuickUnlockMethod.PIN, 4)), lock.state.value)
        assertEquals(AccessResult.PinRejected(3), lock.unlock(wrongPin))
        assertNull(lock.unlock(pin))
        assertEquals(5, again.quickUnlock.remainingAttempts)
    }

    @Test
    fun `after too many wrong PINs only the passphrase counts, and then the PIN again`() = runTest {
        unlockWith(pin)
        repeat(5) { again.check(wrongPin) }
        assertFalse(again.quickUnlock.isUsable)
        assertEquals(AccessResult.PassphraseNeeded, again.check(pin))
        assertFalse(again.check("another passphrase"))
        assertFalse(again.quickUnlock.isUsable)
        assertTrue(again.check(PASSPHRASE))
        assertTrue(again.quickUnlock.isUsable)
        assertNull(again.check(pin))
    }

    @Test
    fun `a new fingerprint on the phone needs the passphrase`() = runTest {
        unlockWith(QuickUnlockInput.Fingerprint)
        phone.keys.failure = KeyFailure.BIOMETRIC_CHANGED
        assertEquals(AccessResult.BiometricChanged, again.check(QuickUnlockInput.Fingerprint))
        assertEquals(PassphraseReason.NEW_BIOMETRIC, again.quickUnlock.passphraseReason)
    }

    @Test
    fun `while the app is locked, nothing is accepted as the passphrase`() = runTest {
        assertFalse(again.check(PASSPHRASE))
        assertEquals(QuickUnlock(QuickUnlockMethod.NONE), again.quickUnlock)
    }

    private companion object {
        const val PASSPHRASE = "correct horse battery"
    }
}

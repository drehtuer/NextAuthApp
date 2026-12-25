package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.lock.QuickUnlockInput.Fingerprint
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput.Pin
import de.drehtuer.nextauth.domain.settings.Settings
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** Unlocking, locking and removing a vault that is on the phone, by the scenarios of the `app-lock` spec. */
class UnlockTest {
    private val phone = FakePhone().apply { store(testVault(), PASSPHRASE) }
    private var process = phone.Process()
    private val lock get() = process.lock
    private val state get() = lock.state.value

    /** The app after the user has chosen [input] and the app was started again. */
    private suspend fun lockedWith(input: QuickUnlockInput?) {
        lock.unlock(PASSPHRASE)
        val proof = process.unlockAgain.check(PASSPHRASE) as AgainResult.Accepted
        assertNull(process.quickUnlock.choose(input, proof.proof))
        process = phone.Process()
    }

    private fun assertOpen() {
        assertEquals(phone.storedVault(PASSPHRASE), assertNotNull(lock.session.value).vault.value)
        assertTrue(state is LockState.Unlocked)
    }

    @Test
    fun `is locked after the start and opens with the passphrase`() = runTest {
        assertEquals(LockState.Locked(QuickUnlock(QuickUnlockMethod.NONE)), state)
        lock.unlock("another passphrase")
        assertEquals(
            LockState.Locked(QuickUnlock(QuickUnlockMethod.NONE), DecodeProblem.WRONG_PASSPHRASE),
            state,
        )
        assertNull(lock.session.value)
        lock.unlock(PASSPHRASE)
        assertOpen()
        // Nothing happens if the app is already open.
        val session = lock.session.value
        lock.unlock("another passphrase")
        assertEquals(session, lock.session.value)
    }

    @Test
    fun `opens with the chosen method only`() = runTest {
        lockedWith(Fingerprint)
        assertNull(lock.unlock(Fingerprint))
        assertOpen()
        lockedWith(Pin("123456"))
        assertEquals(AccessResult.PassphraseNeeded, lock.unlock(Fingerprint))
        assertNull(lock.unlock(Pin("123456")))
        assertOpen()
        lockedWith(null)
        assertEquals(AccessResult.PassphraseNeeded, lock.unlock(Pin("123456")))
        assertEquals(LockState.Locked(QuickUnlock(QuickUnlockMethod.NONE)), state)
    }

    @Test
    fun `after five wrong PINs only the passphrase opens the app, also after a restart`() = runTest {
        lockedWith(Pin("123456"))
        for (remaining in 4 downTo 1) {
            assertEquals(AccessResult.PinRejected(remaining), lock.unlock(Pin("654321")))
            assertEquals(LockState.Locked(QuickUnlock(QuickUnlockMethod.PIN, remaining)), state)
        }
        process = phone.Process()
        lock.unlock(Pin("654321"))
        val blocked = QuickUnlock(QuickUnlockMethod.PIN, 0, PassphraseReason.TOO_MANY_ATTEMPTS)
        assertEquals(LockState.Locked(blocked), state)
        assertEquals(AccessResult.PassphraseNeeded, lock.unlock(Pin("123456")))
        lock.unlock(PASSPHRASE)
        assertOpen()
        lock.lock()
        assertNull(lock.unlock(Pin("123456")))
    }

    @Test
    fun `a new fingerprint needs the passphrase, and cancelling changes nothing`() = runTest {
        lockedWith(Fingerprint)
        phone.keys.failure = KeyFailure.CANCELLED
        assertEquals(AccessResult.Cancelled, lock.unlock(Fingerprint))
        assertEquals(LockState.Locked(QuickUnlock(QuickUnlockMethod.FINGERPRINT)), state)
        phone.keys.failure = KeyFailure.BIOMETRIC_CHANGED
        assertEquals(AccessResult.BiometricChanged, lock.unlock(Fingerprint))
        phone.keys.failure = null
        assertEquals(AccessResult.PassphraseNeeded, lock.unlock(Fingerprint))
        lock.unlock(PASSPHRASE)
        assertOpen()
    }

    @Test
    fun `the choice is remembered, and a failed one changes nothing`() = runTest {
        assertEquals(KeyFailure.NOT_AVAILABLE, process.quickUnlock.choose(Fingerprint, proof = null))
        lock.unlock(PASSPHRASE)
        phone.keys.failure = KeyFailure.CANCELLED
        assertEquals(KeyFailure.CANCELLED, process.quickUnlock.choose(Fingerprint, proof = null))
        assertFalse(process.quickUnlock.isChosen)
        assertEquals(LockState.Unlocked(QuickUnlock(QuickUnlockMethod.NONE)), state)
        assertNull(process.quickUnlock.choose(null, proof = null))
        assertTrue(process.quickUnlock.isChosen)
        assertTrue(phone.Process().quickUnlock.isChosen)
    }

    @Test
    fun `locking hides the vault at once`() = runTest {
        lock.unlock(PASSPHRASE)
        val session = assertNotNull(lock.session.value)
        lock.lock()
        assertNull(session.vault.value)
        assertNull(lock.session.value)
        assertEquals(LockState.Locked(QuickUnlock(QuickUnlockMethod.NONE)), state)
        lock.lock()
        assertEquals(LockState.Locked(QuickUnlock(QuickUnlockMethod.NONE)), state)
    }

    @Test
    fun `removing leaves the app as after its first start`() = runTest {
        lockedWith(Pin("123456"))
        assertTrue(lock.remove())
        assertEquals(LockState.NoVault, state)
        assertFalse(phone.files.exists())
        assertEquals(emptySet(), phone.keys.methods)
        assertNull(phone.settingsStore.settings)
        assertFalse(process.quickUnlock.isChosen)
        assertEquals(FirstVaultResult.Stored, lock.create("a new passphrase"))
    }

    @Test
    fun `a vault that is open or not completely removed stays`() = runTest {
        phone.settingsStore.settings = Settings(LockTime.FIVE_MINUTES)
        phone.settingsStore.fails = true
        assertFalse(lock.remove())
        assertEquals(LockState.Locked(QuickUnlock(QuickUnlockMethod.NONE)), state)
        phone.settingsStore.fails = false
        lock.unlock(PASSPHRASE)
        assertFalse(lock.remove())
        assertOpen()
    }

    @Test
    fun `a damaged vault can be removed`() = runTest {
        phone.files.vault = "FAKE 0".encodeToByteArray()
        lock.unlock(PASSPHRASE)
        assertEquals(LockState.Locked(QuickUnlock(QuickUnlockMethod.NONE), DecodeProblem.DAMAGED), state)
        assertTrue(lock.remove())
    }

    private companion object {
        const val PASSPHRASE = "the passphrase"
    }
}

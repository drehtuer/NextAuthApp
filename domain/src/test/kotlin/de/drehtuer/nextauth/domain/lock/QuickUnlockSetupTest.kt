package de.drehtuer.nextauth.domain.lock

import de.drehtuer.nextauth.domain.lock.QuickUnlockInput.Fingerprint
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput.Pin
import de.drehtuer.nextauth.domain.vault.testVault
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

/** Whoever holds the unlocked phone cannot give themselves another way in. */
class QuickUnlockSetupTest {
    private val phone = FakePhone().apply { store(testVault(), PASSPHRASE) }
    private val process = phone.Process()
    private val lock = process.lock
    private val setup = process.quickUnlock
    private val method get() = phone.accessStore.data?.method

    private suspend fun proof(input: QuickUnlockInput) =
        assertIs<AgainResult.Accepted>(process.unlockAgain.check(input)).proof

    private suspend fun proof(passphrase: String = PASSPHRASE) =
        assertIs<AgainResult.Accepted>(process.unlockAgain.check(passphrase)).proof

    @Test
    fun `the first choice needs no further unlock`() = runTest {
        assertFalse(setup.needsUnlock)
        lock.unlock(PASSPHRASE)
        assertFalse(setup.needsUnlock)
        assertNull(setup.choose(Pin("123456"), proof = null))
        assertTrue(setup.needsUnlock)
    }

    @Test
    fun `every later choice does, also after the passphrase only was chosen`() = runTest {
        lock.unlock(PASSPHRASE)
        assertNull(setup.choose(null, proof = null))
        assertTrue(setup.needsUnlock)
        assertEquals(KeyFailure.REJECTED, setup.choose(Pin("123456"), proof = null))
        assertNull(method)
        assertNull(setup.choose(Pin("123456"), proof()))
        assertEquals(KeyFailure.REJECTED, setup.choose(Pin("654321"), proof = null))
        assertEquals(KeyFailure.REJECTED, setup.choose(null, proof = null))
        assertNull(setup.choose(Fingerprint, proof(Pin("123456"))))
        assertEquals(QuickUnlockMethod.FINGERPRINT, method)
    }

    @Test
    fun `a lost record of the first choice does not help`() = runTest {
        lock.unlock(PASSPHRASE)
        setup.choose(Pin("123456"), proof = null)
        process.settings.remove()
        assertFalse(setup.isChosen)
        assertEquals(KeyFailure.REJECTED, setup.choose(Pin("654321"), proof = null))
    }

    @Test
    fun `an unlock counts only until the app is locked`() = runTest {
        lock.unlock(PASSPHRASE)
        setup.choose(Pin("123456"), proof = null)
        val old = proof(Pin("123456"))
        lock.lock()
        lock.unlock(PASSPHRASE)
        assertEquals(KeyFailure.REJECTED, setup.choose(Fingerprint, old))
        assertEquals(QuickUnlockMethod.PIN, method)
    }

    @Test
    fun `wrong PINs cannot be made undone with a new PIN`() = runTest {
        lock.unlock(PASSPHRASE)
        setup.choose(Pin("123456"), proof = null)
        repeat(5) { process.unlockAgain.check(Pin("111111")) }
        assertEquals(KeyFailure.REJECTED, setup.choose(Pin("111111"), proof = null))
        assertNull(setup.choose(Pin("654321"), proof()))
    }

    private companion object {
        const val PASSPHRASE = "correct horse battery"
    }
}

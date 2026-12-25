package de.drehtuer.nextauth.ui.lock

import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.PinProblem
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.sync.ServerCopy
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.resumed
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import org.junit.Test

/** What the screen tests do not reach. */
class LockModelsTest {
    private val phone = TestPhone(testVault())

    @Test
    fun `the fingerprint is not asked for while the vault is being removed`() {
        phone.lockWith(QuickUnlockInput.Fingerprint)
        val model = phone.model<UnlockModel>()
        model.removal.ask()
        phone.app.resumed()
        assertEquals(RemovalStep.Warning(ServerCopy.NONE), model.removal.step)
        assertNotNull(phone.lock.state.value as? LockState.Locked)
        model.removal.cancel()
        phone.app.resumed()
        assertNotNull(phone.lock.state.value as? LockState.Unlocked)
        // The model of the screen that was left does nothing any more.
        model.askForFingerprint()
        assertNull(model.rejection)
    }

    @Test
    fun `one confirmation of the PIN is one attempt`() {
        phone.lockWith(QuickUnlockInput.Pin("123456"))
        val model = phone.model<UnlockModel>()
        phone.storage.keys.beforeUnwrap = {
            phone.storage.keys.beforeUnwrap = {}
            model.confirmPin()
        }
        repeat(6) { model.pin.add('1') }
        model.confirmPin()
        assertEquals(AccessResult.PinRejected(4), model.rejection)
    }

    @Test
    fun `every problem has its text`() {
        assertNull(DecodeProblem.WRONG_PASSPHRASE.vaultNotice)
        for (problem in DecodeProblem.entries - DecodeProblem.WRONG_PASSPHRASE) assertNotNull(problem.vaultNotice)
        assertEquals(PinProblem.entries.size, PinProblem.entries.map { it.text }.distinct().size)
        assertEquals(2, QuickUnlockMethod.entries.map(::notSetUpNotice).distinct().size)
        assertEquals(3, QuickUnlockMethod.entries.map(::unavailableNotice).distinct().size)

        assertEquals("Wrong PIN. 1 try left, then you need your passphrase.", AccessResult.PinRejected(1).text)
        for (silent in listOf(
            AccessResult.PinRejected(0),
            AccessResult.NotAvailable,
            AccessResult.BiometricChanged,
            AccessResult.PassphraseNeeded,
            AccessResult.Accepted(emptyList()),
        )) {
            assertNull(silent.text)
        }
        assertEquals(3, ServerCopy.entries.map { it.loss }.distinct().size)
        assertEquals(3, FingerprintSupport.entries.map { it.problemText }.distinct().size)
    }
}

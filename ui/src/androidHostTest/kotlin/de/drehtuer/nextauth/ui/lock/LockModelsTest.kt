package de.drehtuer.nextauth.ui.lock

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import de.drehtuer.nextauth.domain.lock.AccessResult
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.PinProblem
import de.drehtuer.nextauth.domain.lock.QuickUnlock
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.sync.ServerCopy
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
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
        model.askToRemove()
        phone.app.resumed()
        assertEquals(RemovalStep.Warning(ServerCopy.NONE), model.removal)
        assertNotNull(phone.lock.state.value as? LockState.Locked)
        model.cancelRemoval()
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
        model.pin.setTextAndPlaceCursorAtEnd("111111")
        model.confirmPin()
        assertEquals(AccessResult.PinRejected(4), model.rejection)
    }

    @Test
    fun `every problem has its text`() {
        fun locked(problem: DecodeProblem?) = LockState.Locked(QuickUnlock(QuickUnlockMethod.NONE), problem)
        assertNull(locked(null).problemText)
        for (problem in DecodeProblem.entries) assertNotNull(locked(problem).problemText)

        val setup = PinProblem.entries.map { SetupProblem.Pin(it) } + SetupProblem.NotSetUp
        assertEquals(setup.size, setup.map { it.text }.distinct().size)

        assertEquals("Wrong PIN. 1 attempt is left", AccessResult.PinRejected(1).text)
        assertNotNull(AccessResult.NotAvailable.text)
        for (silent in listOf(
            AccessResult.PinRejected(0),
            AccessResult.Cancelled,
            AccessResult.BiometricChanged,
            AccessResult.PassphraseNeeded,
            AccessResult.Accepted(emptyList()),
        )) {
            assertNull(silent.text)
        }
        assertEquals(3, ServerCopy.entries.map { it.removalText }.distinct().size)
        assertEquals(3, FingerprintSupport.entries.map { it.problemText }.distinct().size)
    }
}

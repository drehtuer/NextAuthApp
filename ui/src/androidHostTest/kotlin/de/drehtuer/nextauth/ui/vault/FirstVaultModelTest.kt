package de.drehtuer.nextauth.ui.vault

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.PassphraseProblem
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test

/** The models of the screens for creating and opening the first vault. */
class FirstVaultModelTest {
    private val phone = TestPhone()

    private fun create(passphrase: String = PASSPHRASE, repetition: String = passphrase, confirmed: Boolean = true) =
        phone.run {
            app.open(Screen.CreateVault)
            model<CreateVaultModel>().also {
                it.passphrase.setTextAndPlaceCursorAtEnd(passphrase)
                it.repetition.setTextAndPlaceCursorAtEnd(repetition)
                it.confirm(confirmed)
                it.create()
            }
        }

    private fun open(file: PickedFile, passphrase: String = PASSPHRASE) = phone.run {
        app.vaultFileChosen(file)
        model<OpenVaultModel>().also {
            it.passphrase.setTextAndPlaceCursorAtEnd(passphrase)
            it.open()
        }
    }

    @Test
    fun `creates a vault and goes on with quick unlock`() {
        create()
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
        assertTrue(phone.storedVault().entries.isEmpty())
    }

    @Test
    fun `creates no vault if the passphrase is not accepted`() {
        assertEquals(PassphraseProblem.TOO_SHORT, create("elevenchars").passphraseProblem.current)
        assertEquals(PassphraseProblem.DIFFERENT, create(repetition = "other").passphraseProblem.current)
        val unconfirmed = create(confirmed = false)
        assertNull(unconfirmed.passphraseProblem.current)
        assertTrue(unconfirmed.isConfirmationMissing)
        assertNull(phone.files.vault)
        assertEquals(Screen.CreateVault, phone.screen)
    }

    @Test
    fun `a vault that was not saved can be created again`() {
        phone.files.failure = StoreResult.STORAGE_FULL
        val model = create()
        assertEquals(VaultProblem.NotSaved(isStorageFull = true), model.problem)
        phone.files.failure = null
        model.create()
        assertNull(model.problem)
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
    }

    @Test
    fun `opens a file`() {
        val vault = testVault()
        open(phone.vaultFile(vault))
        assertEquals(vault, phone.storedVault())
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
    }

    @Test
    fun `a file that cannot be opened is not used`() {
        val wrong = open(phone.vaultFile(testVault()), "another passphrase")
        assertEquals(VaultProblem.NotOpened(DecodeProblem.WRONG_PASSPHRASE), wrong.passphraseProblem.current)
        assertNull(wrong.problem)
        assertEquals("another passphrase", wrong.passphrase.text.toString())
        assertEquals(VaultProblem.FileNotReadable, open(PickedFile("gone.kdbx") { null }).problem)
        assertNull(phone.files.vault)
    }

    @Test
    fun `opens the file only once if the user confirms twice`() {
        val content = CompletableDeferred<ByteArray?>()
        var reads = 0
        val file = PickedFile("a.kdbx") {
            reads++
            content.await()
        }
        val model = open(file)
        model.open()
        assertTrue(model.isBusy)
        content.complete(null)
        assertEquals(1, reads)
    }
}

package de.drehtuer.nextauth.ui

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.lock.QuickUnlockSetupModel
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.vault.CreateVaultModel
import de.drehtuer.nextauth.ui.vault.OpenVaultModel
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AppModelTest {
    private val phone = TestPhone()

    @Test
    fun `starts with the first start or locked`() {
        assertEquals(Screen.FirstStart, phone.screen)
        assertEquals(Screen.Unlock(), TestPhone(testVault()).screen)
    }

    @Test
    fun `what was entered is gone after leaving the screen`() {
        phone.app.open(Screen.CreateVault)
        val model = phone.model<CreateVaultModel>()
        // Events that do not fit change nothing.
        phone.app.open(Screen.Settings)
        assertSame(model, phone.model<CreateVaultModel>())
        phone.app.back()
        assertNull(phone.app.shown.value.model)
        phone.app.open(Screen.CreateVault)
        assertNotSame(model, phone.model<CreateVaultModel>())
    }

    @Test
    fun `choosing another file replaces the first one`() {
        phone.app.vaultFileChosen(PickedFile("one.kdbx") { null })
        assertEquals("one.kdbx", phone.model<OpenVaultModel>().fileName)
        phone.app.vaultFileChosen(PickedFile("two.kdbx") { null })
        assertEquals("two.kdbx", phone.model<OpenVaultModel>().fileName)
    }

    @Test
    fun `a file that arrives on another screen is not used`() {
        phone.app.open(Screen.CreateVault)
        phone.app.vaultFileChosen(PickedFile("one.kdbx") { null })
        assertEquals(Screen.CreateVault, phone.screen)
    }

    @Test
    fun `the user cannot leave while the vault is being opened`() {
        val content = CompletableDeferred<ByteArray?>()
        phone.app.vaultFileChosen(PickedFile("one.kdbx") { content.await() })
        val model = phone.model<OpenVaultModel>()
        model.open()
        phone.app.back()
        phone.app.vaultFileChosen(phone.vaultFile(testVault()))
        assertSame(model, phone.model<OpenVaultModel>())

        content.complete(null)
        phone.app.back()
        assertEquals(Screen.FirstStart, phone.screen)
    }

    @Test
    fun `follows the lock`() = runTest {
        val phone = TestPhone(testVault())
        phone.lock.unlock(PASSPHRASE)
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
        phone.model<QuickUnlockSetupModel>().run {
            select(QuickUnlockMethod.NONE)
            confirm()
        }
        assertEquals(Screen.EntryList, phone.screen)
        phone.lock.lock()
        assertEquals(Screen.Unlock(), phone.screen)
        // The question is asked only once.
        phone.lock.unlock(PASSPHRASE)
        assertEquals(Screen.EntryList, phone.screen)
        phone.lock.lock()
        phone.lock.remove()
        assertEquals(Screen.FirstStart, phone.screen)
    }

    @Test
    fun `going back first undoes a step of the screen`() = runTest {
        val phone = TestPhone(testVault())
        phone.lockWith(null)
        phone.lock.unlock(PASSPHRASE)
        assertFalse(phone.app.canGoBack)
        phone.app.open(Screen.Settings)
        phone.app.open(Screen.QuickUnlockSetup(isFirst = false))
        val model = phone.model<QuickUnlockSetupModel>()
        assertEquals(QuickUnlockMethod.NONE, model.active)
        model.run {
            select(QuickUnlockMethod.PIN)
            confirm()
            checkNotNull(asking).run {
                passphrase.setTextAndPlaceCursorAtEnd(PASSPHRASE)
                confirmPassphrase()
            }
        }
        assertTrue(phone.app.canGoBack)
        phone.app.back()
        assertFalse(model.isEnteringPin)
        phone.app.back()
        assertEquals(Screen.Settings, phone.screen)
    }

    @Test
    fun `asks for the fingerprint when the user comes back`() = runTest {
        val phone = TestPhone(testVault())
        // On the other screens, coming back changes nothing.
        phone.app.resumed()
        assertEquals(Screen.Unlock(), phone.screen)
        phone.lockWith(QuickUnlockInput.Fingerprint)
        phone.app.resumed()
        assertEquals(Screen.EntryList, phone.screen)
        phone.app.resumed()
        assertEquals(Screen.EntryList, phone.screen)
    }
}

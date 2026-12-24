package de.drehtuer.nextauth.ui

import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.vault.CreateVaultModel
import de.drehtuer.nextauth.ui.vault.OpenVaultModel
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test

class AppModelTest {
    private val phone = TestPhone()

    @Test
    fun `starts with the first start or locked`() {
        assertEquals(Screen.FirstStart, phone.screen)
        val other = TestPhone()
        other.files.vault = byteArrayOf()
        assertEquals(Screen.Unlock(), other.screen)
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
}

package de.drehtuer.nextauth.ui.scan

import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.entries.EntryListModel
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Test

class ScanModelTest {
    private val phone = TestPhone(testVault()).unlocked()
    private val before = phone.storedVault().entries.size
    private val code = "otpauth://totp/GitHub:bob?secret=JBSWY3DPEHPK3PXP&issuer=GitHub&digits=8"

    private fun scan() = phone.run {
        app.open(Screen.Scan)
        model<ScanModel>()
    }

    @Test
    fun `adds a scanned entry at the top level and shows its code`() {
        scan().seen(listOf(code))
        val added = phone.storedVault().run { entries.last().also { assertEquals(topLevel.id, it.folder) } }
        assertEquals("GitHub" to "bob", added.content.run { provider to account })
        assertEquals(8, added.content.parameters?.digits)
        assertEquals(added.id, phone.model<EntryListModel>().revealed)
    }

    @Test
    fun `scanning goes on after a code that cannot be used`() {
        val model = scan()
        model.seen(emptyList())
        assertNull(model.problem)
        model.seen(listOf("https://example.org"))
        assertEquals(ScanProblem.Unusable(OtpAuthProblem.NOT_OTPAUTH), model.problem)
        model.seen(listOf("otpauth-migration://offline?data=abc"))
        assertEquals(ScanProblem.GoogleExport, model.problem)
        assertEquals(before, phone.storedVault().entries.size)
        model.seen(listOf(code))
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `asks once about a key that is already there, although the camera still sees it`() {
        scan().seen(listOf(code))
        val model = scan()
        model.seen(listOf(code))
        assertEquals("bob", assertNotNull(model.adding.duplicate).content.account)
        model.adding.cancel()
        model.seen(listOf(code))
        assertNull(model.adding.duplicate)
        assertEquals(before + 1, phone.storedVault().entries.size)

        // After another code, it is a new attempt.
        model.seen(listOf("https://example.org"))
        model.seen(listOf(code))
        model.seen(listOf("https://example.com"))
        assertNotNull(model.adding.duplicate)
        model.adding.save()
        assertEquals(before + 2, phone.storedVault().entries.size)
    }

    @Test
    fun `a failure to save is reported and can be repeated`() {
        phone.files.failure = StoreResult.FAILED
        val model = scan()
        model.seen(listOf(code))
        assertNotNull(model.adding.failure)
        assertEquals(Screen.Scan, phone.screen)
        phone.files.failure = null
        model.seen(listOf("https://example.org"))
        assertNotNull(model.adding.failure)
        model.adding.save()
        assertEquals(Screen.EntryList, phone.screen)
        assertEquals(before + 1, phone.storedVault().entries.size)
    }

    @Test
    fun `reads an image like the camera`() {
        val model = scan()
        phone.app.imageChosen { null }
        assertEquals(ScanProblem.UnreadableImage, model.problem)
        phone.app.imageChosen { emptyList() }
        assertEquals(ScanProblem.NothingInImage, model.problem)
        phone.app.imageChosen { listOf(code) }
        assertEquals(before + 1, phone.storedVault().entries.size)
    }

    @Test
    fun `the user cannot leave or start again while an image is read`() {
        val image = CompletableDeferred<List<String>?>()
        val model = scan()
        phone.app.imageChosen { image.await() }
        assertTrue(model.isBusy)
        model.read { error("must not be read") }
        model.seen(listOf(code))
        phone.app.back()
        assertEquals(Screen.Scan, phone.screen)
        image.complete(emptyList())
        assertFalse(model.isBusy)
        phone.app.back()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `an image that was chosen before locking is read once after unlocking`() {
        phone.restart()
        phone.app.imageChosen { emptyList() }
        assertEquals(Screen.Unlock(), phone.screen)
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        assertEquals(Screen.Scan, phone.screen)
        assertEquals(ScanProblem.NothingInImage, phone.model<ScanModel>().problem)
        phone.app.back()
        assertNull(scan().problem)
    }
}

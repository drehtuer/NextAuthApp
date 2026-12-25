package de.drehtuer.nextauth.ui.scan

import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.PicturePoint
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

private fun found(text: String) = FoundCode(text, listOf(PicturePoint(1f, 2f)))

class ScanModelTest {
    private val phone = TestPhone(testVault()).unlocked()
    private val before = phone.storedVault().entries.size
    private val code = "otpauth://totp/GitHub:bob?secret=JBSWY3DPEHPK3PXP&issuer=GitHub&digits=8"

    private fun scan() = phone.run {
        app.open(Screen.Scan)
        model<ScanModel>()
    }

    /** The camera sees a code, and the user taps it. */
    private fun ScanModel.tap(text: String) {
        camera.seen(listOf(found(text)))
        choose(found(text))
    }

    @Test
    fun `adds a scanned entry at the top level and shows its code`() {
        scan().tap(code)
        val added = phone.storedVault().run { entries.last().also { assertEquals(topLevel.id, it.folder) } }
        assertEquals("GitHub" to "bob", added.content.run { provider to account })
        assertEquals(8, added.content.parameters?.digits)
        assertEquals(added.id, phone.model<EntryListModel>().revealed?.entry)
    }

    @Test
    fun `scanning goes on after a code that cannot be used`() {
        val model = scan()
        model.tap("https://example.org")
        assertEquals(ScanProblem.Unusable(OtpAuthProblem.NOT_OTPAUTH, isWebAddress = true), model.problem)
        assertEquals(before, phone.storedVault().entries.size)
        model.tap(code)
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `asks about a key that is already there, each time the user taps it`() {
        scan().tap(code)
        val model = scan()
        repeat(2) {
            model.tap(code)
            assertEquals("bob", assertNotNull(model.adding.duplicate).content.account)
            model.adding.cancel()
        }
        assertEquals(before + 1, phone.storedVault().entries.size)
        model.tap(code)
        model.adding.save()
        assertEquals(before + 2, phone.storedVault().entries.size)
    }

    @Test
    fun `a failure to save is reported and can be repeated`() {
        phone.files.failure = StoreResult.FAILED
        val model = scan()
        model.tap(code)
        assertNotNull(model.adding.failure)
        assertEquals(Screen.Scan, phone.screen)
        phone.files.failure = null
        model.camera.seen(listOf(found("https://example.org")))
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
        model.tap(code)
        phone.app.back()
        assertEquals(Screen.Scan, phone.screen)
        image.complete(emptyList())
        assertFalse(model.isBusy)
        phone.app.back()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `an image that is read at once also leads to its screen`() {
        phone.app.imageChosen { listOf(code) }
        assertEquals(Screen.EntryList, phone.screen)
        assertEquals(before + 1, phone.storedVault().entries.size)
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

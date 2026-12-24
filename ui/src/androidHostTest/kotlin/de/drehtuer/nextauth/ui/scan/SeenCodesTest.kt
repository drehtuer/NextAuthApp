package de.drehtuer.nextauth.ui.scan

import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.PicturePoint
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Test

class SeenCodesTest {
    private val phone = TestPhone(testVault()).unlocked()
    private val time = TestTimeSource()

    private fun found(text: String) = FoundCode(text, listOf(PicturePoint(1f, 2f)))

    private fun scan() = phone.run {
        app.open(Screen.Scan)
        model<ScanModel>()
    }

    @Test
    fun `seeing a code adds nothing before the user taps it`() {
        val model = scan()
        model.seen(listOf(found("otpauth://totp/a?secret=JBSWY3DPEHPK3PXP"), found("https://example.org")))
        assertEquals(2, model.codes.size)
        assertEquals(testVault().entries.size, phone.storedVault().entries.size)
        assertNull(model.problem)
        assertEquals(Screen.Scan, phone.screen)
    }

    @Test
    fun `a code stays for a moment if the camera does not recognise it`() {
        val time = TestTimeSource()
        val model = ScanModel(scan().adding, CoroutineScope(Dispatchers.Unconfined), time)
        val moved = found("a").moved { it.copy(x = it.x + 5) }
        model.seen(listOf(found("a"), found("b")))
        time += 500.milliseconds
        model.seen(listOf(moved))
        assertEquals(listOf(found("b"), moved), model.codes)
        time += 500.milliseconds
        model.seen(emptyList())
        assertEquals(listOf(moved), model.codes)
        time += 500.milliseconds
        model.seen(emptyList())
        assertEquals(emptyList(), model.codes)
    }
}

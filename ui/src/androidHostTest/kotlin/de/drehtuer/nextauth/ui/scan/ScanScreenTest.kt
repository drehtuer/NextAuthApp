package de.drehtuer.nextauth.ui.scan

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.qr.FoundCode
import de.drehtuer.nextauth.domain.qr.PicturePoint
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Scanning by the scenarios of the `entry-import` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ScanScreenTest {
    private val phone = TestPhone(testVault()).unlocked()
    private val code = "otpauth://totp/GitHub:bob?secret=JBSWY3DPEHPK3PXP&issuer=GitHub"

    private fun onScreen(test: ComposeUiTest.() -> Unit) {
        assertEquals(emptyList(), phone.requests)
        phone.app.open(Screen.Scan)
        showApp(phone, test)
    }

    /** Shows a QR code to the camera and taps it. */
    private fun ComposeUiTest.see(text: String) {
        val corners = listOf(10f to 10f, 110f to 10f, 110f to 110f, 10f to 110f).map { (x, y) -> PicturePoint(x, y) }
        runOnIdle { phone.showToCamera(listOf(FoundCode(text, corners))) }
        // The one before stays for a moment.
        onAllNodesWithContentDescription("Use this QR code").onLast().performClick()
        waitForIdle()
    }

    @Test
    fun `asks for the camera once, and scans with it`() = onScreen {
        onNodeWithText("Camera picture").assertIsDisplayed()
        assertEquals(listOf("camera"), phone.requests)
        see("https://example.org")
        onNodeWithText("This is not an authenticator code").assertExists()
        see(code)
        assertEquals(Screen.EntryList, phone.screen)
        onNodeWithContentDescription("Copy the code").assertIsDisplayed()
        onNodeWithText("GitHub added. Enter this code on the website.").assertIsDisplayed()
    }

    @Test
    fun `does not ask if the camera is already allowed`() {
        phone.cameraAccess.value = CameraAccess.ALLOWED
        onScreen { onNodeWithText("Camera picture").assertIsDisplayed() }
        assertEquals(emptyList(), phone.requests)
    }

    @Test
    fun `without the camera, explains how to allow it and offers other ways`() {
        phone.cameraAnswer = CameraAccess.DENIED
        onScreen {
            onNodeWithText("The app may not use the camera", substring = true).assertIsDisplayed()
            click("Open the settings")
            click("Choose an image with a QR code")
            assertEquals(listOf("camera", "settings", "image"), phone.requests)
            phone.cameraAccess.value = CameraAccess.ALLOWED
            waitForIdle()
            onNodeWithText("Camera picture").assertExists()
            click("Type the key")
            assertEquals(Screen.ManualEntry, phone.screen)
        }
    }

    @Test
    fun `says if the camera does not work`() {
        phone.cameraAnswer = CameraAccess.BROKEN
        onScreen { onNodeWithText("The camera cannot be used", substring = true).assertIsDisplayed() }
    }

    @Test
    fun `names the existing entry with the same key`() = onScreen {
        see(code)
        phone.app.open(Screen.Scan)
        waitForIdle()
        see(code)
        onNodeWithText("already an entry with this key: GitHub, bob", substring = true).assertIsDisplayed()
        onNodeWithText("Add another one").performClick()
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `reports that saving failed and tries again`() = onScreen {
        phone.files.failure = StoreResult.STORAGE_FULL
        see(code)
        onNodeWithText("Not saved, because the storage is full", substring = true).assertExists()
        phone.files.failure = null
        click("Save again")
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `every problem has a text`() {
        val problems = OtpAuthProblem.entries.map(ScanProblem::Unusable) +
            listOf(ScanProblem.GoogleExport, ScanProblem.NothingInImage, ScanProblem.UnreadableImage)
        assertTrue(problems.all { it.text.isNotBlank() })
        assertEquals("Counter-based codes are not supported", OtpAuthProblem.COUNTER_BASED.text)
    }
}

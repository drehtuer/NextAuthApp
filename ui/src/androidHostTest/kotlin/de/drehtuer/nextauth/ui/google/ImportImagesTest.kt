package de.drehtuer.nextauth.ui.google

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.entries.tapText
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.scan.CameraAccess
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Images of an export, and codes that come from the screen for scanning. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ImportImagesTest {
    private val phone = TestPhone(testVault()).unlocked()

    private fun ComposeUiTest.assertRead(number: String) = onNodeWithText("$number codes read").assertExists()

    private fun ComposeUiTest.imagesWith(vararg texts: String) {
        runOnIdle { phone.app.imageChosen { texts.toList() } }
        waitForIdle()
    }

    @Test
    fun `reads images without the camera, also together with it`() = phone.onImport {
        press("Choose images")
        assertEquals(listOf("images"), phone.requests)
        imagesWith()
        onNodeWithText("There is no QR code in this image").assertExists()
        runOnIdle { phone.app.imageChosen { null } }
        onNodeWithText("This image cannot be read").assertExists()
        imagesWith(oneOfThree(2), oneOfThree(0))
        assertRead("2 of 3")
        onNodeWithText("This image cannot be read").assertDoesNotExist()
        onNodeWithText("Camera picture").assertDoesNotExist()
        assertEquals(listOf("images"), phone.requests)
        press("Choose images")
        press("Scan the codes")
        assertEquals(listOf("images", "images", "camera"), phone.requests)
        scan(phone, oneOfThree(1))
        onNodeWithText("3 entries found").assertIsDisplayed()
    }

    @Test
    fun `the camera is there at once if it is allowed`() {
        phone.cameraAccess.value = CameraAccess.ALLOWED
        phone.onImport {
            onNodeWithText("Camera picture").assertDoesNotExist()
            imagesWith(oneOfThree(2))
            onNodeWithText("Camera picture").assertExists()
        }
        assertEquals(emptyList(), phone.requests)
    }

    @Test
    fun `without the camera, images still work`() {
        phone.cameraAnswer = CameraAccess.DENIED
        phone.onImport {
            press("Scan the codes")
            onNodeWithText("NextAuth may not use the camera").assertIsDisplayed()
            runOnIdle { phone.cameraAccess.value = CameraAccess.BROKEN }
            onNodeWithText("The camera does not work").assertIsDisplayed()
            onNodeWithText("Choose images of the codes.").assertExists()
            onNodeWithText("Choose images").assertExists()
            onNodeWithText("The order does not matter.", substring = true).assertDoesNotExist()
            imagesWith(oneOfThree(0))
            assertRead("1 of 3")
            onNodeWithText("Choose images of the other codes. The order does not matter.").assertExists()
        }
    }

    @Test
    fun `an export in front of the scanner or in a single image leads to the import`() = phone.run {
        app.open(Screen.Scan)
        showApp(this) {
            onNodeWithText("Camera picture").assertExists()
            scan(phone, oneOfThree(0))
            assertEquals(Screen.GoogleImport, phone.screen)
            assertRead("1 of 3")
            onNodeWithText("Camera picture").assertExists()
            runOnIdle { phone.app.back() }
            tapText("Stop")
            runOnIdle { phone.app.imageChosen { listOf(codeOf(entryOf("GitHub"))) } }
            assertEquals(Screen.GoogleImport, phone.screen)
            onNodeWithText("1 entry found").assertIsDisplayed()
        }
    }

    @Test
    fun `a damaged code of an export is reported`() {
        phone.app.imageChosen { listOf("otpauth-migration://offline?data=!") }
        assertEquals(Screen.GoogleImport, phone.screen)
        showApp(phone) {
            onNodeWithText("This code is not part of an export").assertExists()
            onNodeWithText("Bring your codes from Google Authenticator").assertExists()
        }
    }

    @Test
    fun `the user cannot leave while images are read`() {
        val image = CompletableDeferred<List<String>?>()
        phone.app.open(Screen.GoogleImport)
        val model = phone.model<ImportModel>()
        phone.app.imageChosen { image.await() }
        assertTrue(model.isBusy)
        model.read { error("must not be read") }
        phone.app.back()
        assertEquals(Screen.GoogleImport, phone.screen)
        image.complete(listOf(oneOfThree(0)))
        assertFalse(model.isBusy)
        assertEquals(1, model.reading.export?.read)
    }
}

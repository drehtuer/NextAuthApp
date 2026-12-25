package de.drehtuer.nextauth.ui.details

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.qr.QrPattern
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Showing the key by the scenarios of the `entry-organisation` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShowKeyTest {
    private val phone = TestPhone(testVault()).unlocked()

    private fun details(test: ComposeUiTest.() -> Unit) {
        val entry = phone.storedVault().entries.single { it.content.provider == "Example" }
        phone.app.open(Screen.EntryDetails(entry.id.toString()))
        showApp(phone, test)
    }

    @Test
    fun `shows the key only after the passphrase was entered`() = details {
        click("Show the key")
        onNodeWithText("Passphrase").performTextInput("wrong")
        onNodeWithText("Unlock").performClick()
        onNodeWithText("Wrong passphrase").assertExists()
        onNodeWithText("Key").assertDoesNotExist()
        onNodeWithText("Passphrase").performTextReplacement(PASSPHRASE)
        onNodeWithText("Unlock").performClick()
        waitForIdle()
        onNodeWithText("MEQG 2YLE", substring = true).assertExists()
        onNodeWithContentDescription("QR code with the key").performScrollTo().assertIsDisplayed()
        assertTrue(phone.qrTexts.single().startsWith("otpauth://totp/Example:alice?secret=MEQG2YLE"))

        // It is hidden again when the user leaves the app.
        phone.app.left()
        waitForIdle()
        onNodeWithText("Key").assertDoesNotExist()
    }

    @Test
    fun `the PIN shows the key as well, and too many wrong ones need the passphrase`() {
        phone.lockWith(QuickUnlockInput.Pin("246813"))
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        details {
            click("Show the key")
            onNodeWithText("PIN").performTextInput("111111")
            onNodeWithText("Unlock").performClick()
            onNodeWithText("Wrong PIN. 4 attempts are left").assertExists()
            onNodeWithText("PIN").performTextInput("246813")
            onNodeWithText("Unlock").performClick()
            waitForIdle()
            onNodeWithText("Key").assertExists()
            onNodeWithContentDescription("Back").performClick()
            onNodeWithText("Key").assertDoesNotExist()

            click("Show the key")
            repeat(5) {
                onNodeWithText("PIN").performTextInput("111111")
                onNodeWithText("Unlock").performClick()
            }
            onNodeWithText("The PIN was wrong 5 times", substring = true).assertExists()
            onNodeWithText("Passphrase").assertExists()
        }
    }

    @Test
    fun `asks for the fingerprint at once, and the passphrase works instead`() {
        phone.lockWith(QuickUnlockInput.Fingerprint)
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        details {
            phone.storage.keys.failure = KeyFailure.CANCELLED
            click("Show the key")
            onNodeWithText("Unlock again").assertExists()
            onNodeWithText("Use the passphrase instead").performClick()
            onNodeWithText("Passphrase").assertExists()
            onNodeWithText("Cancel").performClick()
            onNodeWithText("Unlock again").assertDoesNotExist()
            phone.storage.keys.failure = null
            click("Show the key")
            waitForIdle()
            onNodeWithText("Key").assertExists()
        }
    }

    @Test
    fun `the QR code is dark on a light ground, with a margin`() = runComposeUiTest {
        // Only the square in the middle of the second row is dark.
        val pattern = QrPattern(3, BooleanArray(9) { it == 4 })
        setContent { Box(Modifier.size(220.dp).testTag("code")) { QrCode(pattern) } }
        val pixels = onNodeWithTag("code").captureToImage().toPixelMap()
        val square = pixels.width / 11

        // The title bar of the test window covers the first rows.
        fun colourAt(column: Int, row: Int) = pixels[column * square + square / 2, row * square + square / 2]
        assertEquals(Color.Black, colourAt(5, 5))
        for ((column, row) in listOf(10 to 10, 4 to 4, 3 to 5, 5 to 7)) assertEquals(Color.White, colourAt(column, row))
    }
}

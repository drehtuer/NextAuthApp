package de.drehtuer.nextauth.ui.lock

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.vault.DecodeProblem
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.enterPin
import de.drehtuer.nextauth.ui.left
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.resumed
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Unlocking by the scenarios of the `app-lock` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class UnlockScreenTest {
    private val phone = TestPhone(testVault())

    @Test
    fun `without quick unlock, the passphrase opens the app`() {
        phone.lockWith(null)
        showApp(phone) {
            onNodeWithText("Use the", substring = true).assertDoesNotExist()
            onNodeWithText("Unlock").assertIsNotEnabled()
            onNodeWithText("Passphrase").assertIsFocused().performTextInput("another passphrase")
            click("Unlock")
            assertShown("Wrong passphrase. You can try as often as you need.")
            onNodeWithText("Passphrase").performTextReplacement(PASSPHRASE)
            onNodeWithText("Wrong passphrase", substring = true, useUnmergedTree = true).assertDoesNotExist()
            onNodeWithText("Passphrase").performImeAction()
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `what was typed is gone when the user has left the app`() {
        phone.lockWith(QuickUnlockInput.Pin("123456"))
        showApp(phone) {
            click("1")
            phone.app.left()
            waitForIdle()
            onNodeWithContentDescription("0 digits entered").assertIsDisplayed()
            click("Use the passphrase")
            onNodeWithText("Passphrase").performTextInput("correct horse batery")
            phone.app.left()
            waitForIdle()
            onNodeWithText("Unlock").assertIsNotEnabled()
            assertEquals("", phone.model<UnlockModel>().passphrase.text.toString())
        }
    }

    @Test
    fun `the PIN opens the app, and a wrong one tells how many attempts are left`() {
        phone.lockWith(QuickUnlockInput.Pin("123456"))
        showApp(phone) {
            onNodeWithText("Enter your PIN").assertIsDisplayed()
            enterPin("111111")
            onNodeWithText("Wrong PIN. 4 tries left.").assertIsDisplayed()
            onNodeWithContentDescription("0 digits entered").assertIsDisplayed()
            click("1")
            onNodeWithText("Wrong PIN", substring = true).assertDoesNotExist()
            enterPin("23456")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `after the fifth wrong PIN, only the passphrase is accepted`() {
        phone.lockWith(QuickUnlockInput.Pin("123456"))
        showApp(phone) {
            repeat(5) { enterPin("111111") }
            onNodeWithText("Enter your passphrase once").assertIsDisplayed()
            onNodeWithText("5 wrong PINs were entered", substring = true).assertIsDisplayed()
            onNodeWithText("Enter your PIN").assertDoesNotExist()
            onNodeWithText("Use the PIN").assertDoesNotExist()
            onNodeWithText("Passphrase").performTextInput(PASSPHRASE)
            click("Unlock")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `after cancelling the fingerprint, the user can try again or use the passphrase`() {
        phone.lockWith(QuickUnlockInput.Fingerprint)
        phone.storage.keys.failure = KeyFailure.CANCELLED
        showApp(phone) {
            phone.app.resumed()
            click("Unlock with fingerprint")
            assertEquals(Screen.Unlock(), phone.screen)
            onNodeWithText("No fingerprint recognised. Try again, or use your passphrase.").assertIsDisplayed()
            click("Use the passphrase")
            onNodeWithText("Passphrase").assertIsDisplayed()
            phone.storage.keys.failure = KeyFailure.REJECTED
            click("Use the fingerprint")
            onNodeWithText("No fingerprint recognised", substring = true).assertIsDisplayed()
            phone.storage.keys.failure = null
            click("Unlock with fingerprint")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `if the phone cannot check the fingerprint, the app asks for the passphrase`() {
        phone.lockWith(QuickUnlockInput.Fingerprint)
        phone.storage.keys.failure = KeyFailure.NOT_AVAILABLE
        showApp(phone) {
            phone.app.resumed()
            waitForIdle()
            onNodeWithText("The fingerprint does not work right now").assertIsDisplayed()
            onNodeWithText("Passphrase").assertIsDisplayed()
            phone.storage.keys.failure = null
            click("Try the fingerprint again")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `after a fingerprint was added, the app explains why it needs the passphrase`() {
        phone.lockWith(QuickUnlockInput.Fingerprint)
        phone.storage.keys.failure = KeyFailure.BIOMETRIC_CHANGED
        showApp(phone) {
            phone.app.resumed()
            waitForIdle()
            onNodeWithText("A new fingerprint was added to this phone", substring = true).assertIsDisplayed()
            onNodeWithText("Use the fingerprint").assertDoesNotExist()
            onNodeWithText("Passphrase").performTextInput(PASSPHRASE)
            click("Unlock")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `a vault that needs too much memory is not called damaged`() {
        phone.lockWith(null)
        phone.storage.codec.failure = DecodeProblem.TOO_MUCH_MEMORY
        showApp(phone) {
            onNodeWithText("Passphrase").performTextInput(PASSPHRASE)
            click("Unlock")
            onNodeWithText("This file needs too much memory").assertIsDisplayed()
            onNodeWithText("Remove it from this phone").assertIsDisplayed()
            phone.storage.codec.failure = null
            click("Try again")
            click("Unlock")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    @Config(fontScale = 2f)
    fun `with a large font, everything can be reached`() {
        phone.lockWith(QuickUnlockInput.Pin("123456"))
        showApp(phone) {
            enterPin("123456")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    private fun ComposeUiTest.assertShown(text: String) =
        onNodeWithText(text, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
}

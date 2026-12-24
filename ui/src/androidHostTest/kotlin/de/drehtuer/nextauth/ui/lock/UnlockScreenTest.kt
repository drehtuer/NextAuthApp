package de.drehtuer.nextauth.ui.lock

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Unlocking by the scenarios of the `app-lock` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class UnlockScreenTest {
    private val phone = TestPhone(testVault())

    @Test
    fun `without quick unlock, the passphrase opens the app`() {
        phone.lockWith(null)
        showApp(phone) {
            onNodeWithText("instead", substring = true).assertDoesNotExist()
            onNodeWithText("Passphrase").assertIsFocused().performTextInput("another passphrase")
            click("Unlock")
            onNodeWithText("Wrong passphrase").performScrollTo().assertIsDisplayed()
            onNodeWithText("Passphrase").performTextReplacement(PASSPHRASE)
            onNodeWithText("Passphrase").performImeAction()
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `the PIN opens the app, and a wrong one tells how many attempts are left`() {
        phone.lockWith(QuickUnlockInput.Pin("123456"))
        showApp(phone) {
            onNodeWithText("PIN").assertIsFocused().performTextInput("111111")
            click("Unlock")
            onNodeWithText("Wrong PIN. 4 attempts are left").performScrollTo().assertIsDisplayed()
            // The field is empty again.
            onNodeWithText("PIN").performTextInput("123456")
            onNodeWithText("PIN").performImeAction()
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `after the fifth wrong PIN, only the passphrase is accepted`() {
        phone.lockWith(QuickUnlockInput.Pin("123456"))
        showApp(phone) {
            repeat(5) {
                onNodeWithText("PIN").performTextInput("111111")
                click("Unlock")
            }
            onNodeWithText("The PIN was wrong 5 times", substring = true).performScrollTo().assertIsDisplayed()
            onNodeWithText("PIN").assertDoesNotExist()
            onNodeWithText("instead", substring = true).assertDoesNotExist()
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
            click("Use the fingerprint")
            assertEquals(Screen.Unlock(), phone.screen)
            click("Use the passphrase instead")
            onNodeWithText("Passphrase").assertIsDisplayed()
            phone.storage.keys.failure = KeyFailure.REJECTED
            click("Use the fingerprint instead")
            onNodeWithText("The fingerprint was not recognised").performScrollTo().assertIsDisplayed()
            phone.storage.keys.failure = null
            click("Use the fingerprint")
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
            onNodeWithText("The fingerprints of this phone have changed", substring = true).assertIsDisplayed()
            onNodeWithText("Use the fingerprint").assertDoesNotExist()
            onNodeWithText("Passphrase").performTextInput(PASSPHRASE)
            click("Unlock")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }
}

package de.drehtuer.nextauth.ui.lock

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import de.drehtuer.nextauth.domain.lock.FingerprintSupport
import de.drehtuer.nextauth.domain.lock.KeyFailure
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockMethod
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.resumed
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class QuickUnlockSetupTest {
    private val phone = TestPhone(testVault())
    private val method get() = phone.storage.accessStore.data?.method

    /** The choice after the vault was opened for the first time. */
    private fun atFirstStart(test: ComposeUiTest.() -> Unit) {
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        showApp(phone, test)
    }

    @Test
    fun `the user can choose the fingerprint`() = atFirstStart {
        // Until the user has chosen, there is no way back.
        onNodeWithContentDescription("Back").assertDoesNotExist()
        onNodeWithText("Fingerprint").assertIsSelected()
        click("Use the fingerprint")
        waitForIdle()
        assertEquals(QuickUnlockMethod.FINGERPRINT, method)
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `without a usable fingerprint, the reason is named and the PIN is offered`() {
        phone.storage.fingerprint = FingerprintSupport.NOT_ENROLLED
        atFirstStart {
            onNodeWithText("no fingerprint is set up", substring = true).assertIsDisplayed()
            onNodeWithText("Fingerprint").assertIsNotEnabled()
            onNodeWithText("PIN").assertIsSelected()
            onNodeWithText("Choose a PIN").assertExists()
            // The user adds one in the phone's settings and comes back.
            phone.storage.fingerprint = FingerprintSupport.AVAILABLE
            phone.app.resumed()
            waitForIdle()
            onNodeWithText("no fingerprint is set up", substring = true).assertDoesNotExist()
            click("Fingerprint")
            onNodeWithText("Use the fingerprint").assertExists()
        }
    }

    @Test
    fun `a PIN has at least 6 digits and is entered twice`() = atFirstStart {
        click("PIN")
        click("Choose a PIN")
        onNodeWithText("PIN").assertIsFocused().performTextInput("12345")
        onNodeWithText("Use this PIN").assertIsNotEnabled()
        onNodeWithText("Repeat the PIN").performTextInput("1")
        click("Use this PIN")
        onNodeWithText("Use at least 6 digits", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        onNodeWithText("PIN").performTextInput("6")
        onNodeWithText("Repeat the PIN").performTextInput("654321")
        click("Use this PIN")
        onNodeWithText("The two PINs are different", useUnmergedTree = true).performScrollTo().assertIsDisplayed()

        // Going back forgets what was entered.
        onNodeWithContentDescription("Back").performClick()
        click("PIN")
        click("Choose a PIN")
        onNodeWithText("PIN").performTextInput("123456")
        onNodeWithText("Repeat the PIN").performTextInput("123456")
        onNodeWithText("Repeat the PIN").performImeAction()
        waitForIdle()
        assertEquals(QuickUnlockMethod.PIN, method)
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `changing the method in the settings marks the active one and leads back`() {
        phone.lockWith(QuickUnlockInput.Fingerprint)
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        phone.app.open(Screen.Settings)
        phone.app.open(Screen.QuickUnlockSetup(isFirst = false))
        showApp(phone) {
            onNodeWithText("Fast and safe. Active now.").assertIsDisplayed()
            onNodeWithContentDescription("Back").assertIsDisplayed()
            click("Passphrase only")
            click("Use only the passphrase")
            waitForIdle()
            assertEquals(null, method)
            assertEquals(Screen.Settings, phone.screen)
        }
    }

    @Test
    fun `if it was not set up, the user can choose again`() {
        phone.storage.keys.failure = KeyFailure.CANCELLED
        atFirstStart {
            click("Use the fingerprint")
            onNodeWithText("The fingerprint was not set up").performScrollTo().assertIsDisplayed()
            assertFalse(phone.quickUnlock.isChosen)
            click("Passphrase only")
            click("Use only the passphrase")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `a PIN that was not stored can be confirmed again`() = atFirstStart {
        click("PIN")
        click("Choose a PIN")
        onNodeWithText("PIN").performTextInput("123456")
        onNodeWithText("Repeat the PIN").performTextInput("123456")
        phone.storage.keys.failure = KeyFailure.NOT_AVAILABLE
        click("Use this PIN")
        onNodeWithText("Not saved. Nothing has changed.").assertIsDisplayed()
        phone.storage.keys.failure = null
        click("Use this PIN")
        waitForIdle()
        assertEquals(QuickUnlockMethod.PIN, method)
    }
}

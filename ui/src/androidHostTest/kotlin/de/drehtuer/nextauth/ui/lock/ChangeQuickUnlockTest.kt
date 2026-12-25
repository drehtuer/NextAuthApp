package de.drehtuer.nextauth.ui.lock

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.enterPin
import de.drehtuer.nextauth.ui.left
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Changing the method for quick unlock in the settings. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ChangeQuickUnlockTest {
    private val phone = TestPhone(testVault())
    private val method get() = phone.storage.accessStore.data?.method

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
            // The fake fingerprint is recognised at once.
            waitForIdle()
            assertEquals(null, method)
            assertEquals(Screen.Settings, phone.screen)
        }
    }

    /** The unlocked app, in which the user wants to change from the PIN to another one. */
    private fun changingPin(test: ComposeUiTest.() -> Unit) {
        phone.lockWith(QuickUnlockInput.Pin("246813"))
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        phone.app.open(Screen.Settings)
        phone.app.open(Screen.QuickUnlockSetup(isFirst = false))
        showApp(phone) {
            click("Choose a PIN")
            test()
        }
    }

    @Test
    fun `whoever holds the unlocked phone cannot set another PIN`() = changingPin {
        onNodeWithText("Unlock to change this").assertIsDisplayed()
        repeat(5) { enterPin("111111") }
        onNodeWithText("5 wrong PINs were entered", substring = true).assertExists()
        onNodeWithText("Cancel").performClick()
        onNodeWithText("Unlock to change this").assertDoesNotExist()
        onNodeWithText("Use this PIN").assertDoesNotExist()
    }

    @Test
    fun `after unlocking again, the user can set another PIN`() = changingPin {
        enterPin("246813")
        waitForIdle()
        onNodeWithText("Unlock to change this").assertDoesNotExist()
        onNodeWithText("PIN").performTextInput("123456")
        onNodeWithText("Repeat the PIN").performTextInput("123456")
        click("Use this PIN")
        waitForIdle()
        assertEquals(Screen.Settings, phone.screen)
        phone.lock.lock()
        assertEquals(null, runBlocking { phone.lock.unlock(QuickUnlockInput.Pin("123456")) })
    }

    @Test
    fun `leaving the app asks again`() = changingPin {
        phone.app.left()
        waitForIdle()
        onNodeWithText("Unlock to change this").assertDoesNotExist()
        click("Choose a PIN")
        enterPin("246813")
        waitForIdle()
        onNodeWithText("Use this PIN").assertExists()
        phone.app.left()
        waitForIdle()
        onNodeWithText("Use this PIN").assertDoesNotExist()
        click("Choose a PIN")
        onNodeWithText("Unlock to change this").assertIsDisplayed()
    }
}

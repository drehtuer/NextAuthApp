package de.drehtuer.nextauth.ui.vault

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Why there is no vault, and what the user can do. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class FirstVaultProblemsTest {
    private val phone = TestPhone()
    private val first = "Passphrase"
    private val second = "Repeat the passphrase"
    private val ofFile = "Passphrase of this file"

    private fun onPhone(test: ComposeUiTest.() -> Unit) = showApp(phone, test)

    @Test
    fun `names the problems of a new passphrase until it is changed`() = onPhone {
        click("Create a new vault")
        onNodeWithText("Create the vault").assertIsNotEnabled()
        onNodeWithText(first).performTextInput("a short üne")
        onNodeWithText(second).performTextInput("another")
        click("Create the vault")
        assertShown("Too short: 11 of at least 12 characters")
        onNodeWithText(first).performTextInput("!")
        onNodeWithText("Too short", substring = true, useUnmergedTree = true).assertDoesNotExist()
        click("Create the vault")
        assertShown("The two passphrases are different")
        assertNull(phone.files.vault)
    }

    @Test
    fun `says why the vault was not saved and tries again`() = onPhone {
        click("Create a new vault")
        onNodeWithText(first).performTextInput(PASSPHRASE)
        onNodeWithText(second).performTextInput(PASSPHRASE)
        click("I have stored it outside this phone")
        phone.files.failure = StoreResult.STORAGE_FULL
        click("Create the vault")
        assertShown("The vault was not saved")
        assertShown("The phone’s storage is full. Free some space and try again.")
        phone.files.failure = null
        click("Try again")
        waitForIdle()
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
    }

    @Test
    fun `an opened file that was not saved can be tried again`() {
        phone.app.vaultFileChosen(phone.vaultFile(testVault()))
        phone.files.failure = StoreResult.FAILED
        onPhone {
            onNodeWithText(ofFile).performTextInput(PASSPHRASE)
            click("Open")
            assertShown("The phone could not write the file. Try again.")
            phone.files.failure = null
            click("Try again")
            waitForIdle()
            assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
        }
    }

    private fun ComposeUiTest.assertShown(text: String) =
        onNodeWithText(text, useUnmergedTree = true).performScrollTo().assertIsDisplayed()
}

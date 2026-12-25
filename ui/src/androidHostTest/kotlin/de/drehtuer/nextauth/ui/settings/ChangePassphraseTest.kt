package de.drehtuer.nextauth.ui.settings

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.lock.LockState
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val NEW = "four other random words"

/** Changing the passphrase by the scenarios of the `vault` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ChangePassphraseTest {
    private val phone = TestPhone(testVault()).unlocked()

    private fun change(test: ComposeUiTest.() -> Unit) {
        phone.app.open(Screen.Settings)
        phone.app.open(Screen.ChangePassphrase)
        showApp(phone, test)
    }

    private fun ComposeUiTest.enter(label: String, text: String) =
        onNodeWithText(label).performScrollTo().performTextReplacement(text)

    private fun ComposeUiTest.fill(current: String = PASSPHRASE, new: String = NEW, repetition: String = new) {
        enter("Current passphrase", current)
        enter("New passphrase", new)
        enter("Repeat the new passphrase", repetition)
    }

    @Test
    fun `the vault opens only with the new passphrase, and quick unlock still works`() {
        val pin = QuickUnlockInput.Pin("135790")
        phone.lockWith(pin)
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        val vault = phone.storedVault()
        change {
            onNodeWithText("Nobody can reset this passphrase").assertExists()
            fill()
            click("I have stored it outside this phone")
            click("Change it")
            waitForIdle()
            onNodeWithText("Your passphrase is changed").assertExists()
            onNodeWithText("Older copies keep the old passphrase").assertExists()
            onNodeWithContentDescription("Back").assertDoesNotExist()
            assertEquals(vault, phone.storedVault(NEW))
            click("Done")
            waitForIdle()
            assertEquals(Screen.Settings, phone.screen)
        }
        phone.app.lock()
        runBlocking { assertNull(phone.lock.unlock(pin)) }
        assertIs<LockState.Unlocked>(phone.lock.state.value)
    }

    @Test
    fun `the button waits for all fields`() = change {
        onNodeWithText("Change it").assertIsNotEnabled()
        fill(current = "")
        onNodeWithText("Change it").assertIsNotEnabled()
        fill(repetition = "")
        onNodeWithText("Change it").assertIsNotEnabled()
    }

    @Test
    fun `a wrong current passphrase is named at its field`() = change {
        fill(current = "a wrong passphrase")
        click("I have stored it outside this phone")
        click("Change it")
        waitForIdle()
        onNodeWithText("This is not your current passphrase").assertExists()
        phone.storedVault()
        enter("Current passphrase", PASSPHRASE)
        onNodeWithText("This is not your current passphrase").assertDoesNotExist()
    }

    @Test
    fun `a passphrase that the vault had before is refused at its field`() {
        phone.storage.connect()
        val session = checkNotNull(phone.lock.session.value)
        runBlocking { session.changePassphrase(PassphraseHash.of(PASSPHRASE), PassphraseHash.of(NEW)) }
        change {
            fill(current = NEW, new = PASSPHRASE)
            click("I have stored it outside this phone")
            click("Change it")
            waitForIdle()
            onNodeWithText("You have used this passphrase before. Choose a new one.").assertExists()
            phone.storedVault(NEW)
        }
    }

    @Test
    fun `the rules for a new vault apply`() = change {
        fill(new = "elevenchars")
        click("Change it")
        onNodeWithText("Too short: 11 of at least 12 characters").assertExists()
        onNodeWithText("Confirm this to go on").assertExists()
        fill(repetition = "something else here")
        click("I have stored it outside this phone")
        click("Change it")
        onNodeWithText("The two passphrases are different").assertExists()
        phone.storedVault()
    }

    @Test
    fun `says if it was not saved, and it can be repeated`() = change {
        fill()
        click("I have stored it outside this phone")
        phone.files.failure = StoreResult.STORAGE_FULL
        click("Change it")
        waitForIdle()
        onNodeWithText("Not saved. Nothing has changed.").assertExists()
        phone.storedVault()
        phone.files.failure = null
        click("Try again")
        waitForIdle()
        onNodeWithText("Your passphrase is changed").assertExists()
        assertTrue(phone.model<ChangePassphraseModel>().current.text.isEmpty())
    }
}

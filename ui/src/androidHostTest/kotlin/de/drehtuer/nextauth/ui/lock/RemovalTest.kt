package de.drehtuer.nextauth.ui.lock

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.sync.SyncData
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Removing the vault by the scenarios of the `vault` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class RemovalTest {
    private val phone = TestPhone(testVault())
    private val understood = "I understand that my codes on this phone are lost"
    private val remove = "Forgot your passphrase?"

    @Test
    fun `warns, asks again and leaves the app as after its first start`() {
        phone.lockWith(QuickUnlockInput.Pin("123456"))
        showApp(phone) {
            click(remove)
            onNodeWithText("still need their passphrase", substring = true).assertIsDisplayed()
            onNodeWithText("No Nextcloud is connected").assertIsDisplayed()
            onNodeWithText("Go on").performClick()
            onNodeWithText("This cannot be undone.", substring = true).assertIsDisplayed()
            assertTrue(phone.files.exists())
            onNodeWithText("Remove the vault").assertIsNotEnabled()
            onNodeWithText(understood).performClick()
            onNodeWithText("Remove the vault").performClick()
            waitForIdle()
            assertFalse(phone.files.exists())
            assertNull(phone.storage.accessStore.data)
            onNodeWithText("Create a new vault").assertIsDisplayed()
        }
    }

    @Test
    fun `tells if this phone has changes that are not on Nextcloud`() {
        phone.storage.syncStore.data = SyncData(RemotePath.DEFAULT)
        showApp(phone) {
            click(remove)
            onNodeWithText("This phone has changes that are not on Nextcloud").assertIsDisplayed()
        }
    }

    @Test
    fun `cancelling in either step removes nothing`() = showApp(phone) {
        click(remove)
        onNodeWithText("Keep the vault").performClick()
        click(remove)
        onNodeWithText("Go on").performClick()
        onNodeWithText("Keep the vault").performClick()
        onNodeWithText("Keep the vault").assertDoesNotExist()
        assertTrue(phone.files.exists())
        assertEquals(Screen.Unlock(), phone.screen)
    }

    @Test
    fun `a removal that failed can be repeated`() {
        phone.storage.syncStore.data = SyncData(RemotePath.DEFAULT)
        phone.storage.syncStore.fails = true
        showApp(phone) {
            click(remove)
            onNodeWithText("Go on").performClick()
            onNodeWithText(understood).performClick()
            onNodeWithText("Remove the vault").performClick()
            onNodeWithText("The vault was not removed").assertIsDisplayed()
            phone.storage.syncStore.fails = false
            click("Try again")
            waitForIdle()
            assertEquals(Screen.FirstStart, phone.screen)
        }
    }

    @Test
    fun `a damaged vault leads to removing it`() {
        phone.files.vault = "FAKE 0".encodeToByteArray()
        showApp(phone) {
            onNodeWithText("Passphrase").performTextInput(PASSPHRASE)
            click("Unlock")
            onNodeWithText("The vault is damaged").assertExists()
            onNodeWithText("Passphrase").assertDoesNotExist()
            // The user may want to be sure.
            click("Try again")
            click("Unlock")
            onNodeWithText("It cannot be opened").assertExists()
            click("Remove it from this phone")
            onNodeWithText("You can only remove the vault", substring = true).assertIsDisplayed()
            onNodeWithText("Go on").assertIsDisplayed()
        }
    }
}

package de.drehtuer.nextauth.ui.lock

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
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
    private val remove = "Remove the vault from this phone"

    @Test
    fun `warns, asks again and leaves the app as after its first start`() {
        phone.lockWith(QuickUnlockInput.Pin("123456"))
        showApp(phone) {
            click(remove)
            onNodeWithText("This cannot be undone.", substring = true).assertIsDisplayed()
            onNodeWithText("still need their passphrase", substring = true).assertIsDisplayed()
            onNodeWithText("not connected with Nextcloud", substring = true).assertIsDisplayed()
            onNodeWithText("Continue").performClick()
            assertTrue(phone.files.exists())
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
            onNodeWithText("changes that are not on Nextcloud", substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun `cancelling in either step removes nothing`() = showApp(phone) {
        click(remove)
        onNodeWithText("Cancel").performClick()
        click(remove)
        onNodeWithText("Continue").performClick()
        onNodeWithText("Cancel").performClick()
        onNodeWithText("Cancel").assertDoesNotExist()
        assertTrue(phone.files.exists())
        assertEquals(Screen.Unlock(), phone.screen)
    }

    @Test
    fun `a removal that failed can be repeated`() {
        phone.storage.syncStore.data = SyncData(RemotePath.DEFAULT)
        phone.storage.syncStore.fails = true
        showApp(phone) {
            click(remove)
            onNodeWithText("Continue").performClick()
            onNodeWithText("Remove the vault").performClick()
            onNodeWithText("Not removed").assertIsDisplayed()
            phone.storage.syncStore.fails = false
            onNodeWithText("Try again").performClick()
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
            onNodeWithText("The vault is damaged", substring = true).assertExists()
            onNodeWithText(remove).assertExists()
        }
    }
}

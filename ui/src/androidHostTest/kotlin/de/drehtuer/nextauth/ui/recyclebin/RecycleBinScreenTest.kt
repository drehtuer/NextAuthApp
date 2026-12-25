package de.drehtuer.nextauth.ui.recyclebin

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.listedEntries
import de.drehtuer.nextauth.domain.vault.recycledEntries
import de.drehtuer.nextauth.domain.vault.recycledItems
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The recycle bin by the scenarios of the `entry-organisation` spec. Only the entry "Recycled" is in it. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class RecycleBinScreenTest {
    private val phone = TestPhone(testVault()).unlocked()

    private fun bin(test: ComposeUiTest.() -> Unit) {
        phone.app.open(Screen.RecycleBin())
        showApp(phone, test)
    }

    private fun recycled() = phone.storedVault().recycledEntries().map { it.content.provider }

    @Test
    fun `deleting asks first and moves the entry to the recycle bin`() {
        val entry = phone.storedVault().entries.single { it.content.provider == "Example" }
        phone.app.open(Screen.EntryDetails(entry.id.toString()))
        showApp(phone) {
            onNodeWithContentDescription("Delete").performClick()
            onNodeWithText("Two-factor login stays on").assertIsDisplayed()
            onNodeWithText("Keep it").performClick()
            assertEquals(1, phone.storedVault().listedEntries().count { it.content.provider == "Example" })
            onNodeWithContentDescription("Delete").performClick()
            phone.files.failure = StoreResult.FAILED
            onNodeWithText("Delete").performClick()
            onNodeWithText("Not saved. Nothing has changed.").assertExists()
            phone.files.failure = null
            click("Try again")
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
            assertEquals("Example", phone.storedVault().recycledEntries().first().content.provider)
        }
    }

    @Test
    fun `restoring brings the entry back with its code`() = bin {
        val before = phone.storedVault().recycledEntries().single()
        onNodeWithContentDescription("Restore Recycled, alice").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("The recycle bin is empty").assertIsDisplayed()
        val restored = phone.storedVault().listedEntries().single { it.id == before.id }
        assertEquals(before.content, restored.content)
    }

    @Test
    fun `deletes one entry permanently after a separate question`() = bin {
        onNodeWithContentDescription("Delete Recycled, alice permanently").performScrollTo().performClick()
        onNodeWithText("Delete Recycled permanently?").assertIsDisplayed()
        onNodeWithText("Keep it").performClick()
        assertEquals(listOf("Recycled"), recycled())
        phone.model<RecycleBinModel>().run {
            ask(PermanentDeletion.One(phone.storedVault().recycledItems().single()))
            delete()
            // Without a question nothing is deleted.
            delete()
        }
        waitForIdle()
        assertEquals(emptyList(), recycled())
        assertEquals(2, phone.storedVault().deletions.size)
    }

    @Test
    fun `empties the recycle bin after a question`() = bin {
        onNodeWithText("Empty").performClick()
        onNodeWithText("1 entry is deleted permanently.", substring = true).assertIsDisplayed()
        assertEquals(listOf("Recycled"), recycled())
        onNodeWithText("Delete permanently").performClick()
        waitForIdle()
        assertEquals(emptyList(), recycled())
        onNodeWithText("Empty").assertDoesNotExist()
        onNodeWithText("The recycle bin is empty").assertIsDisplayed()
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `says if a change was not saved`() = bin {
        phone.files.failure = StoreResult.FAILED
        onNodeWithContentDescription("Restore Recycled, alice").performScrollTo().performClick()
        onNodeWithText("Not saved. Nothing has changed.").assertExists()
        assertEquals(listOf("Recycled"), recycled())
        phone.files.failure = null
        click("Try again")
        waitForIdle()
        assertEquals(emptyList(), recycled())
    }

    @Test
    fun `says when an entry was deleted, and how many are deleted with it`() {
        phone.time = phone.storedVault().recycledEntries().single().moved
        bin { onNodeWithText("alice, deleted today").assertExists() }
        assertEquals(listOf("Empty folders are", "1 entry is", "2 entries are"), (0..2).map(::countText))
    }

    @Test
    fun `the list leads to the recycle bin, also without entries`() {
        val empty = TestPhone(Vault(listOf(testFolder("NextAuth", parent = null)))).unlocked()
        for (phone in listOf(phone, empty)) {
            showApp(phone) {
                if (phone === empty) {
                    onNodeWithText("Recycle bin").performScrollTo()
                } else {
                    onNodeWithContentDescription("More").performClick()
                }
                onNodeWithText("Recycle bin").performClick()
                waitForIdle()
                assertTrue(phone.screen == Screen.RecycleBin())
            }
        }
    }
}

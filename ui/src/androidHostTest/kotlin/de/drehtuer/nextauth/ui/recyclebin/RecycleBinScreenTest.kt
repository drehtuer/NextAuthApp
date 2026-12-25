package de.drehtuer.nextauth.ui.recyclebin

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.listedEntries
import de.drehtuer.nextauth.domain.vault.recycledEntries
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
        phone.app.open(Screen.RecycleBin)
        showApp(phone, test)
    }

    private fun recycled() = phone.storedVault().recycledEntries().map { it.content.provider }

    @Test
    fun `deleting asks first and moves the entry to the recycle bin`() {
        val entry = phone.storedVault().entries.single { it.content.provider == "Example" }
        phone.app.open(Screen.EntryDetails(entry.id.toString()))
        showApp(phone) {
            click("Delete")
            onNodeWithText("does not turn off two-factor login", substring = true).assertIsDisplayed()
            onNodeWithText("Cancel").performClick()
            assertEquals(1, phone.storedVault().listedEntries().count { it.content.provider == "Example" })
            click("Delete")
            phone.files.failure = StoreResult.FAILED
            onAllNodesWithText("Delete").onLast().performClick()
            onNodeWithText("Not saved. Nothing has changed").assertExists()
            phone.files.failure = null
            click("Delete")
            onAllNodesWithText("Delete").onLast().performClick()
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
        onNodeWithText("There are no deleted entries.").assertIsDisplayed()
        val restored = phone.storedVault().listedEntries().single { it.id == before.id }
        assertEquals(before.content, restored.content)
    }

    @Test
    fun `deletes one entry permanently after a separate question`() = bin {
        onNodeWithContentDescription("Delete Recycled, alice permanently").performScrollTo().performClick()
        onNodeWithText("This cannot be undone.", substring = true).assertIsDisplayed()
        onNodeWithText("Cancel").performClick()
        assertEquals(listOf("Recycled"), recycled())
        phone.model<RecycleBinModel>().run {
            ask(PermanentDeletion.One(phone.storedVault().recycledEntries().single()))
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
        click("Empty the recycle bin")
        assertEquals(listOf("Recycled"), recycled())
        onNodeWithText("Empty").performClick()
        waitForIdle()
        assertEquals(emptyList(), recycled())
        onNodeWithText("Empty the recycle bin").assertDoesNotExist()
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `says if a change was not saved`() = bin {
        phone.files.failure = StoreResult.FAILED
        onNodeWithContentDescription("Restore Recycled, alice").performScrollTo().performClick()
        onNodeWithText("Not saved. Nothing has changed").assertExists()
        assertEquals(listOf("Recycled"), recycled())
    }

    @Test
    fun `the list leads to the recycle bin, also without entries`() {
        val empty = TestPhone(Vault(listOf(testFolder("NextAuth", parent = null)))).unlocked()
        for (phone in listOf(phone, empty)) {
            showApp(phone) {
                if (phone !== empty) onNodeWithContentDescription("More").performClick()
                onNodeWithText("Recycle bin").performClick()
                waitForIdle()
                assertTrue(phone.screen == Screen.RecycleBin)
            }
        }
    }
}

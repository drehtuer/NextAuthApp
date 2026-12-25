package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.testEntry
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Folders by the scenarios of the `entry-organisation` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class FoldersTest {
    private val phone = phoneWithFolders()

    private fun list(test: ComposeUiTest.() -> Unit) = showApp(phone, test)

    private fun ComposeUiTest.bounds(label: String) = onNodeWithContentDescription(label).getUnclippedBoundsInRoot()

    @Test
    fun `folders are tiles between the favourites and the entries`() = list {
        val family = bounds("Family, 0 entries")
        val work = bounds("Work, 2 entries")
        assertEquals(family.top, work.top)
        assertTrue(family.right < work.left)
        val titles = listOf("Favourites", "Folders", "Entries").map {
            onNodeWithText(it).getUnclippedBoundsInRoot().top
        }
        assertEquals(titles.sorted(), titles)
        assertTrue(titles[1] < work.top && work.top < titles[2])
        onNodeWithContentDescription("Customers, 1 entry").assertDoesNotExist()
        onNodeWithContentDescription("Show the code of GitHub, alice").assertDoesNotExist()
    }

    @Test
    @Config(fontScale = 2f)
    fun `with a large font, the tiles are one below the other`() = list {
        assertTrue(bounds("Family, 0 entries").bottom < bounds("Work, 2 entries").top)
    }

    @Test
    fun `a folder shows its own content, and back leads to the one above`() = list {
        tap("Work, 2 entries")
        onNodeWithText("Favourites").assertDoesNotExist()
        onNodeWithContentDescription("Show the code of GitHub, alice, favourite").assertExists()
        onNodeWithContentDescription("Show the code of Forum, alice").assertDoesNotExist()
        tap("Customers, 1 entry")
        onNodeWithContentDescription("Show the code of Shop, alice").assertExists()
        tap("Back to Work")
        assertTrue(phone.app.canGoBack)
        tap("Back to NextAuth")
        assertFalse(phone.app.canGoBack)
        onNodeWithContentDescription("Show the code of Forum, alice").assertExists()
    }

    @Test
    fun `the folder is still open after looking at an entry, but not after locking`() = list {
        tap("Work, 2 entries")
        tap("Details of GitHub, alice")
        phone.app.back()
        waitForIdle()
        onNodeWithContentDescription("Back to NextAuth").assertExists()
        phone.app.lock()
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        waitForIdle()
        onNodeWithContentDescription("Work, 2 entries").assertExists()
    }

    @Test
    fun `a new entry comes into the open folder, which is shown then`() = list {
        tap("Family, 0 entries")
        phone.app.open(Screen.ManualEntry)
        val model = phone.model<ManualEntryModel>()
        assertEquals(phone.folder("Family").id, model.folder)
        model.provider.edit { append("Bank") }
        model.key.edit { append("JBSWY3DPEHPK3PXP") }
        model.add()
        waitForIdle()
        assertEquals(listOf("Bank"), phone.providersIn("Family"))
        onNodeWithText("Family").assertExists()
        assertTrue(spoken("Hide the code").startsWith("Bank, "))
    }

    @Test
    fun `without entries, there is no title for them`() {
        val top = testFolder("NextAuth", parent = null)
        val work = testFolder("Work", top.id)
        showApp(TestPhone(Vault(listOf(top, work), listOf(testEntry("GitHub", work.id)))).unlocked()) {
            onNodeWithText("Folders").assertExists()
            onNodeWithText("Entries").assertDoesNotExist()
            onNodeWithText("Add your first account").assertDoesNotExist()
        }
    }
}

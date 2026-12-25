package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.recycledItems
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Creating, renaming and deleting folders by the scenarios of the `entry-organisation` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class FolderChangesTest {
    private val phone = phoneWithFolders()

    private fun list(test: ComposeUiTest.() -> Unit) = showApp(phone, test)

    @Test
    fun `a new folder needs a name`() = list {
        choose("New folder")
        onNode(hasSetTextAction()).assertIsFocused()
        tapText("Create")
        onNodeWithText("Enter a name").assertExists()
        onNodeWithText("Name").performTextInput(" Money ")
        onNodeWithText("Enter a name").assertDoesNotExist()
        tapText("Create")
        onNodeWithContentDescription("Money, 0 entries").assertExists()
        onNodeWithText("Create").assertDoesNotExist()
    }

    @Test
    fun `a new folder is in the open one, and can be renamed`() = list {
        tap("Family, 0 entries")
        choose("New folder")
        tapText("Cancel")
        choose("New folder")
        onNodeWithText("Name").performTextInput("School")
        tapText("Create")
        assertEquals(phone.folder("Family").id, phone.folder("School").parent)
        choose("Rename the folder")
        onNodeWithText("Name").performTextReplacement("Home")
        tapText("Rename")
        onNodeWithText("Home").assertExists()
        assertEquals("Home", phone.folder("Home").name)
    }

    @Test
    fun `deleting a folder asks first and takes its entries along`() = list {
        tap("Work, 2 entries")
        choose("Delete the folder")
        onNodeWithText("Delete the folder “Work”?").assertExists()
        onNodeWithText("Its 2 entries go to the recycle bin with it.", substring = true).assertExists()
        tapText("Keep it")
        choose("Delete the folder")
        phone.files.failure = StoreResult.STORAGE_FULL
        tapText("Delete the folder")
        onNodeWithText("Not saved. Nothing has changed.").assertExists()
        phone.files.failure = null
        tapText("Try again")
        onNodeWithContentDescription("Work, 2 entries").assertDoesNotExist()
        onNodeWithText("Favourites").assertDoesNotExist()
        choose("Recycle bin")
        onNodeWithText("Folder with 2 entries, deleted today").assertExists()
        tap("Restore Work")
        assertEquals(emptyList(), phone.storedVault().recycledItems())
        assertEquals(listOf("GitHub"), phone.providersIn("Work"))
    }

    @Test
    fun `an empty folder says so, and is deleted without a word about entries`() = list {
        tap("Family, 0 entries")
        onNodeWithText("This folder is empty").assertExists()
        choose("Delete the folder")
        onNodeWithText("It goes to the recycle bin, and you can restore it from there.").assertExists()
        tapText("Delete the folder")
        choose("Recycle bin")
        tap("Delete Family permanently")
        onNodeWithText("This cannot be undone.").assertExists()
        tapText("Delete permanently")
        assertTrue(phone.storedVault().folders.none { it.name == "Family" })
    }
}

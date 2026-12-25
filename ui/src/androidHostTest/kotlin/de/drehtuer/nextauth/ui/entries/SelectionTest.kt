package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.recycledEntries
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Moving and deleting several entries by the scenarios of the `entry-organisation` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class SelectionTest {
    private val phone = phoneWithFolders()

    private fun list(test: ComposeUiTest.() -> Unit) = showApp(phone, test)

    @Test
    fun `selecting shows only the entries and counts them`() = list {
        choose("Select entries")
        onNodeWithText("0 selected").assertExists()
        for (label in listOf("Move to a folder", "Delete")) onNodeWithContentDescription(label).assertIsNotEnabled()
        for (text in listOf("Favourites", "Folders", "Add")) onNodeWithText(text).assertDoesNotExist()
        onNodeWithContentDescription("Select Forum, alice").assertIsNotSelected()
        tap("Select Forum, alice")
        onNodeWithContentDescription("Select Forum, alice").assertIsSelected()
        onNodeWithText("1 selected").assertExists()
        tap("Select all")
        onNodeWithText("2 selected").assertExists()
        tap("Select Forum, alice")
        onNodeWithText("1 selected").assertExists()
        tap("Stop selecting")
        onNodeWithText("Folders").assertExists()
    }

    @Test
    fun `a long press selects an entry, and back ends the selection`() = list {
        entryNamed("Forum").performTouchInput { longClick() }
        waitForIdle()
        onNodeWithContentDescription("Select Forum, alice").assertIsSelected()
        assertTrue(phone.app.canGoBack)
        phone.app.back()
        waitForIdle()
        onNodeWithText("1 selected").assertDoesNotExist()
        assertFalse(phone.app.canGoBack)
    }

    @Test
    fun `several entries are moved to a folder`() = list {
        choose("Select entries")
        tap("Select all")
        tap("Move to a folder")
        onNodeWithText("Move 2 entries to").assertExists()
        onNodeWithText("Move here").assertIsNotEnabled()
        tapText("Customers")
        onNodeWithText("Customers").assertIsSelected()
        tapText("Move here")
        assertEquals(listOf("Airline", "Forum", "Shop"), phone.providersIn("Customers"))
        assertEquals(emptyList(), phone.providersIn("NextAuth"))
        onNodeWithText("Folders").assertExists()
    }

    @Test
    fun `entries can be moved to the top level or to a new folder`() = list {
        tap("Work, 2 entries")
        choose("Select entries")
        tap("Select GitHub, alice, favourite")
        tap("Move to a folder")
        onNodeWithText("Move 1 entry to").assertExists()
        tapText("Top level")
        tapText("Move here")
        assertEquals(listOf("Airline", "Forum", "GitHub"), phone.providersIn("NextAuth"))
        tap("Back to NextAuth")
        choose("Select entries")
        tap("Select Forum, alice")
        tap("Move to a folder")
        tapText("New folder")
        onNodeWithText("Name").performTextInput("Hobby")
        tapText("Create")
        onNodeWithText("Hobby").assertIsSelected()
        tapText("Move here")
        assertEquals(listOf("Forum"), phone.providersIn("Hobby"))
    }

    @Test
    fun `an empty folder takes entries from every other folder`() = list {
        tap("Family, 0 entries")
        tapText("Move entries here")
        tap("Select Shop, alice in Customers")
        tap("Select Airline, alice")
        tap("Move to a folder")
        onNodeWithText("Family").assertIsSelected()
        tapText("Move here")
        assertEquals(listOf("Airline", "Shop"), phone.providersIn("Family"))
        onNodeWithContentDescription("Show the code of Shop, alice").assertExists()
    }

    @Test
    fun `several entries are deleted after a question`() = list {
        choose("Select entries")
        tap("Select all")
        tap("Delete")
        onNodeWithText("Delete 2 entries?").assertExists()
        onNodeWithText("Two-factor login stays on").assertExists()
        tapText("Keep them")
        onNodeWithText("2 selected").assertExists()
        tap("Delete")
        phone.files.failure = StoreResult.FAILED
        tapText("Delete")
        onNodeWithText("Not saved. Nothing has changed.").assertExists()
        onNodeWithText("2 selected").assertExists()
        phone.files.failure = null
        tapText("Try again")
        assertEquals(2, phone.storedVault().recycledEntries().size)
        onNodeWithText("2 selected").assertDoesNotExist()
    }

    @Test
    fun `without entries, there is nothing to select`() = list {
        tap("Family, 0 entries")
        tap("More")
        onNodeWithText("Select entries").assertDoesNotExist()
    }
}

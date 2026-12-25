package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.domain.settings.Settings
import de.drehtuer.nextauth.domain.vault.EntryOrder
import de.drehtuer.nextauth.domain.vault.FolderOrder
import de.drehtuer.nextauth.domain.vault.SortOrder
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Sorting by the scenarios of the `entry-organisation` spec. How the orders work is tested in the domain. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class SortSheetTest {
    private val phone = phoneWithFolders()
    private val stored get() = phone.storage.settingsStore.settings?.sortOrder

    private fun list(test: ComposeUiTest.() -> Unit) = showApp(phone, test)

    private fun ComposeUiTest.top(label: String) = onNodeWithContentDescription(label).getUnclippedBoundsInRoot().top

    private fun ComposeUiTest.isAirlineFirst() =
        top("Show the code of Airline, alice") < top("Show the code of Forum, alice")

    @Test
    fun `entries and folders are sorted on their own`() = list {
        assertTrue(isAirlineFirst())
        choose("Sort")
        onNodeWithText("Favourites are always sorted by provider and account.").assertExists()
        // The first is for the entries, the second for the folders.
        onAllNodesWithText("Z to A")[0].performClick()
        waitForIdle()
        assertEquals(SortOrder(areEntriesDescending = true), stored)
        assertTrue(!isAirlineFirst())
        onAllNodesWithText("Z to A")[1].performClick()
        waitForIdle()
        assertEquals(SortOrder(areEntriesDescending = true, areFoldersDescending = true), stored)
        val work = onNodeWithContentDescription("Work, 2 entries").getUnclippedBoundsInRoot()
        assertTrue(work.right < onNodeWithContentDescription("Family, 0 entries").getUnclippedBoundsInRoot().left)
    }

    @Test
    fun `dates begin with the newest`() = list {
        choose("Sort")
        tapText("Date added")
        assertEquals(SortOrder(EntryOrder.ADDED, areEntriesDescending = true), stored)
        tapText("Oldest first")
        assertEquals(SortOrder(EntryOrder.ADDED), stored)
        tapText("Date created")
        assertEquals(SortOrder(EntryOrder.ADDED, false, FolderOrder.CREATED, true), stored)
        onAllNodesWithText("A to Z").assertCountEquals(0)
        tapText("Account")
        tapText("Name")
        assertEquals(SortOrder(EntryOrder.ACCOUNT), stored)
        onNode(hasText("Account") and isSelected()).assertExists()
    }

    @Test
    fun `between names, the direction stays the same`() = list {
        choose("Sort")
        onAllNodesWithText("Z to A")[0].performClick()
        waitForIdle()
        tapText("Account")
        assertEquals(SortOrder(EntryOrder.ACCOUNT, areEntriesDescending = true), stored)
    }

    @Test
    fun `the order is the same after a restart, also in folders and while selecting`() {
        phone.storage.settingsStore.settings =
            Settings(isQuickUnlockChosen = true, sortOrder = SortOrder(areEntriesDescending = true))
        phone.restart()
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        list {
            assertTrue(!isAirlineFirst())
            choose("Select entries")
            assertTrue(top("Select Forum, alice") < top("Select Airline, alice"))
        }
    }

    @Test
    fun `says if the order was not saved`() = list {
        phone.storage.settingsStore.fails = true
        choose("Sort")
        tapText("Date added")
        onNodeWithText("Not saved. Nothing has changed.").assertExists()
        onNode(hasText("Provider") and isSelected()).assertExists()
        phone.storage.settingsStore.fails = false
        tapText("Try again")
        onNodeWithText("Not saved. Nothing has changed.").assertDoesNotExist()
        assertEquals(EntryOrder.ADDED, stored?.entries)
    }

    @Test
    @Config(fontScale = 2f)
    fun `with a large font, the choices are below each other`() = list {
        choose("Sort")
        val bounds = listOf("Provider", "Account", "Date added").map { onNodeWithText(it).getUnclippedBoundsInRoot() }
        assertTrue(bounds[0].bottom <= bounds[1].top && bounds[1].bottom <= bounds[2].top)
        assertTrue(onNode(hasContentDescription("Entries by")).getUnclippedBoundsInRoot().top <= bounds[0].top)
    }
}

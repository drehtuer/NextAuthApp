package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.vault.RecycleBin
import de.drehtuer.nextauth.domain.vault.TEST_TIME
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

/** Searching by the scenarios of the `entry-organisation` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class SearchTest {
    private val top = testFolder("NextAuth", parent = null)
    private val work = testFolder("Work", top.id)
    private val bin = testFolder("Recycle bin", top.id)
    private val entries = listOf(
        testEntry("GitHub", work.id),
        testEntry("GitLab", top.id),
        testEntry("Shop", top.id),
        testEntry("Gitea", bin.id),
    )
    private val phone =
        TestPhone(Vault(listOf(top, work, bin), entries, RecycleBin(bin.id, TEST_TIME))).unlocked()

    private fun search(test: ComposeUiTest.() -> Unit) = showApp(phone) {
        onNodeWithContentDescription("Search").performClick()
        test()
    }

    private fun ComposeUiTest.field() = onNodeWithContentDescription(SEARCH_FIELD)

    private fun ComposeUiTest.assertShown(vararg texts: String) = texts.forEach { onNodeWithText(it).assertExists() }

    @Test
    fun `the search begins empty and says what it finds`() = search {
        field().assertIsFocused()
        assertShown("Finds providers, accounts and notes in every folder.")
        onNodeWithContentDescription("Clear").assertDoesNotExist()
        onNodeWithText("Add").assertDoesNotExist()
    }

    @Test
    fun `results appear while typing, with their folder, and their code can be shown`() = search {
        field().performTextInput("g")
        assertShown("2 entries")
        field().performTextReplacement("github")
        assertShown("1 entry")
        onNodeWithContentDescription("Show the code of GitLab, alice").assertDoesNotExist()
        onNodeWithContentDescription("Show the code of GitHub, alice in Work").performClick()
        assertTrue(spoken("Hide the code").startsWith("GitHub, alice in Work, "))
    }

    @Test
    fun `without a result, it says so, and the text can be cleared`() = search {
        field().performTextInput(" gitea ")
        assertShown("Nothing found for “gitea”", "Entries in the recycle bin are not searched.")
        onNodeWithContentDescription("Clear").performClick()
        assertShown("Finds providers, accounts and notes in every folder.")
    }

    @Test
    fun `after looking at an entry, clearing the text leads back to typing`() = search {
        field().performTextInput("shop")
        onNodeWithContentDescription("Details of Shop, alice").performClick()
        waitForIdle()
        phone.app.back()
        waitForIdle()
        field().assertIsNotFocused()
        onNodeWithContentDescription("Clear").performClick()
        waitForIdle()
        field().assertIsFocused()
    }

    @Test
    fun `closing the search leads back to the list, without a code`() = search {
        field().performTextInput("shop")
        entryNamed("Shop").performClick()
        onNodeWithContentDescription("Close the search").performClick()
        waitForIdle()
        assertEquals("Show the code of Shop, alice", spoken("Shop"))
        assertFalse(phone.app.canGoBack)
        onNodeWithContentDescription("Search").performClick()
        assertShown("Finds providers, accounts and notes in every folder.")
    }

    @Test
    fun `going back closes the search first`() = search {
        assertTrue(phone.app.canGoBack)
        phone.app.back()
        waitForIdle()
        field().assertDoesNotExist()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `the results are still there after looking at the details, but not after locking`() = search {
        field().performTextInput("shop")
        onNodeWithContentDescription("Details of Shop, alice").performClick()
        waitForIdle()
        phone.app.back()
        waitForIdle()
        assertShown("1 entry")
        phone.app.lock()
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        waitForIdle()
        field().assertDoesNotExist()
        entryNamed("GitLab").assertExists()
    }

    private companion object {
        const val SEARCH_FIELD = "Search all folders"
    }
}

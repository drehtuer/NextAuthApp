package de.drehtuer.nextauth.ui.google

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import de.drehtuer.nextauth.domain.google.ExportWriter
import de.drehtuer.nextauth.domain.google.exportedEntry
import de.drehtuer.nextauth.domain.otp.OtpAuthProblem
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.listedEntries
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.entries.folder
import de.drehtuer.nextauth.ui.entries.phoneWithFolders
import de.drehtuer.nextauth.ui.entries.providersIn
import de.drehtuer.nextauth.ui.entries.tapText
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The review of an export and its result, by the scenarios of the `entry-import` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ReviewExportTest {
    private val phone = phoneWithFolders()
    private val before = phone.storedVault()

    private val TestPhone.added get() = storedVault().entries.drop(before.entries.size).map { it.content.provider }

    private fun review(vararg entries: ExportWriter, test: ComposeUiTest.() -> Unit) = phone.onImport {
        runOnIdle { phone.app.imageChosen { listOf(codeOf(*entries)) } }
        waitForIdle()
        test()
    }

    @Test
    fun `imports all entries of an export except the one that was left out`() =
        review(entryOf("Bank"), entryOf("Library"), entryOf("University"), entryOf("Water")) {
            onNodeWithText("4 entries found").assertIsDisplayed()
            onNodeWithText("Library").assertIsOn()
            press("Library")
            onNodeWithText("Library").assertIsOff()
            assertEquals(before, phone.storedVault())
            press("Import 3 entries")
            onNodeWithText("3 entries imported").assertIsDisplayed()
            onNodeWithText("Delete the exported images").assertExists()
            assertEquals(listOf("Bank", "University", "Water"), phone.added)
            assertEquals(5, phone.storedVault().run { listedEntries().count { it.folder == topLevel.id } })
            onNodeWithContentDescription("Back").assertDoesNotExist()
            press("Done")
            assertEquals(Screen.EntryList, phone.screen)
        }

    @Test
    fun `the user can choose the folder, which is open afterwards`() = review(entryOf("Bank")) {
        tapText("Put them into")
        tapText("Work / Customers")
        press("Import 1 entry")
        onNodeWithText("1 entry imported").assertIsDisplayed()
        onNodeWithText("It is saved in your vault.").assertExists()
        assertEquals(listOf("Bank", "Shop"), phone.providersIn("Customers"))
        runOnIdle { phone.app.back() }
        assertEquals(Screen.EntryList, phone.screen)
        onNodeWithText("Customers").assertIsDisplayed()
        assertEquals(phone.folder("Customers").id, phone.storedVault().entries.last().folder)
    }

    @Test
    fun `an entry whose key is in the vault is marked and left out unless the user selects it`() {
        val known = exportedEntry("alice", "GitHub", key = "a made-up key".encodeToByteArray())
        review(known, entryOf("Bank")) {
            onNodeWithText("Already in your vault").assertIsOff()
            onNodeWithText("Import 1 entry").assertExists()
            press("Bank")
            onNodeWithText("Import 0 entries").assertIsNotEnabled()
            press("GitHub")
            press("Import 1 entry")
            assertEquals(listOf("GitHub"), phone.added)
        }
    }

    @Test
    fun `names what cannot be imported and why`() =
        review(entryOf("Bank"), entryOf("Old bank").number(6, 1), exportedEntry("").number(4, 9)) {
            onNodeWithText("1 entry found").assertIsDisplayed()
            onNodeWithText("Cannot be imported").assertExists()
            onNodeWithText("Old bank, alice").assertExists()
            onNodeWithText("Counter-based codes are not supported").assertExists()
            onNodeWithText("Without a name").assertExists()
            onNodeWithText("Its algorithm is not supported").assertExists()
            press("Import 1 entry")
            assertEquals(listOf("Bank"), phone.added)
        }

    @Test
    fun `without anything to import, the user can only leave`() = review(entryOf("Old bank").number(6, 1)) {
        onNodeWithText("Cannot be imported").assertIsDisplayed()
        onNodeWithText("Put them into").assertDoesNotExist()
        press("Done")
        assertEquals(Screen.EntryList, phone.screen)
        assertEquals(before, phone.storedVault())
    }

    @Test
    fun `going back asks before the entries are lost`() = review(entryOf("Bank")) {
        runOnIdle { phone.app.back() }
        onNodeWithText("Stop the import?").assertIsDisplayed()
        tapText("Go on")
        onNodeWithText("1 entry found").assertIsDisplayed()
        runOnIdle { phone.app.back() }
        tapText("Stop")
        assertEquals(Screen.EntryList, phone.screen)
        assertEquals(before, phone.storedVault())
    }

    @Test
    fun `reports that saving failed and tries again`() = review(entryOf("Bank")) {
        phone.files.failure = StoreResult.FAILED
        press("Import 1 entry")
        onNodeWithText("Not saved. Nothing has changed.").assertExists()
        onNodeWithText("1 entry imported").assertDoesNotExist()
        phone.files.failure = null
        press("Try again")
        onNodeWithText("1 entry imported").assertIsDisplayed()
        assertEquals(listOf("Bank"), phone.added)
    }

    @Test
    fun `locking drops what was read`() = review(entryOf("Bank")) {
        runOnIdle { phone.app.lock() }
        assertEquals(Screen.Unlock(), phone.screen)
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        assertEquals(Screen.EntryList, phone.screen)
        assertEquals(before, phone.storedVault())
    }

    @Test
    fun `every reason has a text`() {
        assertTrue(OtpAuthProblem.entries.all { it.shortText.isNotEmpty() })
        assertEquals("Its key is not valid", OtpAuthProblem.INVALID_KEY.shortText)
        assertEquals("Its number of digits is not supported", OtpAuthProblem.UNSUPPORTED_DIGITS.shortText)
        assertEquals("This kind of code is not supported", OtpAuthProblem.UNKNOWN_TYPE.shortText)
    }
}

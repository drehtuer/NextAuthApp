package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.left
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the user can do in the list. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class EntryListActionsTest {
    private val phone = phoneWithEntries()

    private fun list(test: ComposeUiTest.() -> Unit) = showApp(phone, test)

    @Test
    fun `copying gives the digits without spaces and is confirmed for two seconds`() = list {
        entryNamed("GitHub").performClick()
        onNodeWithContentDescription("Copy the code").performClick()
        assertEquals("287082", phone.copied)
        pass(phone, 1)
        onNodeWithContentDescription("Copied").assertIsDisplayed()
        pass(phone, 1)
        onNodeWithContentDescription("Copy the code").performClick()
        // The next code was not copied.
        phone.time += 28.seconds
        pass(phone, 1)
        onNodeWithContentDescription("Copy the code").assertIsDisplayed()
    }

    @Test
    fun `leaving the app hides the code`() = list {
        entryNamed("GitHub").performClick()
        phone.app.left()
        waitForIdle()
        assertEquals("Show the code of GitHub, alice", spoken("GitHub"))
    }

    @Test
    fun `an entry without a code says so and leads to its details`() = list {
        onNodeWithText("No code in this entry", useUnmergedTree = true).assertExists()
        assertEquals("Open the details of Password, alice", spoken("Password"))
        entryNamed("Password").performClick()
        waitForIdle()
        assertIs<Screen.EntryDetails>(phone.screen)
    }

    @Test
    fun `every entry leads to its details, also without a code`() = list {
        onNodeWithContentDescription("Details of Password, alice").performClick()
        waitForIdle()
        val entry = phone.storedVault().entries.single { it.content.provider == "Password" }
        assertEquals(Screen.EntryDetails(entry.id.toString()), phone.screen)
    }

    @Test
    fun `the app can be locked at any time`() = list {
        onNodeWithContentDescription("Lock now").performClick()
        waitForIdle()
        assertEquals(Screen.Unlock(), phone.screen)
        onNodeWithText("NextAuth is locked").assertIsDisplayed()
    }

    @Test
    fun `an empty vault leads to the first entry`() {
        val empty = TestPhone(Vault(listOf(testFolder("NextAuth", parent = null)))).unlocked()
        showApp(empty) {
            onNodeWithText("Add", substring = false).assertDoesNotExist()
            onNodeWithText("Type the key").performClick()
            assertEquals(Screen.ManualEntry, empty.screen)
            empty.app.back()
            waitForIdle()
            onNodeWithText("Scan a QR code").performClick()
            assertEquals(Screen.Scan, empty.screen)
        }
    }

    @Test
    fun `an entry can be added by scanning or typing`() {
        for ((way, screen) in mapOf(
            "Scan a QR code" to Screen.Scan,
            "Type the key" to Screen.ManualEntry,
            "Import from Google Authenticator" to Screen.GoogleImport,
            "Choose an image" to Screen.EntryList,
        )) {
            list {
                onNodeWithText("Add").performClick()
                onNodeWithText(way).performClick()
                waitForIdle()
                assertEquals(screen, phone.screen)
                onNodeWithText("The usual way").assertDoesNotExist()
                phone.app.back()
            }
        }
        assertEquals("image", phone.requests.last())
    }
}

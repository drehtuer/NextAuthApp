package de.drehtuer.nextauth.ui.entries

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.domain.vault.Vault
import de.drehtuer.nextauth.domain.vault.testFolder
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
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
    fun `copying gives the digits without spaces and is confirmed until the code changes`() = list {
        entryNamed("GitHub").performClick()
        onNodeWithText("Copy").performClick()
        assertEquals("287082", phone.copied)
        onNodeWithText("Copied").assertIsDisplayed()
        pass(phone, 30)
        onNodeWithText("Copy").assertIsDisplayed()
    }

    @Test
    fun `leaving the app hides the code`() = list {
        entryNamed("GitHub").performClick()
        phone.app.left()
        waitForIdle()
        assertEquals("GitHub, alice", spoken("GitHub"))
    }

    @Test
    fun `an entry without a code says so and cannot be revealed`() = list {
        assertEquals("Password, alice, no code", spoken("Password"))
        entryNamed("Password").performClick()
        onAllNodesWithText("Copy").fetchSemanticsNodes().let { assertEquals(0, it.size) }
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
        onNodeWithText("Lock").performClick()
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
        for ((way, screen) in mapOf("Scan a QR code" to Screen.Scan, "Type the key" to Screen.ManualEntry)) {
            list {
                onNodeWithText("Add").performClick()
                onNodeWithText(way).performClick()
                waitForIdle()
                assertEquals(screen, phone.screen)
                phone.app.back()
            }
        }
    }
}

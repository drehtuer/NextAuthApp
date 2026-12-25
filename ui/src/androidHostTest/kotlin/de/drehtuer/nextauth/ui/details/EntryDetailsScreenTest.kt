package de.drehtuer.nextauth.ui.details

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import java.util.Locale
import java.util.TimeZone
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Editing, links and showing the key by the scenarios of the `entry-organisation` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class EntryDetailsScreenTest {
    private val phone = TestPhone(testVault()).unlocked()

    private fun stored(provider: String) = phone.storedVault().entries.single { it.content.provider == provider }

    /** Shows the entry of [provider]. "Bücher & <Co>" has a value for everything, and "Example" only names. */
    private fun details(provider: String = RICH, test: ComposeUiTest.() -> Unit) {
        phone.app.open(Screen.EntryDetails(stored(provider).id.toString()))
        showApp(phone, test)
    }

    @Test
    fun `shows everything about the entry, but not its key`() {
        Locale.setDefault(Locale.UK)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        details {
            for (text in listOf("alice@example.org", "Note\nwith two lines", "Work / Mail", "14 November 2023")) {
                onNodeWithText(text, substring = true, useUnmergedTree = true).assertExists()
            }
            onNodeWithContentDescription("QR code with the key").assertDoesNotExist()
        }
        assertEquals(emptyList(), phone.qrTexts)
    }

    @Test
    fun `opens the link in the browser`() = details {
        onNodeWithContentDescription("Open the website").performScrollTo().performClick()
        assertEquals(listOf("https://example.org/?a=1&b=2"), phone.requests)
    }

    @Test
    fun `without a link or a code, there is no action for them, and the reason is named`() =
        details("Example without a code") {
            onNodeWithContentDescription("Edit").assertIsDisplayed()
            onNodeWithContentDescription("Open the website").assertDoesNotExist()
            onNodeWithText("Show the key", substring = true).assertDoesNotExist()
            onNodeWithText("This entry has no code that NextAuth supports").assertExists()
        }

    @Test
    fun `renaming keeps the code`() = details("Example") {
        val before = stored("Example")
        onNodeWithContentDescription("Edit").performClick()
        click("Top level")
        onNodeWithText("Work").performClick()
        replace("Provider", "Example Shop")
        click("Save")
        waitForIdle()
        onNodeWithContentDescription("Edit").assertIsDisplayed()
        val after = stored("Example Shop")
        assertEquals(before.content.parameters, after.content.parameters)
        assertEquals("Work", phone.storedVault().folders.single { it.id == after.folder }.name)
    }

    @Test
    fun `rejects a link that is no web address`() = details("Example") {
        onNodeWithContentDescription("Edit").performClick()
        replace("Link to the website (optional)", "javascript:alert(1)")
        click("Save")
        onNodeWithText("Begin with https:// or http://", useUnmergedTree = true).assertExists()
        assertEquals("", stored("Example").content.link)
        replace("Provider", "")
        replace("Account", "")
        replace("Link to the website (optional)", "")
        onNodeWithText("Begin with https:// or http://", useUnmergedTree = true).assertDoesNotExist()
        click("Save")
        onNodeWithText("Enter a provider or an account", useUnmergedTree = true).assertExists()
    }

    @Test
    fun `asks before discarding changes, and only then`() = details("Example") {
        onNodeWithContentDescription("Edit").performClick()
        onNodeWithContentDescription("Close").performClick()
        onNodeWithText("Discard your changes?").assertDoesNotExist()
        onNodeWithContentDescription("Edit").performClick()
        onNodeWithText("Note").performScrollTo().performTextInput("new")
        onNodeWithContentDescription("Close").performClick()
        onNodeWithText("Discard your changes?").assertIsDisplayed()
        onNodeWithText("Keep editing").performClick()
        onNodeWithContentDescription("Close").performClick()
        onNodeWithText("Discard").performClick()
        onNodeWithContentDescription("Edit").assertIsDisplayed()
        assertEquals("", stored("Example").content.note)
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `says if a change was not saved, and keeps the input`() = details("Example") {
        phone.files.failure = StoreResult.STORAGE_FULL
        onNodeWithContentDescription("Edit").performClick()
        replace("Account", "bob")
        click("Save")
        onNodeWithText("The phone’s storage is full", substring = true).assertExists()
        onNodeWithText("bob").assertExists()
        phone.files.failure = null
        click("Try again")
        waitForIdle()
        assertEquals("bob", stored("Example").content.account)
    }

    @Test
    fun `an entry that another device has deleted is gone`() = details("Example") {
        val id = stored("Example").id
        runBlocking {
            phone.lock.session.value?.change { vault -> vault.copy(entries = vault.entries.filter { it.id != id }) }
        }
        waitForIdle()
        onNodeWithText("This entry is gone").assertIsDisplayed()
        click("Back")
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }

    private companion object {
        const val RICH = "Bücher & <Co>"
    }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.replace(field: String, text: String) =
    onNodeWithText(field).performScrollTo().performTextReplacement(text)

package de.drehtuer.nextauth.ui.details

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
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
        click("Open the link")
        assertEquals(listOf("https://example.org/?a=1&b=2"), phone.requests)
    }

    @Test
    fun `without a link or a code, there is no action for them`() = details("Example without a code") {
        onNodeWithText("Edit").assertIsDisplayed()
        onNodeWithText("Open the link").assertDoesNotExist()
        onNodeWithText("Show the key").assertDoesNotExist()
    }

    @Test
    fun `renaming keeps the code`() = details("Example") {
        val before = stored("Example")
        click("Edit")
        onNodeWithText("None").performScrollTo().assertIsSelected()
        replace("Provider", "Example Shop")
        click("Work")
        click("Save")
        waitForIdle()
        onNodeWithText("Edit").performScrollTo().assertIsDisplayed()
        val after = stored("Example Shop")
        assertEquals(before.content.parameters, after.content.parameters)
        assertEquals("Work", phone.storedVault().folders.single { it.id == after.folder }.name)
    }

    @Test
    fun `rejects a link that is no web address`() = details("Example") {
        click("Edit")
        replace("Link (optional)", "javascript:alert(1)")
        click("Save")
        onNodeWithText("The link has to begin with", substring = true, useUnmergedTree = true).assertExists()
        assertEquals("", stored("Example").content.link)
    }

    @Test
    fun `asks before discarding changes, and only then`() = details("Example") {
        click("Edit")
        onNodeWithContentDescription("Back").performClick()
        onNodeWithText("Discard the changes?").assertDoesNotExist()
        click("Edit")
        onNodeWithText("Note (optional)").performScrollTo().performTextInput("new")
        onNodeWithContentDescription("Back").performClick()
        onNodeWithText("Cancel").performClick()
        onNodeWithContentDescription("Back").performClick()
        onNodeWithText("Discard").performClick()
        onNodeWithText("Edit").performScrollTo().assertIsDisplayed()
        assertEquals("", stored("Example").content.note)
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `says if a change was not saved, and keeps the input`() = details("Example") {
        phone.files.failure = StoreResult.STORAGE_FULL
        click("Edit")
        replace("Account", "bob")
        click("Save")
        onNodeWithText("Not saved, because the storage is full", substring = true).assertExists()
        onNodeWithText("bob").assertExists()
    }

    @Test
    fun `an entry that another device has deleted is gone`() = details("Example") {
        val id = stored("Example").id
        runBlocking {
            phone.lock.session.value?.change { vault -> vault.copy(entries = vault.entries.filter { it.id != id }) }
        }
        waitForIdle()
        onNodeWithText("This entry no longer exists.").assertIsDisplayed()
    }

    private companion object {
        const val RICH = "Bücher & <Co>"
    }
}

@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.replace(field: String, text: String) =
    onNodeWithText(field).performScrollTo().performTextReplacement(text)

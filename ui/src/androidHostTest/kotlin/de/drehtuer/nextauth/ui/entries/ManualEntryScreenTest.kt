package de.drehtuer.nextauth.ui.entries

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
import de.drehtuer.nextauth.domain.otp.Base32
import de.drehtuer.nextauth.domain.otp.OtpAlgorithm
import de.drehtuer.nextauth.domain.vault.ChangeResult
import de.drehtuer.nextauth.domain.vault.EntryProblem
import de.drehtuer.nextauth.domain.vault.StoreResult
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Manual input and duplicates by the scenarios of the `entry-import` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ManualEntryScreenTest {
    private val phone = TestPhone(testVault()).unlocked()

    private fun onScreen(test: ComposeUiTest.() -> Unit) {
        phone.app.open(Screen.ManualEntry)
        showApp(phone, test)
    }

    private fun ComposeUiTest.type(field: String, text: String) =
        onNodeWithText(field).performScrollTo().performTextInput(text)

    private fun ComposeUiTest.assertShown(text: String) =
        onNodeWithText(text, substring = true, useUnmergedTree = true).performScrollTo().assertIsDisplayed()

    @Test
    fun `adds a typed key and shows its code`() = onScreen {
        type("Provider", "GitHub")
        type("Account", "bob")
        type("Key", "jbsw y3dp ehpk 3pxp")
        click("Add the entry")
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
        assertTrue(spoken("GitHub").startsWith("GitHub, bob, "))
        onNodeWithContentDescription("Copy the code").assertIsDisplayed()
        onNodeWithText("GitHub added. Enter this code on the website.").assertIsDisplayed()
    }

    @Test
    fun `names all problems and adds nothing`() = onScreen {
        type("Link to the website (optional)", "javascript:alert(1)")
        click("Add the entry")
        for (problem in EntryProblem.entries - EntryProblem.INVALID_PERIOD) {
            val text = if (problem == EntryProblem.INVALID_KEY) "Enter the key" else problem.text
            onNodeWithText(text, useUnmergedTree = true).assertExists()
        }
        type("Key", "jbsw 1")
        onNodeWithText("Enter the key", useUnmergedTree = true).assertDoesNotExist()
        click("Add the entry")
        onNodeWithText(EntryProblem.INVALID_KEY.text, useUnmergedTree = true).assertExists()
        // Either of them is enough.
        type("Account", "bob")
        onNodeWithText(EntryProblem.NO_NAME.text, useUnmergedTree = true).assertDoesNotExist()
        assertEquals(Screen.ManualEntry, phone.screen)
    }

    @Test
    fun `the advanced settings have the usual values, and can be changed`() = onScreen {
        onNodeWithText("SHA-1").assertDoesNotExist()
        click("Advanced settings")
        onNodeWithText("SHA-1").performScrollTo().assertIsSelected()
        onNodeWithText("6 digits").performScrollTo().assertIsSelected()
        click("SHA-512")
        click("8 digits")
        onNodeWithText("Seconds per code").performScrollTo().performTextReplacement("301")
        type("Provider", "GitHub")
        type("Key", "jbswy3dpehpk3pxp")
        click("Add the entry")
        assertShown("Enter 1 to 300 seconds")
        onNodeWithText("Seconds per code").performScrollTo().performTextReplacement("60")
        click("Add the entry")
        waitForIdle()
        val parameters = checkNotNull(phone.storedVault().entries.last().content.parameters)
        assertEquals(OtpAlgorithm.SHA512, parameters.algorithm)
        assertEquals(8 to 60, parameters.digits to parameters.period)
    }

    @Test
    fun `the entry can be put into a folder`() = onScreen {
        click("Top level")
        onNodeWithText("Work / Mail").performClick()
        onNodeWithText("Top level").assertDoesNotExist()
        type("Provider", "GitHub")
        type("Key", "jbswy3dpehpk3pxp")
        click("Add the entry")
        waitForIdle()
        val vault = phone.storedVault()
        assertEquals("Mail", vault.folders.single { it.id == vault.entries.last().folder }.name)
    }

    @Test
    fun `names the existing entry with the same key and asks`() {
        val key = Base32.encode("a made-up key".encodeToByteArray())
        onScreen {
            type("Account", "bob")
            type("Key", key)
            click("Add the entry")
            onNodeWithText("Example, alice uses the same key", substring = true).assertIsDisplayed()
            onNodeWithText("Cancel").performClick()
            assertEquals(Screen.ManualEntry, phone.screen)
            click("Add the entry")
            onNodeWithText("Add another one").performClick()
            waitForIdle()
            assertEquals(Screen.EntryList, phone.screen)
        }
    }

    @Test
    fun `says if the entry was not saved`() = onScreen {
        phone.files.failure = StoreResult.STORAGE_FULL
        type("Provider", "GitHub")
        type("Key", "jbswy3dpehpk3pxp")
        click("Add the entry")
        assertShown("The phone’s storage is full")
        assertTrue("could not write" in ChangeResult.FAILED.failureNotice.text)
        phone.files.failure = null
        click("Try again")
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `asks before discarding what was typed`() = onScreen {
        type("Provider", "GitHub")
        onNodeWithContentDescription("Back").performClick()
        onNodeWithText("Discard this entry?").assertIsDisplayed()
        onNodeWithText("Keep editing").performClick()
        onNodeWithContentDescription("Back").performClick()
        onNodeWithText("Discard").performClick()
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }
}

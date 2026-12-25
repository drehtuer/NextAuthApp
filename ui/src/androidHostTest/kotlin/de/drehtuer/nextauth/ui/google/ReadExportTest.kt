package de.drehtuer.nextauth.ui.google

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.entries.tapText
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Reading the codes of an export, by the scenarios of the `entry-import` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class ReadExportTest {
    private val phone = TestPhone(testVault()).unlocked()
    private val before = phone.storedVault()

    private fun ComposeUiTest.assertRead(number: String) = onNodeWithText("$number codes read").assertExists()

    @Test
    fun `explains the export and asks for the camera only when scanning starts`() = phone.onImport {
        onNodeWithText("Bring your codes from Google Authenticator").assertIsDisplayed()
        onNodeWithText("choose “Transfer accounts”", substring = true).assertExists()
        assertEquals(emptyList(), phone.requests)
        press("Scan the codes")
        assertEquals(listOf("camera"), phone.requests)
        onNodeWithText("Camera picture").assertIsDisplayed()
        // Back leads to the explanation as long as nothing was read.
        runOnIdle { phone.app.back() }
        onNodeWithText("Bring your codes from Google Authenticator").assertIsDisplayed()
        runOnIdle { phone.app.back() }
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `counts the codes in any order and goes on by itself after the last one`() = phone.onImport {
        press("Scan the codes")
        onNodeWithText("Point the camera at a code of the export.").assertExists()
        scan(phone, oneOfThree(2))
        assertRead("1 of 3")
        onNodeWithContentDescription("1 of 3 read").assertExists()
        onNodeWithText("Tap the next code. The order does not matter.").assertExists()
        scan(phone, oneOfThree(0))
        assertRead("2 of 3")
        scan(phone, oneOfThree(1))
        onNodeWithText("3 entries found").assertIsDisplayed()
        assertEquals(before, phone.storedVault())
    }

    @Test
    fun `says that a code was read before or belongs to another export`() = phone.onImport {
        press("Scan the codes")
        scan(phone, oneOfThree(0))
        scan(phone, oneOfThree(0))
        onNodeWithText("You have already read this code").assertExists()
        onNodeWithText("Show one of the missing ones.").assertExists()
        scan(phone, oneOfThree(1, id = 8))
        onNodeWithText("This code belongs to another export").assertExists()
        onNodeWithText("Finish this one first.").assertExists()
        assertRead("1 of 3")
        scan(phone, oneOfThree(1))
        onNodeWithText("This code belongs to another export").assertDoesNotExist()
        scan(phone, oneOfThree(1))
        onNodeWithText("Show the missing one.").assertExists()
    }

    @Test
    fun `says that a code is not part of an export`() = phone.onImport {
        press("Scan the codes")
        scan(phone, "https://example.org")
        onNodeWithText("This code is not part of an export").assertExists()
        scan(phone, oneOfThree(0))
        onNodeWithText("This code is not part of an export").assertDoesNotExist()
        assertRead("1 of 3")
    }

    @Test
    fun `asks before going on without the missing codes`() = phone.onImport {
        press("Scan the codes")
        scan(phone, oneOfThree(0))
        press("Go on with 1 code")
        onNodeWithText("2 codes are missing").assertIsDisplayed()
        onNodeWithText("You have read 1 of 3. The entries of the missing ones are not imported.", substring = true)
            .assertExists()
        tapText("Scan them")
        onNodeWithText("2 codes are missing").assertDoesNotExist()
        scan(phone, oneOfThree(2))
        press("Go on with 2 codes")
        onNodeWithText("One code is missing").assertIsDisplayed()
        onNodeWithText("Scan it").assertExists()
        tapText("Go on without it")
        onNodeWithText("2 entries found").assertIsDisplayed()
        // The missing one can still be read.
        runOnIdle { phone.app.back() }
        assertRead("2 of 3")
        assertEquals(before, phone.storedVault())
    }

    @Test
    fun `asks before what was read is lost`() = phone.onImport {
        press("Scan the codes")
        scan(phone, oneOfThree(0))
        onNodeWithContentDescription("Back").performClick()
        onNodeWithText("Stop the import?").assertIsDisplayed()
        onNodeWithText("You have read 1 code. Nothing has been imported yet.").assertExists()
        tapText("Go on reading")
        assertRead("1 of 3")
        runOnIdle { phone.app.back() }
        tapText("Stop")
        assertEquals(Screen.EntryList, phone.screen)
        assertEquals(before, phone.storedVault())
    }
}

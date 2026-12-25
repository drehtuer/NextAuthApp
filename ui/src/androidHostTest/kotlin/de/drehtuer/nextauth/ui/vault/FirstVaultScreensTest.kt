package de.drehtuer.nextauth.ui.vault

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import androidx.test.core.app.ApplicationProvider
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.common.PickedFile
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class FirstVaultScreensTest {
    private val phone = TestPhone()
    private val first = "Passphrase"
    private val ofFile = "Passphrase of this file"
    private val second = "Repeat the passphrase"

    /** The keys of `abcdefghijkl`. */
    private val letters =
        listOf(Key.A, Key.B, Key.C, Key.D, Key.E, Key.F, Key.G, Key.H, Key.I, Key.J, Key.K, Key.L)

    private fun onPhone(test: ComposeUiTest.() -> Unit) = showApp(phone, test)

    @Test
    fun `the first start offers three ways`() = onPhone {
        click("Open a KeePass file")
        assertEquals(1, phone.picks)
        click("Create a new vault")
        assertEquals(Screen.CreateVault, phone.screen)
        onNodeWithContentDescription("Back").performClick()
        click("Open one from Nextcloud")
        assertEquals(Screen.Connect(hasVault = false), phone.screen)
    }

    @Test
    fun `creates a vault only after the reminder was confirmed`() = onPhone {
        click("Create a new vault")
        onNodeWithText("Nobody can reset this passphrase").assertIsDisplayed()
        onNodeWithText(first).performTextInput(PASSPHRASE)
        onNodeWithText(second).performTextInput(PASSPHRASE)
        click("Create the vault")
        onNodeWithText("Confirm this to go on").performScrollTo().assertIsDisplayed()
        assertNull(phone.files.vault)

        click("I have stored it outside this phone")
        click("Create the vault")
        waitForIdle()
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
        phone.storedVault()
    }

    @Test
    fun `the passphrase is hidden until the user wants to see it`() = onPhone {
        click("Create a new vault")
        onNodeWithText(first).performTextInput(PASSPHRASE)
        mainClock.advanceTimeBy(5_000)
        assertEquals("•".repeat(PASSPHRASE.length), shownIn(first))
        onAllNodesWithContentDescription("Show the passphrase").onFirst().performClick()
        waitForIdle()
        assertEquals(PASSPHRASE, shownIn(first))
        onNodeWithContentDescription("Hide the passphrase").performClick()
        waitForIdle()
        assertEquals("•".repeat(PASSPHRASE.length), shownIn(first))
    }

    @Test
    fun `a device that types the passphrase and Enter opens the vault`() {
        val vault = testVault()
        phone.app.vaultFileChosen(phone.vaultFile(vault, "abcdefghijkl2"))
        onPhone {
            onNodeWithText("backup.kdbx").assertIsDisplayed()
            onNodeWithText(ofFile).assertIsFocused().performKeyInput {
                for (key in letters) pressKey(key)
                pressKey(Key.Two)
                pressKey(Key.Enter)
            }
            waitForIdle()
            assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
            assertEquals(vault, phone.storedVault("abcdefghijkl2"))
        }
    }

    @Test
    fun `Enter leads from the passphrase to its repetition, and then creates the vault`() = onPhone {
        click("Create a new vault")
        click("I have stored it outside this phone")
        onNodeWithText(first).performScrollTo().performTextInput(PASSPHRASE)
        onNodeWithText(first).performKeyInput { pressKey(Key.Enter) }
        onNodeWithText(second).assertIsFocused().performTextInput(PASSPHRASE)
        onNodeWithText(second).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
    }

    @Test
    fun `a wrong passphrase is named, and another file can be chosen`() {
        phone.app.vaultFileChosen(phone.vaultFile(testVault()))
        onPhone {
            onNodeWithText(ofFile).performTextInput("another passphrase")
            click("Open")
            onNodeWithText(
                "Wrong passphrase, or the file also needs a key file or hardware key",
                useUnmergedTree = true,
            )
                .performScrollTo().assertIsDisplayed()
            click("Choose another file")
            assertEquals(1, phone.picks)
        }
    }

    @Test
    fun `while the vault is opened, nothing else can be started`() {
        val content = CompletableDeferred<ByteArray?>()
        phone.app.vaultFileChosen(PickedFile("a.kdbx") { content.await() })
        onPhone {
            onNodeWithText("Open").assertIsNotEnabled()
            onNodeWithText(ofFile).performTextInput(PASSPHRASE)
            click("Open")
            onNodeWithText("Opening the vault…").assertIsDisplayed()
            onNodeWithText("Open").assertDoesNotExist()
            onNodeWithText("Choose another file").assertDoesNotExist()
            content.complete(null)
            waitForIdle()
            onNodeWithText("The file could not be read").assertIsDisplayed()
            onNodeWithText(ofFile).assertDoesNotExist()
            click("Choose another file")
            assertEquals(1, phone.picks)
        }
    }

    @Test
    fun `passphrase fields accept pasted text`() {
        phone.app.vaultFileChosen(phone.vaultFile(testVault()))
        onPhone {
            val clipboard = ApplicationProvider.getApplicationContext<Application>()
                .getSystemService(ClipboardManager::class.java)
            clipboard.setPrimaryClip(ClipData.newPlainText("", PASSPHRASE))
            onNodeWithText(ofFile).performSemanticsAction(SemanticsActions.PasteText)
            waitForIdle()
            click("Open")
            waitForIdle()
            assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
        }
    }
}

/** The text as it is drawn, which can differ from the entered one. */
@OptIn(ExperimentalTestApi::class)
private fun ComposeUiTest.shownIn(field: String): String {
    val layouts = mutableListOf<TextLayoutResult>()
    onNodeWithText(field).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
    return layouts.single().layoutInput.text.text
}

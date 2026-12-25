package de.drehtuer.nextauth.ui.connect

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Connecting a phone that has no vault. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class OpenFromNextcloudTest {
    private val phone = TestPhone()

    @Test
    fun `an empty phone opens the vault from Nextcloud`() {
        phone.putOnServer(SERVER_PASSPHRASE)
        connect(phone) {
            logIn(phone)
            click("Use this place")
            waitForIdle()
            onNodeWithText("Your vault is already there").assertExists()
            onNodeWithText("Merge the two").assertDoesNotExist()
            click("Open this vault")
            onNodeWithText(PASSPHRASE_FIELD).performTextInput("wrong")
            click("Open")
            waitForIdle()
            onNodeWithText("Wrong passphrase", substring = true).assertExists()
            onNodeWithText(PASSPHRASE_FIELD).performTextReplacement(SERVER_PASSPHRASE)
            click("Open")
            waitForIdle()
            assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
            assertContentEquals(phone.server.remote.file, phone.files.vault)
            assertNull(phone.logins.current)
            assertEquals(TEST_ACCOUNT, phone.storage.credentials.account)
        }
    }

    @Test
    fun `an empty phone cannot open what is not there or damaged`() = connect(phone) {
        logIn(phone)
        click("Use this place")
        waitForIdle()
        onNodeWithText("There is no vault at this place").assertExists()
        phone.server.remote.put("FAKE 0".encodeToByteArray())
        click("Use this place")
        waitForIdle()
        click("Open this vault")
        onNodeWithText(PASSPHRASE_FIELD).performTextInput(SERVER_PASSPHRASE)
        click("Open")
        waitForIdle()
        onNodeWithText("This file is damaged").assertExists()
        phone.app.back()
        assertFalse(phone.files.exists())
    }

    @Test
    fun `the user waits while the vault is looked for and opened`() {
        phone.putOnServer(SERVER_PASSPHRASE)
        connect(phone) {
            logIn(phone)
            var answer = CompletableDeferred<Unit>()
            phone.server.remote.beforeRequest = { answer.await() }
            click("Use this place")
            waitForIdle()
            onNodeWithText("Checking cloud.example.org…").assertExists()
            phone.app.back()
            assertEquals(Screen.Connect(hasVault = false), phone.screen)
            answer.complete(Unit)
            waitForIdle()
            answer = CompletableDeferred()
            click("Open this vault")
            onNodeWithText(PASSPHRASE_FIELD).performTextInput(SERVER_PASSPHRASE)
            click("Open")
            waitForIdle()
            onNodeWithText("Opening the vault…").assertExists()
            answer.complete(Unit)
            waitForIdle()
            assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
        }
    }
}

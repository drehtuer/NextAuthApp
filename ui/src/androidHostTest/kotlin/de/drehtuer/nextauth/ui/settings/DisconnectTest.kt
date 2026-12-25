package de.drehtuer.nextauth.ui.settings

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Disconnecting by the scenarios of the `nextcloud-sync` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class DisconnectTest {
    private val phone = TestPhone(testVault()).apply { lockWith(null) }
    private val remote = phone.storage.nextcloud.remote
    private val logins = phone.storage.nextcloud.logins

    private fun settings(isConnected: Boolean = true, test: ComposeUiTest.() -> Unit) {
        if (isConnected) phone.storage.connect()
        phone.restart()
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        phone.app.open(Screen.Settings)
        showApp(phone, test)
    }

    /** Presses the button of the question, which has the same text as the row behind it. */
    private fun ComposeUiTest.disconnect() {
        click("Disconnect")
        phone.model<SettingsModel>().disconnect.disconnect()
        waitForIdle()
    }

    @Test
    fun `disconnecting asks first`() = settings {
        click("Disconnect")
        onNodeWithText("Disconnect from Nextcloud?").assertExists()
        onNodeWithText("not on Nextcloud yet", substring = true).assertDoesNotExist()
        onNodeWithText("Stay connected").performClick()
        waitForIdle()
        onNodeWithText("Disconnect from Nextcloud?").assertDoesNotExist()
        assertEquals(TEST_ACCOUNT, phone.storage.credentials.account)
    }

    @Test
    fun `disconnecting revokes the access and leaves the vault on both sides`() = settings {
        val file = remote.file
        disconnect()
        onNodeWithText("There is no copy of your vault yet").assertExists()
        assertEquals(listOf("revoke app-password"), logins.requests)
        assertNull(phone.storage.credentials.account)
        assertTrue(phone.files.exists())
        assertContentEquals(file, remote.file)
        onNodeWithText("Disconnected on this phone only").assertDoesNotExist()
    }

    @Test
    fun `warns about changes that are waiting, and about access that is left`() {
        remote.problem = null
        settings {
            remote.problem = RemoteProblem.UNREACHABLE
            logins.canRevoke = false
            runBlocking { phone.lock.session.value?.change { it.copy(entries = it.entries.drop(1)) } }
            waitForIdle()
            click("Disconnect")
            onNodeWithText("1 change is not on Nextcloud yet").assertExists()
            onNodeWithText("Stay connected").performClick()
            disconnect()
            onNodeWithText("Disconnected on this phone only").performScrollTo().assertExists()
        }
    }

    @Test
    fun `the user waits while the access is revoked`() = settings {
        val answer = CompletableDeferred<Unit>()
        logins.duringRequest = { answer.await() }
        disconnect()
        onNodeWithText("Disconnecting…").assertExists()
        phone.app.back()
        assertEquals(Screen.Settings, phone.screen)
        answer.complete(Unit)
        waitForIdle()
        onNodeWithText("There is no copy of your vault yet").assertExists()
    }

    @Test
    fun `a failure can be repeated`() = settings {
        phone.storage.credentials.fails = true
        disconnect()
        onNodeWithText("Not saved. Nothing has changed.").assertExists()
        phone.storage.credentials.fails = false
        click("Try again")
        waitForIdle()
        onNodeWithText("There is no copy of your vault yet").assertExists()
    }

    @Test
    fun `after removing the vault, the user knows if the access is left`() {
        logins.canRevoke = false
        phone.storage.connect()
        phone.restart()
        showApp(phone) {
            runBlocking { phone.lock.remove() }
            waitForIdle()
            onNodeWithText("The vault is removed").assertExists()
            assertFalse(phone.files.exists())
        }
    }
}

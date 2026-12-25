package de.drehtuer.nextauth.ui.sync

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.vault.PassphraseHash
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.common.recentTimeText
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The status by the scenarios of the `nextcloud-sync` spec. What each status says is in [SyncTextsTest]. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class SyncSheetTest {
    private val phone = TestPhone(testVault()).apply { lockWith(null) }
    private val remote = phone.storage.nextcloud.remote
    private val synced = "Nextcloud: synced ${recentTimeText(phone.time, phone.time)}"

    private fun list(isConnected: Boolean = true, test: ComposeUiTest.() -> Unit) {
        if (isConnected) phone.storage.connect()
        phone.restart()
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        showApp(phone, test)
    }

    private fun ComposeUiTest.openSheet(icon: String) {
        onNodeWithContentDescription(icon).performClick()
        waitForIdle()
    }

    @Test
    fun `without a connection it says that there is no copy, and leads to one`() = list(isConnected = false) {
        openSheet("No Nextcloud connected")
        onNodeWithText("There is no copy of your vault").assertExists()
        onNodeWithText("Export a copy").performClick()
        waitForIdle()
        assertEquals(listOf("copy"), phone.requests.map { it.substringBefore(" ") })
        onNodeWithText("There is no copy of your vault").assertDoesNotExist()
        openSheet("No Nextcloud connected")
        onNodeWithText("Connect Nextcloud").performClick()
        waitForIdle()
        assertEquals(Screen.Connect(hasVault = true), phone.screen)
    }

    @Test
    fun `tells when it was synchronised, and synchronises again`() = list {
        openSheet(synced)
        onNodeWithText("Synced").assertExists()
        onNodeWithText("alice on cloud.example.org").assertExists()
        val before = remote.requests.size
        onNodeWithText("Synchronise now").performClick()
        waitForIdle()
        assertTrue(remote.requests.size > before)
    }

    @Test
    fun `a slow server does not delay the entries`() {
        val answer = CompletableDeferred<Unit>()
        remote.beforeRequest = { answer.await() }
        list {
            onNodeWithContentDescription("Show the code of Example, alice").performClick()
            onNodeWithContentDescription("Copy the code").assertExists()
            openSheet("Nextcloud: syncing")
            onNodeWithText("You can use all codes meanwhile.").assertExists()
            onNodeWithText("Synchronise now").assertDoesNotExist()
            answer.complete(Unit)
            waitForIdle()
            onNodeWithText("Synced").assertExists()
        }
    }

    @Test
    fun `without a connection the changes wait`() = list {
        remote.problem = RemoteProblem.UNREACHABLE
        runBlocking { phone.lock.session.value?.change { it.copy(entries = it.entries.drop(1)) } }
        waitForIdle()
        openSheet("Nextcloud: offline")
        onNodeWithText("1 change will upload later.", substring = true).assertExists()
        remote.problem = null
        onNodeWithText("Try now").performClick()
        waitForIdle()
        onNodeWithText("Synced").assertExists()
        assertContentEquals(phone.files.vault, remote.file)
    }

    @Test
    fun `asks whether to upload a missing file again`() = list {
        remote.put(null)
        openSheet(synced)
        onNodeWithText("Synchronise now").performClick()
        waitForIdle()
        onNodeWithText("The file is gone from your Nextcloud").assertExists()
        onNodeWithText("Not now").performClick()
        waitForIdle()
        onNodeWithText("The file is gone from your Nextcloud").assertDoesNotExist()
        openSheet("Nextcloud: file missing")
        onNodeWithText("Upload it again").performClick()
        waitForIdle()
        assertContentEquals(phone.files.vault, remote.file)
    }

    @Test
    fun `asks for a passphrase that was changed on another device`() {
        val new = "a new passphrase"
        list {
            remote.put(phone.storage.codec.encode(testVault(), PassphraseHash.of(new)))
            phone.sync.synchronise()
            waitForIdle()
            openSheet("Nextcloud: new passphrase needed")
            onNodeWithText("Go on").assertIsNotEnabled()
            onNodeWithText("New passphrase").performImeAction()
            onNodeWithText("New passphrase").performTextInput("wrong")
            onNodeWithText("Go on").performClick()
            waitForIdle()
            onNodeWithText("Wrong passphrase").assertExists()
            onNodeWithText("New passphrase").performTextReplacement(new)
            onNodeWithText("Wrong passphrase").assertDoesNotExist()
            onNodeWithText("New passphrase").performImeAction()
            waitForIdle()
            onNodeWithText("Synced").assertExists()
            assertTrue(phone.storedVault(new).entries.isNotEmpty())
        }
    }

    @Test
    fun `revoked access leads to signing in again`() {
        remote.problem = RemoteProblem.ACCESS_REJECTED
        list {
            openSheet("Nextcloud: signed out")
            click("Sign in")
            waitForIdle()
            assertEquals(Screen.Connect(hasVault = true), phone.screen)
            onNodeWithText("Sign in to Nextcloud again").assertExists()
        }
    }

    @Test
    fun `names the reason of a failure`() {
        remote.problem = RemoteProblem.STORAGE_FULL
        list {
            openSheet("Nextcloud: sync failed")
            onNodeWithText("Your Nextcloud has no space left").assertExists()
            onNodeWithText("Synchronise now").assertExists()
        }
    }
}

package de.drehtuer.nextauth.ui.connect

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.nextcloud.PollResult
import de.drehtuer.nextauth.domain.nextcloud.RemotePath
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.nextcloud.TEST_LOGIN
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The first connection of a vault, and signing in again. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class ConnectVaultTest {
    private val phone = TestPhone(testVault()).unlocked()

    @Test
    fun `the first connection uploads the vault and names server and account`() = connect(phone) {
        onNodeWithText("Go on").assertIsNotEnabled()
        logIn(phone)
        assertEquals(listOf(TEST_LOGIN.loginUrl), phone.requests)
        onNodeWithText("NextAuth/auth.kdbx").assertExists()
        click("Use this place")
        waitForIdle()
        for (text in listOf("Connected", "cloud.example.org", "alice", "NextAuth/auth.kdbx")) {
            onNodeWithText(text).assertExists()
        }
        assertContentEquals(phone.files.vault, phone.server.remote.file)
        click("Done")
        waitForIdle()
        assertEquals(Screen.Settings, phone.screen)
        assertNull(phone.logins.current)
        assertEquals(TEST_ACCOUNT, phone.storage.credentials.account)
    }

    @Test
    fun `the place has to be a KeePass file`() = connect(phone) {
        logIn(phone)
        onNodeWithText("File on your Nextcloud").performTextReplacement("Notes/list.txt")
        onNodeWithText("File on your Nextcloud").performImeAction()
        waitForIdle()
        onNodeWithText("Enter a file name that ends with .kdbx", substring = true).assertExists()
        assertEquals(emptyList(), phone.server.remote.requests)
    }

    @Test
    fun `says why the upload failed`() = connect(phone) {
        logIn(phone)
        phone.server.remote.problem = RemoteProblem.STORAGE_FULL
        click("Use this place")
        waitForIdle()
        onNodeWithText("Your Nextcloud has no space left").assertExists()
        phone.server.remote.problem = RemoteProblem.SERVER_ERROR
        click("Use this place")
        waitForIdle()
        onNodeWithText("Try again later.").assertExists()
    }

    @Test
    fun `access that is rejected at once leads to another login`() = connect(phone) {
        logIn(phone)
        phone.server.remote.problem = RemoteProblem.ACCESS_REJECTED
        click("Use this place")
        waitForIdle()
        onNodeWithText("Sign in to Nextcloud again").assertExists()
        click("Log in with the browser")
        waitForIdle()
        onNodeWithText("Log in with your browser").assertExists()
        assertTrue("revoke app-password" in phone.login.requests)
        assertEquals(2, phone.requests.size)
    }

    @Test
    fun `signing in again needs no address and no place`() {
        phone.storage.connect()
        phone.server.remote.problem = RemoteProblem.ACCESS_REJECTED
        phone.restart()
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        connect(phone) {
            onNodeWithText("cloud.example.org no longer accepts this app.", substring = true).assertExists()
            onNodeWithText(RemotePath.DEFAULT.toString()).assertExists()
            click("Log in with the browser")
            waitForIdle()
            phone.logins.focusChanged(false)
            val account = TEST_ACCOUNT.copy(appPassword = "another")
            phone.login.pollResult = PollResult.Granted(account)
            phone.server.remote.problem = null
            phone.logins.focusChanged(true)
            waitForIdle()
            onNodeWithText("Connected").assertExists()
            assertEquals(account, phone.storage.credentials.account)
        }
    }
}

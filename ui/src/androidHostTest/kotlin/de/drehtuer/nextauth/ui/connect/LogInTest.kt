package de.drehtuer.nextauth.ui.connect

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.nextcloud.LoginProblem
import de.drehtuer.nextauth.domain.nextcloud.PollResult
import de.drehtuer.nextauth.domain.nextcloud.StartResult
import de.drehtuer.nextauth.domain.nextcloud.TEST_ACCOUNT
import de.drehtuer.nextauth.domain.nextcloud.TEST_LOGIN
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.left
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Logging in in the browser by the scenarios of the `nextcloud-sync` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class LogInTest {
    private val phone = TestPhone(testVault()).unlocked()

    @Test
    fun `plain HTTP and other wrong addresses are refused without a request`() = connect(phone) {
        enterAddress("http://cloud.example.org")
        onNodeWithText("Only https is supported, because http is not encrypted").assertExists()
        enterAddress("cloud example")
        onNodeWithText("This is not an address. It looks like cloud.example.org").assertExists()
        onNodeWithText(ADDRESS).performTextInput("x")
        onNodeWithText("This is not an address. It looks like cloud.example.org").assertDoesNotExist()
        assertEquals(emptyList(), phone.login.requests)
    }

    @Test
    fun `without a Nextcloud at the address no browser opens`() {
        phone.login.startResult = StartResult.Failed(LoginProblem.NOT_NEXTCLOUD)
        connect(phone) {
            enterAddress()
            onNodeWithText("There is no Nextcloud at this address.", substring = true).assertExists()
            assertEquals(emptyList(), phone.requests)
            phone.login.startResult = StartResult.Started(TEST_LOGIN)
            click("Try again")
            waitForIdle()
            onNodeWithText("Log in with your browser").assertExists()
        }
    }

    @Test
    fun `the user can leave while the server is slow`() {
        val answer = CompletableDeferred<Unit>()
        phone.login.duringRequest = { answer.await() }
        connect(phone) {
            enterAddress()
            onNodeWithText("Checking cloud.example.org…").assertExists()
            onNodeWithContentDescription("Back").performClick()
            waitForIdle()
            assertEquals(Screen.Settings, phone.screen)
            answer.complete(Unit)
            waitForIdle()
            assertEquals(emptyList(), phone.requests)
        }
    }

    @Test
    fun `returning without access offers the page again or cancelling`() = connect(phone) {
        enterAddress()
        phone.logins.focusChanged(false)
        phone.logins.focusChanged(true)
        waitForIdle()
        onNodeWithText("Access is not allowed yet. Confirm it in the browser.").assertExists()
        click("Open the login page again")
        waitForIdle()
        assertEquals(2, phone.requests.size)
        phone.login.pollResult = PollResult.Failed(LoginProblem.UNREACHABLE)
        click("Check now")
        waitForIdle()
        onNodeWithText("The server cannot be reached.", substring = true).assertExists()
        click("Cancel")
        waitForIdle()
        assertEquals(Screen.Settings, phone.screen)
        assertNull(phone.storage.credentials.account)
    }

    @Test
    fun `an expired login can be started again`() = connect(phone) {
        enterAddress()
        phone.logins.focusChanged(false)
        phone.storage.time += 20.minutes
        phone.logins.focusChanged(true)
        waitForIdle()
        onNodeWithText("The login has expired").assertExists()
        click("Start again")
        waitForIdle()
        onNodeWithText(ADDRESS).assertExists()
    }

    @Test
    fun `if the app was locked meanwhile, the login goes on after unlocking`() = connect(phone) {
        enterAddress()
        phone.app.left()
        phone.logins.focusChanged(false)
        phone.lock.lock()
        phone.login.pollResult = PollResult.Granted(TEST_ACCOUNT)
        phone.logins.focusChanged(true)
        waitForIdle()
        assertEquals(Screen.Unlock(loginWaits = true), phone.screen)
        assertEquals(1, phone.login.requests.size)
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        waitForIdle()
        onNodeWithText("Where to keep the file").assertExists()
        // What was typed also stays.
        onNodeWithText("File on your Nextcloud").performTextReplacement("Other/my.kdbx")
        phone.app.left()
        phone.lock.lock()
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        waitForIdle()
        onNodeWithText("Other/my.kdbx").assertExists()
    }

    @Test
    fun `a typed address stays when the app is locked`() = connect(phone) {
        onNodeWithText(ADDRESS).performTextInput("cloud.exa")
        phone.app.left()
        phone.lock.lock()
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        waitForIdle()
        onNodeWithText("cloud.exa").assertExists()
    }

    @Test
    fun `says if the server uses another address than the entered one`() = connect(phone) {
        enterAddress("other.example.org")
        phone.logins.focusChanged(false)
        phone.login.pollResult = PollResult.Granted(TEST_ACCOUNT)
        phone.logins.focusChanged(true)
        waitForIdle()
        onNodeWithText("Your Nextcloud uses another address").assertExists()
        onNodeWithText("You entered other.example.org. The file goes to cloud.example.org.", substring = true)
            .assertExists()
    }

    @Test
    fun `says if the access of a cancelled login is left`() {
        for (tested in listOf(phone, TestPhone())) {
            connect(tested) {
                tested.login.canRevoke = false
                logIn(tested)
                onNodeWithContentDescription("Back").performClick()
                waitForIdle()
                onNodeWithText("The login is cancelled").performScrollTo().assertExists()
            }
        }
    }

    @Test
    fun `cancelling after access was granted revokes it`() = connect(phone) {
        logIn(phone)
        onNodeWithText("Your Nextcloud uses another address").assertDoesNotExist()
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
        assertEquals("revoke app-password", phone.login.requests.last())
        assertNull(phone.storage.credentials.account)
    }
}

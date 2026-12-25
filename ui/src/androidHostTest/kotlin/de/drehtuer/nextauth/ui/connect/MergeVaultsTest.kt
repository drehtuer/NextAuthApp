package de.drehtuer.nextauth.ui.connect

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import de.drehtuer.nextauth.domain.vault.TEST_TIME
import de.drehtuer.nextauth.domain.vault.listedEntries
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.common.dateTimeText
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.CompletableDeferred
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A vault on both sides at the first connection, by the scenarios of the `nextcloud-sync` spec. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class MergeVaultsTest {
    private val phone = TestPhone(testVault()).unlocked()

    @Test
    fun `two vaults with different passphrases are merged after a warning`() {
        phone.putOnServer(SERVER_PASSPHRASE)
        phone.server.remote.age = 2.hours
        connect(phone) {
            logIn(phone)
            click("Use this place")
            waitForIdle()
            onNodeWithText("There is a vault already").assertExists()
            onNodeWithText(dateTimeText(TEST_TIME - 2.hours)).assertExists()
            onNodeWithText("Open this vault").assertDoesNotExist()
            click("Merge the two")
            onNodeWithText("no longer works").assertExists()
            onNodeWithText(PASSPHRASE_FIELD).performTextInput("wrong")
            onNodeWithText("Merge").assertIsNotEnabled()
            click("I know the Nextcloud passphrase")
            click("Merge")
            waitForIdle()
            onNodeWithText("Wrong passphrase", substring = true).assertExists()
            onNodeWithText(PASSPHRASE_FIELD).performTextReplacement(SERVER_PASSPHRASE)
            onNodeWithText("Wrong passphrase", substring = true).assertDoesNotExist()
            click("Merge")
            waitForIdle()
            onNodeWithText("Connected").assertExists()
            assertContentEquals(phone.files.vault, phone.server.remote.file)
            val providers = phone.storedVault(SERVER_PASSPHRASE).listedEntries().map { it.content.provider }
            assertTrue(providers.containsAll(listOf("Server", "Example")))
        }
    }

    @Test
    fun `with the same passphrase nothing changes for the user`() {
        phone.putOnServer(PASSPHRASE)
        connect(phone) {
            logIn(phone)
            click("Use this place")
            waitForIdle()
            click("Merge the two")
            onNodeWithText("no longer works").assertDoesNotExist()
            onNodeWithText("Merge").assertIsNotEnabled()
            onNodeWithText(PASSPHRASE_FIELD).performTextInput(PASSPHRASE)
            onNodeWithText("Merge").assertIsEnabled()
            onNodeWithText(PASSPHRASE_FIELD).performImeAction()
            waitForIdle()
            onNodeWithText("Connected").assertExists()
        }
    }

    @Test
    fun `instead of merging the user can go back or choose another place`() {
        phone.putOnServer(SERVER_PASSPHRASE)
        val file = phone.server.remote.file
        connect(phone) {
            logIn(phone)
            click("Use this place")
            waitForIdle()
            click("Merge the two")
            click("Cancel")
            waitForIdle()
            onNodeWithText("There is a vault already").assertExists()
            click("Choose another place")
            waitForIdle()
            onNodeWithText("Where to keep the file").assertExists()
            assertContentEquals(file, phone.server.remote.file)
        }
    }

    @Test
    fun `the user cannot leave while the vaults are merged`() {
        phone.putOnServer(PASSPHRASE)
        connect(phone) {
            logIn(phone)
            click("Use this place")
            waitForIdle()
            val answer = CompletableDeferred<Unit>()
            phone.server.remote.beforeRequest = { answer.await() }
            click("Merge the two")
            onNodeWithText(PASSPHRASE_FIELD).performTextInput(PASSPHRASE)
            click("Merge")
            waitForIdle()
            onNodeWithText("Merging the vaults…").assertExists()
            onNodeWithContentDescription("Back").assertDoesNotExist()
            phone.app.back()
            assertEquals(Screen.Connect(hasVault = true), phone.screen)
            answer.complete(Unit)
            waitForIdle()
            onNodeWithText("Connected").assertExists()
        }
    }
}

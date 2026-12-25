package de.drehtuer.nextauth.ui.settings

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.domain.nextcloud.RemoteProblem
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
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The Nextcloud part of the settings. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h923dp")
class NextcloudSettingsTest {
    private val phone = TestPhone(testVault()).apply { lockWith(null) }
    private val remote = phone.storage.nextcloud.remote

    private fun settings(isConnected: Boolean = true, test: ComposeUiTest.() -> Unit) {
        if (isConnected) phone.storage.connect()
        phone.restart()
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        phone.app.open(Screen.Settings)
        showApp(phone, test)
    }

    @Test
    fun `without a connection it leads to one`() = settings(isConnected = false) {
        onNodeWithText("There is no copy of your vault yet").assertExists()
        onNodeWithText("Disconnect").assertDoesNotExist()
        click("Connect Nextcloud")
        waitForIdle()
        assertEquals(Screen.Connect(hasVault = true), phone.screen)
        phone.app.back()
        assertEquals(Screen.Settings, phone.screen)
    }

    @Test
    fun `shows the status in words, which leads to more`() = settings {
        onNodeWithText("alice on cloud.example.org").assertExists()
        val before = remote.requests.size
        click("Synchronise now")
        waitForIdle()
        assertTrue(remote.requests.size > before)
        remote.put(null)
        click("Synchronise now")
        waitForIdle()
        click("The file is gone from your Nextcloud")
        waitForIdle()
        onNodeWithText("Upload it again").performClick()
        waitForIdle()
        assertContentEquals(phone.files.vault, remote.file)
        phone.model<SettingsModel>().sync.close()
        waitForIdle()
        onNodeWithText("Synced ${recentTimeText(phone.time, phone.time)}").assertExists()
    }

    @Test
    fun `revoked access leads to signing in again`() {
        remote.problem = RemoteProblem.ACCESS_REJECTED
        settings {
            onNodeWithText("Synchronise now").assertDoesNotExist()
            click("Sign in")
            waitForIdle()
            onNodeWithText("Sign in to Nextcloud again").assertExists()
        }
    }
}

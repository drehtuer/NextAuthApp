package de.drehtuer.nextauth.ui.settings

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import de.drehtuer.nextauth.domain.lock.LockTime
import de.drehtuer.nextauth.domain.lock.QuickUnlockInput
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    private val phone = TestPhone(testVault()).unlocked()

    private fun settings(test: ComposeUiTest.() -> Unit) {
        phone.app.open(Screen.Settings)
        showApp(phone, test)
    }

    private fun ComposeUiTest.assertLeadsTo(row: String, screen: Screen) {
        click(row)
        waitForIdle()
        assertEquals(screen, phone.screen)
        phone.app.back()
        waitForIdle()
        assertEquals(Screen.Settings, phone.screen)
    }

    @Test
    fun `the list leads to the settings and back`() = showApp(phone) {
        onNodeWithContentDescription("More").performClick()
        onNodeWithText("Settings").performClick()
        waitForIdle()
        assertEquals(Screen.Settings, phone.screen)
        onNodeWithContentDescription("Back").performClick()
        waitForIdle()
        assertEquals(Screen.EntryList, phone.screen)
    }

    @Test
    fun `each row leads to its screen, which leads back`() = settings {
        assertLeadsTo("Quick unlock", Screen.QuickUnlockSetup(isFirst = false))
        assertLeadsTo("Change the passphrase", Screen.ChangePassphrase)
        assertLeadsTo("Recycle bin", Screen.RecycleBin(isFromSettings = true))
        assertLeadsTo("Licences", Screen.Licences)
    }

    @Test
    fun `shows what is set`() = settings {
        for (text in listOf("Passphrase only", "1 entry", "NextAuth is free software, GPL-3.0", phone.version)) {
            onNodeWithText(text).assertExists()
        }
        onNodeWithText("1 minute").assertIsSelected()
    }

    @Test
    fun `names the active method for quick unlock`() {
        val methods = mapOf(QuickUnlockInput.Fingerprint to "Fingerprint", QuickUnlockInput.Pin("135790") to "PIN")
        for ((input, name) in methods) {
            phone.lockWith(input)
            runBlocking { phone.lock.unlock(PASSPHRASE) }
            settings { onNodeWithText(name).assertExists() }
        }
    }

    @Test
    fun `the time until locking is saved at once, or says that this failed`() = settings {
        click("5 minutes")
        assertEquals(LockTime.FIVE_MINUTES, phone.storage.settingsStore.settings?.lockTime)
        phone.storage.settingsStore.fails = true
        click("At once")
        waitForIdle()
        onNodeWithText("Not saved. Nothing has changed.").assertExists()
        onNodeWithText("5 minutes").assertIsSelected()
        onNodeWithText("At once").assertIsNotSelected()
        phone.storage.settingsStore.fails = false
        click("Try again")
        waitForIdle()
        onNodeWithText("Not saved. Nothing has changed.").assertDoesNotExist()
        assertEquals(LockTime.IMMEDIATELY, phone.storage.settingsStore.settings?.lockTime)
    }
}

package de.drehtuer.nextauth.ui.lock

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.PASSPHRASE
import de.drehtuer.nextauth.ui.TestPhone
import de.drehtuer.nextauth.ui.click
import de.drehtuer.nextauth.ui.navigation.Screen
import de.drehtuer.nextauth.ui.showApp
import kotlin.test.assertEquals
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestCoroutineScheduler
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the user sees while the phone works. The storage only answers when the test lets it. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class WaitingTest {
    private val work = TestCoroutineScheduler()
    private val phone = TestPhone(testVault()).apply { storage.dispatcher = StandardTestDispatcher(work) }

    @Test
    fun `while the vault is opened, nothing can be entered`() = showApp(phone) {
        onNodeWithText("Passphrase").performTextInput(PASSPHRASE)
        click("Unlock")
        onNodeWithText("Opening your vault…").assertIsDisplayed()
        onNodeWithText("Passphrase").assertDoesNotExist()
        work.advanceUntilIdle()
        waitForIdle()
        assertEquals(Screen.QuickUnlockSetup(isFirst = true), phone.screen)
    }

    @Test
    fun `a removal that has started cannot be cancelled or started again`() = showApp(phone) {
        click("Forgot your passphrase?")
        work.advanceUntilIdle()
        onNodeWithText("Go on").performClick()
        onNodeWithText("I understand that my codes on this phone are lost").performClick()
        onNodeWithText("Remove the vault").performClick()
        onNodeWithText("Removing the vault…").assertIsDisplayed()
        onNodeWithText("Keep the vault").assertDoesNotExist()
        phone.model<UnlockModel>().removal.remove()
        work.advanceUntilIdle()
        waitForIdle()
        assertEquals(Screen.FirstStart, phone.screen)
    }
}

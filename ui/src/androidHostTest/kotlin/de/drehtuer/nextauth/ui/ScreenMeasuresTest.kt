package de.drehtuer.nextauth.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import de.drehtuer.nextauth.domain.vault.testVault
import de.drehtuer.nextauth.ui.navigation.Screen
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The sizes and gaps of the other screens in the design handoff. */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w412dp-h924dp-mdpi")
class ScreenMeasuresTest {
    private fun on(
        screen: Screen,
        phone: TestPhone = TestPhone(testVault()).unlocked(),
        test: ComposeUiTest.() -> Unit,
    ) {
        phone.app.open(screen)
        showApp(phone, test)
    }

    @Test
    fun `the parts of the settings are 16 dp apart`() = on(Screen.Settings) {
        val lastRow = onNode(hasText("Change the passphrase") and hasClickAction()).box
        assertGap(16.dp, onNodeWithText("Lock after leaving the app").box.top - lastRow.bottom)
        val choice = labelled("Lock after leaving the app")
        assertGap(16.dp, title("Nextcloud").top - choice.bottom)
        assertGap(8.dp, choice.top - onNodeWithText("Lock after leaving the app").box.bottom)
    }

    @Test
    fun `the first setup of quick unlock is 16 dp from the edges`() {
        val phone = TestPhone(testVault())
        runBlocking { phone.lock.unlock(PASSPHRASE) }
        showApp(phone) {
            assertGap(16.dp, onNodeWithText("Use the fingerprint").box.left)
            assertGap(16.dp, title("How do you want to unlock?").left)
        }
    }

    @Test
    fun `the first start says below its text what is left`() {
        val phone = TestPhone(testVault()).unlocked()
        phone.storage.nextcloud.logins.canRevoke = false
        phone.storage.connect()
        phone.restart()
        showApp(phone) {
            runBlocking { phone.lock.remove() }
            waitForIdle()
            val text = onNodeWithText("NextAuth keeps your codes", substring = true).box
            assertGap(16.dp + 16.dp, onNodeWithText("The vault is removed").box.top - text.bottom)
        }
    }

    @Test
    fun `the fields of an entry are 12 dp apart, with the texts below their titles`() = on(Screen.ManualEntry) {
        fun field(name: String) = onAllNodesWithTextAndClick(name).onFirst().box
        assertGap(12.dp, field("Account").top - field("Provider").bottom)
        onNodeWithText("Advanced settings").performScrollTo().performClick()
        waitForIdle()
        val text = onNodeWithText("Change these only", substring = true).box
        assertEquals(title("Advanced settings").left, text.left)
        assertGap(8.dp, text.top - title("Advanced settings").bottom)
    }

    private fun ComposeUiTest.onAllNodesWithTextAndClick(text: String) = onAllNodes(hasText(text) and hasClickAction())
}

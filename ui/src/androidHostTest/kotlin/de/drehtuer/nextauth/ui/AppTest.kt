package de.drehtuer.nextauth.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import de.drehtuer.nextauth.ui.navigation.Screen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class AppTest {
    @Test
    fun `follows the current screen`() {
        val phone = TestPhone()
        runComposeUiTest {
            setContent { App(phone.app, phone) }
            onNodeWithText("Create a new vault").assertIsDisplayed()
            phone.app.open(Screen.Connect(hasVault = false))
            waitForIdle()
            onNodeWithText("NextAuth: Connect").assertIsDisplayed()
            onNodeWithText("Create a new vault").assertDoesNotExist()
        }
    }
}

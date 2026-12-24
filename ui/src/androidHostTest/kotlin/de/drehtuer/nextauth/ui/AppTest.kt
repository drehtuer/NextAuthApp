package de.drehtuer.nextauth.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import de.drehtuer.nextauth.ui.navigation.NavigationEvent
import de.drehtuer.nextauth.ui.navigation.Navigator
import de.drehtuer.nextauth.ui.navigation.Screen
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class AppTest {
    @Test
    fun `shows the current screen, and only the unlock screen after locking`() {
        val navigator = Navigator(Screen.EntryList)
        runComposeUiTest {
            setContent { App(navigator) }
            onNodeWithText("NextAuth: EntryList").assertIsDisplayed()
            navigator.dispatch(NavigationEvent.Locked)
            waitForIdle()
            onNodeWithText("NextAuth: Unlock").assertIsDisplayed()
            onNodeWithText("NextAuth: EntryList").assertDoesNotExist()
        }
    }
}

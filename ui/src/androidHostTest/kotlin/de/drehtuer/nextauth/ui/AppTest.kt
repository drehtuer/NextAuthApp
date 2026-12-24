package de.drehtuer.nextauth.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runComposeUiTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
class AppTest {
    @Test
    fun `shows the name of the app`() {
        runComposeUiTest {
            setContent { App() }

            onNodeWithText("NextAuth").assertIsDisplayed()
        }
    }
}
